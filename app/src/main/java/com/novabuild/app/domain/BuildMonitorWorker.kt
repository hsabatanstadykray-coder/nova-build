package com.novabuild.app.domain

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.novabuild.app.data.LocalDataStore
import com.novabuild.app.data.PreferencesStore
import com.novabuild.app.model.AppNotification
import com.novabuild.app.model.BuildStage
import com.novabuild.app.model.NotificationCategory
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.model.StageStatus
import com.novabuild.app.network.ApiException
import com.novabuild.app.network.GitHubApiClient
import com.novabuild.app.notifications.NotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

class BuildMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_RECORD_ID = "record_id"
        const val KEY_OWNER = "owner"
        const val KEY_REPO = "repo"
        const val KEY_BRANCH = "branch"

        fun enqueue(context: Context, recordId: String, owner: String, repo: String, branch: String) {
            val input = Data.Builder()
                .putString(KEY_RECORD_ID, recordId)
                .putString(KEY_OWNER, owner)
                .putString(KEY_REPO, repo)
                .putString(KEY_BRANCH, branch)
                .build()
            val req = OneTimeWorkRequestBuilder<BuildMonitorWorker>()
                .setInputData(input)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("nova_build_monitor_$recordId", ExistingWorkPolicy.KEEP, req)
        }
        fun mapStepsToStages(
            current: List<BuildStage>,
            runStatus: String,
            conclusion: String,
            steps: List<com.novabuild.app.model.GitHubJobStep>
        ): List<BuildStage> {
            fun aggregate(keywords: List<String>, excludeSetup: Boolean = true): StageStatus {
                val matched = steps.filter { step ->
                    val n = step.name.lowercase()
                    val excluded = excludeSetup && n.startsWith("set up")
                    !excluded && keywords.any { n.contains(it) }
                }
                if (matched.isEmpty()) return StageStatus.PENDING
                return when {
                    matched.any { it.status == "completed" && it.conclusion == "failure" } -> StageStatus.FAILED
                    matched.any { it.status == "in_progress" } -> StageStatus.RUNNING
                    matched.any { it.status == "queued" } -> StageStatus.PENDING
                    matched.any { it.status == "completed" && it.conclusion == "success" } -> StageStatus.COMPLETED
                    matched.any { it.conclusion == "cancelled" || it.conclusion == "skipped" } -> StageStatus.SKIPPED
                    else -> StageStatus.PENDING
                }
            }

            val envSteps = steps.filter { step ->
                val n = step.name.lowercase()
                (n.startsWith("set up ") && n != "set up job") || n.contains("setup java") || n.contains("setup android") || n.contains("setup gradle") || n.contains("setup flutter")
            }
            val envStatus = when {
                envSteps.isEmpty() -> when {
                    runStatus == "completed" && conclusion == "success" -> StageStatus.COMPLETED
                    runStatus == "completed" -> StageStatus.SKIPPED
                    runStatus == "queued" -> StageStatus.PENDING
                    else -> StageStatus.RUNNING
                }
                envSteps.any { it.status == "completed" && it.conclusion == "failure" } -> StageStatus.FAILED
                envSteps.any { it.status == "in_progress" } -> StageStatus.RUNNING
                envSteps.any { it.status == "queued" } && envSteps.none { it.status == "completed" } ->
                    if (runStatus == "queued" || runStatus == "in_progress") StageStatus.RUNNING else StageStatus.PENDING
                envSteps.any { it.status == "completed" && it.conclusion == "success" } -> StageStatus.COMPLETED
                envSteps.all { it.status == "completed" } -> StageStatus.SKIPPED
                else -> StageStatus.RUNNING
            }

            val depsSteps = steps.filter { step ->
                val n = step.name.lowercase()
                n.contains("install dependencies") || n.contains("install npm dependencies") ||
                    n.contains("dependencies") && !n.contains("build") || n.contains("pub get")
            }
            val depsStatus = if (depsSteps.isEmpty()) {
                when (envStatus) {
                    StageStatus.COMPLETED -> StageStatus.COMPLETED
                    StageStatus.FAILED -> StageStatus.SKIPPED
                    StageStatus.SKIPPED -> StageStatus.SKIPPED
                    else -> StageStatus.PENDING
                }
            } else {
                aggregate(listOf("install dependencies", "install npm dependencies", "pub get", "install flutter dependencies", "dependencies"))
            }

            val buildStatus = aggregate(listOf("build apk", "build release apk", "build android apk", "assemble", "build with gradle"))
            val extractStatus = aggregate(listOf("collect apk", "prepare apk", "extract apk", "extract"))
            val uploadStatus = aggregate(listOf("upload apk", "publish github release", "upload artifact"))

            val runSucceeded = runStatus == "completed" && conclusion == "success"
            val computed = current.map { stage ->
                val newStatus = when (stage.id) {
                    "verify", "prepare", "upload" -> StageStatus.COMPLETED
                    "env" -> envStatus
                    "deps" -> if (buildStatus == StageStatus.RUNNING || buildStatus == StageStatus.COMPLETED) StageStatus.COMPLETED else depsStatus
                    "build" -> if (envStatus == StageStatus.FAILED || envStatus == StageStatus.SKIPPED) StageStatus.PENDING else buildStatus
                    "extract" -> when {
                        buildStatus == StageStatus.FAILED || buildStatus == StageStatus.SKIPPED -> StageStatus.SKIPPED
                        extractStatus != StageStatus.PENDING -> extractStatus
                        buildStatus == StageStatus.COMPLETED -> StageStatus.RUNNING
                        else -> StageStatus.PENDING
                    }
                    "upload_apk" -> when {
                        buildStatus == StageStatus.FAILED || buildStatus == StageStatus.SKIPPED -> StageStatus.SKIPPED
                        uploadStatus != StageStatus.PENDING -> uploadStatus
                        extractStatus == StageStatus.COMPLETED -> StageStatus.RUNNING
                        else -> StageStatus.PENDING
                    }
                    "ready" -> when {
                        runSucceeded -> StageStatus.COMPLETED
                        uploadStatus == StageStatus.FAILED -> StageStatus.SKIPPED
                        uploadStatus == StageStatus.COMPLETED -> StageStatus.RUNNING
                        else -> StageStatus.PENDING
                    }
                    else -> stage.status
                }
                stage.copy(status = newStatus)
            }

            if (runStatus != "completed") return computed
            if (runSucceeded) return computed.map { it.copy(status = StageStatus.COMPLETED) }

            // Terminal failure/cancellation: resolve every circle so nothing stays pending or spinning.
            val terminal = computed.toMutableList()
            var failedIndex = terminal.indexOfFirst { it.status == StageStatus.FAILED }
            if (failedIndex < 0) {
                failedIndex = terminal.indexOfFirst { it.id == "build" }
                if (failedIndex >= 0) {
                    terminal[failedIndex] = terminal[failedIndex].copy(status = StageStatus.FAILED)
                }
            }
            for (i in terminal.indices) {
                val stage = terminal[i]
                when {
                    i > failedIndex && stage.status != StageStatus.COMPLETED ->
                        terminal[i] = stage.copy(status = StageStatus.SKIPPED)
                    stage.status == StageStatus.PENDING || stage.status == StageStatus.RUNNING ->
                        terminal[i] = stage.copy(status = StageStatus.SKIPPED)
                }
            }
            return terminal
        }

    }

    override suspend fun doWork(): Result {
        val recordId = inputData.getString(KEY_RECORD_ID) ?: return Result.failure()
        val owner = inputData.getString(KEY_OWNER) ?: return Result.failure()
        val repo = inputData.getString(KEY_REPO) ?: return Result.failure()
        val branch = inputData.getString(KEY_BRANCH) ?: "main"

        val prefs = PreferencesStore(applicationContext)
        val localStore = LocalDataStore.getInstance(applicationContext)
        val api = GitHubApiClient()

        val token = prefs.getGitHubToken()
        if (token.isBlank()) return Result.failure()

        val notifSettings = prefs.notificationSettingsFlow.first()
        var currentRecord = localStore.records.value.firstOrNull { it.id == recordId } ?: return Result.failure()

        if (currentRecord.status != OperationStatus.IN_PROGRESS) return Result.success()
        var attempts = 0
        val maxAttempts = 720 // up to ~60 minutes at 5s interval

        while (attempts < maxAttempts && !isStopped) {
            attempts++
            try {
                val latestRecord = localStore.records.value.firstOrNull { it.id == recordId }
                if (latestRecord == null || latestRecord.status != OperationStatus.IN_PROGRESS) {
                    return Result.success()
                }
                currentRecord = latestRecord
                var runId = currentRecord.runId
                if (runId == 0L) {
                    val runs = api.listNovaWorkflowRuns(token, owner, repo, branch)
                        .ifEmpty { api.listNovaWorkflowRuns(token, owner, repo, null) }
                    val matched = runs.firstOrNull {
                        it.status != "completed" || attempts <= 4
                    } ?: runs.firstOrNull()
                    if (matched != null) {
                        runId = matched.id
                        currentRecord = currentRecord.copy(
                            runId = matched.id,
                            runNumber = matched.runNumber,
                            actionsUrl = matched.htmlUrl
                        )
                        localStore.upsertRecord(currentRecord)
                    }
                }

                if (runId != 0L) {
                    val run = api.getWorkflowRun(token, owner, repo, runId)
                    val jobs = api.listRunJobs(token, owner, repo, runId)
                    val updatedStages = mapStepsToStages(currentRecord.stages, run.status, run.conclusion, jobs.firstOrNull()?.steps.orEmpty())
                    val completedCount = updatedStages.count { it.status == StageStatus.COMPLETED }
                    val progress = ((completedCount * 100) / updatedStages.size.coerceAtLeast(1)).coerceIn(30, 99)

                    if (run.status == "completed") {
                        if (run.conclusion == "success") {
                            val artifacts = api.listRunArtifacts(token, owner, repo, runId).filter { !it.expired }
                            val releases = try {
                                api.listReleases(token, owner, repo)
                            } catch (_: Exception) {
                                emptyList()
                            }
                            val apkRelease = releases.firstOrNull { rel ->
                                rel.assets.any { it.name.endsWith(".apk", ignoreCase = true) }
                            }
                            val apkAsset = apkRelease?.assets?.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                            val apkArtifact = artifacts.firstOrNull {
                                it.name.contains("apk", ignoreCase = true)
                            } ?: artifacts.firstOrNull()

                            if (apkAsset == null && apkArtifact == null) {
                                val failMsg = "Workflow finished without an APK artifact or Release asset."
                                val failed = currentRecord.copy(
                                    status = OperationStatus.FAILED,
                                    errorMessage = failMsg,
                                    finishedAt = System.currentTimeMillis(),
                                    progressPercent = 100,
                                    stages = updatedStages.map {
                                        if (it.id == "extract" || it.id == "upload_apk" || it.id == "ready") it.copy(status = StageStatus.FAILED) else it
                                    }
                                )
                                localStore.upsertRecord(failed)
                                updateProjectStatus(localStore, failed)
                                return Result.success()
                            }

                            val finalRecord = currentRecord.copy(
                                status = OperationStatus.SUCCESS,
                                runId = run.id,
                                runNumber = run.runNumber,
                                actionsUrl = run.htmlUrl,
                                releaseUrl = apkRelease?.htmlUrl.orEmpty(),
                                apkDownloadUrl = apkAsset?.browserDownloadUrl ?: apkArtifact?.archiveDownloadUrl.orEmpty(),
                                apkApiDownloadUrl = apkAsset?.apiUrl ?: apkArtifact?.archiveDownloadUrl.orEmpty(),
                                apkFileName = apkAsset?.name ?: "${apkArtifact?.name ?: currentRecord.projectName}.apk",
                                apkSizeBytes = apkAsset?.size ?: apkArtifact?.sizeInBytes ?: 0L,
                                apkVersion = apkRelease?.tagName.orEmpty(),
                                apkSourceLabel = if (apkAsset != null) "GitHub Release" else "GitHub Actions Artifact",
                                progressPercent = 100,
                                finishedAt = System.currentTimeMillis(),
                                stages = currentRecord.stages.map { it.copy(status = StageStatus.COMPLETED) }
                            )
                            localStore.upsertRecord(finalRecord)
                            updateProjectStatus(localStore, finalRecord)

                            localStore.addNotification(
                                AppNotification(
                                    id = "notif_${System.currentTimeMillis()}",
                                    category = NotificationCategory.APK_READY,
                                    title = "${finalRecord.projectName} APK Ready",
                                    message = "${finalRecord.apkFileName} (${finalRecord.apkSourceLabel})",
                                    relatedRecordId = finalRecord.id
                                )
                            )
                            if (notifSettings.enabled && notifSettings.buildSuccess) {
                                NotificationHelper.showNotification(
                                    applicationContext,
                                    NotificationHelper.CHANNEL_BUILDS,
                                    finalRecord.id.hashCode(),
                                    "Nova Build: ${finalRecord.projectName}",
                                    "APK built successfully! Tap to download ${finalRecord.apkFileName}."
                                )
                            }
                            return Result.success()
                        } else {
                            val failedStep = jobs.firstOrNull()?.steps?.firstOrNull { it.conclusion == "failure" }?.name
                            val jobId = jobs.firstOrNull()?.id ?: 0L
                            val logs = if (jobId != 0L) api.getJobLogsTail(token, owner, repo, jobId) else ""
                            val errMsg = buildString {
                                append("GitHub Actions conclusion: ${run.conclusion}")
                                if (!failedStep.isNullOrBlank()) append(" (Failed step: $failedStep)")
                                else if (jobs.isEmpty()) append(" (Workflow failed before starting any job - usually invalid workflow YAML or disabled Actions)")
                                if (run.workflowPath.isNotBlank()) append(" [${run.workflowPath.substringAfterLast('/')}]")
                            }
                            val failedRecord = currentRecord.copy(
                                status = OperationStatus.FAILED,
                                runId = run.id,
                                runNumber = run.runNumber,
                                actionsUrl = run.htmlUrl,
                                errorMessage = errMsg,
                                logsExcerpt = logs,
                                progressPercent = 100,
                                finishedAt = System.currentTimeMillis(),
                                stages = updatedStages
                            )
                            localStore.upsertRecord(failedRecord)
                            updateProjectStatus(localStore, failedRecord)

                            localStore.addNotification(
                                AppNotification(
                                    id = "notif_${System.currentTimeMillis()}",
                                    category = NotificationCategory.BUILD_FAILED,
                                    title = "${failedRecord.projectName} Build Failed",
                                    message = errMsg,
                                    relatedRecordId = failedRecord.id
                                )
                            )
                            if (notifSettings.enabled && notifSettings.buildFailure) {
                                NotificationHelper.showNotification(
                                    applicationContext,
                                    NotificationHelper.CHANNEL_BUILDS,
                                    failedRecord.id.hashCode(),
                                    "Build Failed: ${failedRecord.projectName}",
                                    errMsg
                                )
                            }
                            return Result.success()
                        }
                    } else {
                        currentRecord = currentRecord.copy(
                            runId = run.id,
                            runNumber = run.runNumber,
                            actionsUrl = run.htmlUrl,
                            progressPercent = progress,
                            stages = updatedStages
                        )
                        localStore.upsertRecord(currentRecord)
                    }
                }
            } catch (e: ApiException) {
                if (e.isAuthError || e.isPermissionError) {
                    val failed = currentRecord.copy(
                        status = OperationStatus.FAILED,
                        errorMessage = if (e.isAuthError) {
                            "GitHub Token expired or invalid (401)"
                        } else {
                            "Missing GitHub Actions permission (403): ${e.message}"
                        },
                        finishedAt = System.currentTimeMillis()
                    )
                    localStore.upsertRecord(failed)
                    localStore.addNotification(
                        AppNotification(
                            id = "notif_${System.currentTimeMillis()}",
                            category = if (e.isAuthError) NotificationCategory.TOKEN_EXPIRED else NotificationCategory.INSUFFICIENT_PERMS,
                            title = if (e.isAuthError) "GitHub Token Expired" else "Insufficient GitHub Permissions",
                            message = e.message
                        )
                    )
                    return Result.failure()
                }
            } catch (_: Exception) {
                // Transient network error: keep polling
            }
            delay(8000L)
        }
        return Result.success()
    }

    private fun updateProjectStatus(localStore: LocalDataStore, record: com.novabuild.app.model.BuildRecord) {
        val project = localStore.projects.value.firstOrNull { it.id == record.projectId } ?: return
        localStore.upsertProject(
            project.copy(
                lastBuildStatus = record.status,
                lastBuildAt = record.finishedAt.takeIf { it > 0 } ?: System.currentTimeMillis(),
                lastApkUrl = record.apkDownloadUrl.ifBlank { project.lastApkUrl },
                lastApkSizeBytes = record.apkSizeBytes.takeIf { it > 0 } ?: project.lastApkSizeBytes
            )
        )
    }

}
