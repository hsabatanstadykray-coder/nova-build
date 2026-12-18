package com.novabuild.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.novabuild.app.data.LocalDataStore
import com.novabuild.app.data.PreferencesStore
import com.novabuild.app.domain.BuildMonitorWorker
import com.novabuild.app.domain.DownloadHelper
import com.novabuild.app.domain.DownloadedApkResult
import com.novabuild.app.domain.ProjectDetector
import com.novabuild.app.domain.ProjectUploadService
import com.novabuild.app.domain.WorkflowGenerator
import com.novabuild.app.model.AppLanguage
import com.novabuild.app.model.AppNotification
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.BuildSettings
import com.novabuild.app.model.BuildStage
import com.novabuild.app.model.GitHubBranch
import com.novabuild.app.model.GitHubContentItem
import com.novabuild.app.model.GitHubRelease
import com.novabuild.app.model.GitHubRepo
import com.novabuild.app.model.GitHubUser
import com.novabuild.app.model.NetlifyDeploy
import com.novabuild.app.model.NetlifySite
import com.novabuild.app.model.NetlifyUser
import com.novabuild.app.model.NotificationCategory
import com.novabuild.app.model.NotificationSettings
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.model.OperationType
import com.novabuild.app.model.ProjectDetectionResult
import com.novabuild.app.model.ProjectItem
import com.novabuild.app.model.ProjectSourceType
import com.novabuild.app.model.ProjectType
import com.novabuild.app.model.StageStatus
import com.novabuild.app.model.ThemeSettings
import com.novabuild.app.model.UploadProgressState
import com.novabuild.app.network.ApiException
import com.novabuild.app.network.GitHubApiClient
import com.novabuild.app.network.NetlifyApiClient
import com.novabuild.app.notifications.NotificationHelper
import com.novabuild.app.ui.components.DialogKind
import com.novabuild.app.ui.components.NovaDialogState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

class NovaViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    val prefs = PreferencesStore(appContext)
    val localStore = LocalDataStore.getInstance(appContext)
    val gitHubApi = GitHubApiClient()
    val netlifyApi = NetlifyApiClient()

    val language: StateFlow<AppLanguage> = prefs.languageFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.ARABIC)

    val themeSettings: StateFlow<ThemeSettings> = prefs.themeSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeSettings())

    val buildSettings: StateFlow<BuildSettings> = prefs.buildSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BuildSettings())

    val notificationSettings: StateFlow<NotificationSettings> = prefs.notificationSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, NotificationSettings())

    val gitHubUser: StateFlow<GitHubUser?> = prefs.gitHubUserFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val netlifyUser: StateFlow<NetlifyUser?> = prefs.netlifyUserFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val appLockEnabled: StateFlow<Boolean> = prefs.appLockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val projects: StateFlow<List<ProjectItem>> = localStore.projects
    val records: StateFlow<List<BuildRecord>> = localStore.records
    val notifications: StateFlow<List<AppNotification>> = localStore.notifications

    private val _dialogState = MutableStateFlow<NovaDialogState?>(null)
    val dialogState: StateFlow<NovaDialogState?> = _dialogState.asStateFlow()

    private val _uploadProgress = MutableStateFlow(UploadProgressState())
    val uploadProgress: StateFlow<UploadProgressState> = _uploadProgress.asStateFlow()

    private val _verifiedGitHubPreview = MutableStateFlow<GitHubUser?>(null)
    val verifiedGitHubPreview: StateFlow<GitHubUser?> = _verifiedGitHubPreview.asStateFlow()

    private val _gitHubLoading = MutableStateFlow(false)
    val gitHubLoading: StateFlow<Boolean> = _gitHubLoading.asStateFlow()

    private val _repos = MutableStateFlow<List<GitHubRepo>>(emptyList())
    val repos: StateFlow<List<GitHubRepo>> = _repos.asStateFlow()

    private val _selectedRepo = MutableStateFlow<GitHubRepo?>(null)
    val selectedRepo: StateFlow<GitHubRepo?> = _selectedRepo.asStateFlow()

    private val _repoBranches = MutableStateFlow<List<GitHubBranch>>(emptyList())
    val repoBranches: StateFlow<List<GitHubBranch>> = _repoBranches.asStateFlow()

    private val _repoContents = MutableStateFlow<List<GitHubContentItem>>(emptyList())
    val repoContents: StateFlow<List<GitHubContentItem>> = _repoContents.asStateFlow()

    private val _repoReleases = MutableStateFlow<List<GitHubRelease>>(emptyList())
    val repoReleases: StateFlow<List<GitHubRelease>> = _repoReleases.asStateFlow()

    private val _verifiedNetlifyPreview = MutableStateFlow<NetlifyUser?>(null)
    val verifiedNetlifyPreview: StateFlow<NetlifyUser?> = _verifiedNetlifyPreview.asStateFlow()

    private val _netlifyLoading = MutableStateFlow(false)
    val netlifyLoading: StateFlow<Boolean> = _netlifyLoading.asStateFlow()

    private val _netlifySites = MutableStateFlow<List<NetlifySite>>(emptyList())
    val netlifySites: StateFlow<List<NetlifySite>> = _netlifySites.asStateFlow()

    private val _netlifyDeploys = MutableStateFlow<List<NetlifyDeploy>>(emptyList())
    val netlifyDeploys: StateFlow<List<NetlifyDeploy>> = _netlifyDeploys.asStateFlow()

    private val _activeRecordId = MutableStateFlow<String?>(null)
    val activeRecordId: StateFlow<String?> = _activeRecordId.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Int?>(null)
    val downloadProgress: StateFlow<Int?> = _downloadProgress.asStateFlow()

    private val _lastDownloadedApk = MutableStateFlow<DownloadedApkResult?>(null)
    val lastDownloadedApk: StateFlow<DownloadedApkResult?> = _lastDownloadedApk.asStateFlow()

    init {
        // Resume any in-progress build monitoring after app restart
        viewModelScope.launch {
            val runningBuild = localStore.records.value.firstOrNull {
                it.status == OperationStatus.IN_PROGRESS && it.operationType == OperationType.BUILD_APK && it.repoFullName.contains("/")
            }
            if (runningBuild != null) {
                _activeRecordId.value = runningBuild.id
                val parts = runningBuild.repoFullName.split("/")
                if (parts.size == 2) {
                    BuildMonitorWorker.enqueue(appContext, runningBuild.id, parts[0], parts[1], runningBuild.branch)
                }
            }
        }
    }

    fun showDialog(state: NovaDialogState) {
        _dialogState.value = state
    }

    fun dismissDialog() {
        _dialogState.value = null
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(lang) }
    }

    fun saveThemeSettings(settings: ThemeSettings) {
        viewModelScope.launch { prefs.saveThemeSettings(settings) }
    }

    fun saveBuildSettings(settings: BuildSettings) {
        viewModelScope.launch { prefs.saveBuildSettings(settings) }
    }

    fun saveNotificationSettings(settings: NotificationSettings) {
        viewModelScope.launch { prefs.saveNotificationSettings(settings) }
    }

    fun refreshBuildRecord(recordId: String) {
        viewModelScope.launch {
            val rec = localStore.records.value.firstOrNull { it.id == recordId } ?: return@launch
            if (rec.status != OperationStatus.IN_PROGRESS || !rec.repoFullName.contains("/")) return@launch
            val parts = rec.repoFullName.split("/")
            if (parts.size != 2) return@launch
            val owner = parts[0]
            val repo = parts[1]
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            try {
                var current = rec
                var runId = current.runId
                if (runId == 0L) {
                    val runs = gitHubApi.listNovaWorkflowRuns(token, owner, repo, current.branch)
                        .ifEmpty { gitHubApi.listNovaWorkflowRuns(token, owner, repo, null) }
                    val matched = runs.firstOrNull { it.status != "completed" } ?: runs.firstOrNull()
                    if (matched != null) {
                        runId = matched.id
                        current = current.copy(runId = matched.id, runNumber = matched.runNumber, actionsUrl = matched.htmlUrl)
                        localStore.upsertRecord(current)
                    }
                }
                if (runId == 0L) return@launch

                val run = gitHubApi.getWorkflowRun(token, owner, repo, runId)
                val jobs = gitHubApi.listRunJobs(token, owner, repo, runId)
                val steps = jobs.firstOrNull()?.steps.orEmpty()
                val updatedStages = BuildMonitorWorker.mapStepsToStages(current.stages, run.status, run.conclusion, steps)
                val completedCount = updatedStages.count { it.status == StageStatus.COMPLETED }
                val progress = ((completedCount * 100) / updatedStages.size.coerceAtLeast(1)).coerceIn(30, 99)

                if (run.status == "completed" && run.conclusion == "success") {
                    val artifacts = gitHubApi.listRunArtifacts(token, owner, repo, runId).filter { !it.expired }
                    val releases = try { gitHubApi.listReleases(token, owner, repo) } catch (_: Exception) { emptyList() }
                    val apkRelease = releases.firstOrNull { rel -> rel.assets.any { it.name.endsWith(".apk", true) } }
                    val apkAsset = apkRelease?.assets?.firstOrNull { it.name.endsWith(".apk", true) }
                    val apkArtifact = artifacts.firstOrNull { it.name.contains("apk", true) } ?: artifacts.firstOrNull()
                    if (apkAsset != null || apkArtifact != null) {
                        val finalRecord = current.copy(
                            status = OperationStatus.SUCCESS,
                            runId = run.id,
                            runNumber = run.runNumber,
                            actionsUrl = run.htmlUrl,
                            releaseUrl = apkRelease?.htmlUrl.orEmpty(),
                            apkDownloadUrl = apkAsset?.browserDownloadUrl ?: apkArtifact?.archiveDownloadUrl.orEmpty(),
                            apkApiDownloadUrl = apkAsset?.apiUrl ?: apkArtifact?.archiveDownloadUrl.orEmpty(),
                            apkFileName = apkAsset?.name ?: "${apkArtifact?.name ?: current.projectName}.apk",
                            apkSizeBytes = apkAsset?.size ?: apkArtifact?.sizeInBytes ?: 0L,
                            apkVersion = apkRelease?.tagName.orEmpty(),
                            apkSourceLabel = if (apkAsset != null) "GitHub Release" else "GitHub Actions Artifact",
                            progressPercent = 100,
                            finishedAt = System.currentTimeMillis(),
                            stages = current.stages.map { it.copy(status = StageStatus.COMPLETED) }
                        )
                        localStore.upsertRecord(finalRecord)
                        updateProjectFromRecord(finalRecord)
                        return@launch
                    }
                }

                if (run.status == "completed" && run.conclusion != "success") {
                    val failedStep = steps.firstOrNull { it.conclusion == "failure" }?.name
                    val jobId = jobs.firstOrNull()?.id ?: 0L
                    val logs = if (jobId != 0L) gitHubApi.getJobLogsTail(token, owner, repo, jobId) else ""
                    val errMsg = buildString {
                        append("GitHub Actions conclusion: ${run.conclusion}")
                        if (!failedStep.isNullOrBlank()) append(" (Failed step: $failedStep)")
                        else if (jobs.isEmpty()) append(" (Workflow failed before starting any job - usually invalid workflow YAML or disabled Actions)")
                        if (run.workflowPath.isNotBlank()) append(" [${run.workflowPath.substringAfterLast('/')}]")
                    }
                    val failedRecord = current.copy(
                        status = OperationStatus.FAILED,
                        runId = run.id,
                        runNumber = run.runNumber,
                        actionsUrl = run.htmlUrl,
                        errorMessage = errMsg,
                        logsExcerpt = logs,
                        finishedAt = System.currentTimeMillis(),
                        stages = updatedStages.map {
                            if (it.status == StageStatus.RUNNING) it.copy(status = StageStatus.FAILED) else it
                        }
                    )
                    localStore.upsertRecord(failedRecord)
                    updateProjectFromRecord(failedRecord)
                    return@launch
                }

                current = current.copy(
                    runId = run.id,
                    runNumber = run.runNumber,
                    actionsUrl = run.htmlUrl,
                    progressPercent = progress,
                    stages = updatedStages
                )
                localStore.upsertRecord(current)
            } catch (e: ApiException) {
                if (e.isAuthError || e.isPermissionError) {
                    localStore.upsertRecord(
                        rec.copy(
                            status = OperationStatus.FAILED,
                            errorMessage = e.message,
                            finishedAt = System.currentTimeMillis()
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun updateProjectFromRecord(record: BuildRecord) {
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

    fun deleteBuildRecord(record: BuildRecord, deleteRemoteRun: Boolean, deleteReleaseAsset: Boolean) {
        viewModelScope.launch {
            val errors = mutableListOf<String>()
            var deletedRun = false
            var deletedRelease = false
            if (deleteRemoteRun || deleteReleaseAsset) {
                val token = prefs.getGitHubToken()
                if (token.isBlank()) {
                    showDialog(NovaDialogState("GitHub Required", "اربط حساب GitHub أولاً لحذف العمليات من GitHub.", DialogKind.WARNING))
                    return@launch
                }
                val parts = record.repoFullName.split("/")
                if (parts.size != 2) {
                    showDialog(NovaDialogState("Delete Failed", "المستودع المرتبط بهذه العملية غير معروف.", DialogKind.ERROR))
                    return@launch
                }
                val owner = parts[0]
                val repoName = parts[1]
                if (deleteRemoteRun && record.runId > 0L) {
                    try {
                        gitHubApi.deleteWorkflowRun(token, owner, repoName, record.runId)
                        deletedRun = true
                    } catch (e: ApiException) {
                        if (e.statusCode != 404) errors.add("Workflow Run: ${e.message}")
                    } catch (e: Exception) {
                        errors.add("Workflow Run: ${e.message ?: "Error"}")
                    }
                }
                if (deleteReleaseAsset) {
                    val tag = releaseTagOf(record)
                    if (tag.isNotBlank()) {
                        try {
                            gitHubApi.deleteReleaseByTag(token, owner, repoName, tag)
                            deletedRelease = true
                        } catch (e: ApiException) {
                            if (e.statusCode != 404) errors.add("Release: ${e.message}")
                        } catch (e: Exception) {
                            errors.add("Release: ${e.message ?: "Error"}")
                        }
                    }
                }
            }
            if (errors.isNotEmpty()) {
                showDialog(
                    NovaDialogState(
                        title = "تعذر الحذف من GitHub",
                        message = errors.joinToString("\n") + "\n\n" + deletePermissionHintText(),
                        kind = DialogKind.ERROR
                    )
                )
                return@launch
            }
            WorkManager.getInstance(appContext).cancelUniqueWork("nova_build_monitor_${record.id}")
            localStore.deleteRecord(record.id)
            if (_activeRecordId.value == record.id) _activeRecordId.value = null
            if (deleteRemoteRun || deleteReleaseAsset) {
                val details = buildString {
                    append("تم حذف العملية من السجل المحلي.")
                    if (deletedRun) append("\n- تم حذف Workflow Run من GitHub.")
                    if (deleteRemoteRun && record.runId <= 0L) append("\n- لا يوجد Workflow Run مرتبط بهذه العملية.")
                    if (deletedRelease) append("\n- تم حذف GitHub Release والوسم (Tag).")
                }
                showDialog(NovaDialogState("تم الحذف", details, DialogKind.SUCCESS))
            }
        }
    }

    fun clearBuildHistory() {
        clearBuildHistory(deleteRemoteRuns = false, deleteReleaseAssets = false)
    }

    fun clearBuildHistory(deleteRemoteRuns: Boolean, deleteReleaseAssets: Boolean) {
        viewModelScope.launch {
            val snapshot = localStore.records.value
            val errors = mutableListOf<String>()
            var deletedRuns = 0
            var deletedReleases = 0
            if (deleteRemoteRuns || deleteReleaseAssets) {
                val token = prefs.getGitHubToken()
                if (token.isBlank()) {
                    showDialog(NovaDialogState("GitHub Required", "اربط حساب GitHub أولاً لحذف العمليات من GitHub.", DialogKind.WARNING))
                    return@launch
                }
                for (rec in snapshot) {
                    val parts = rec.repoFullName.split("/")
                    if (parts.size != 2) continue
                    val owner = parts[0]
                    val repoName = parts[1]
                    if (deleteRemoteRuns && rec.runId > 0L) {
                        try {
                            gitHubApi.deleteWorkflowRun(token, owner, repoName, rec.runId)
                            deletedRuns++
                        } catch (e: ApiException) {
                            if (e.statusCode != 404) errors.add("${rec.projectName} (#${rec.runNumber}): ${e.message}")
                        } catch (e: Exception) {
                            errors.add("${rec.projectName} (#${rec.runNumber}): ${e.message ?: "Error"}")
                        }
                    }
                    if (deleteReleaseAssets) {
                        val tag = releaseTagOf(rec)
                        if (tag.isNotBlank()) {
                            try {
                                if (gitHubApi.deleteReleaseByTag(token, owner, repoName, tag)) deletedReleases++
                            } catch (e: ApiException) {
                                if (e.statusCode != 404) errors.add("${rec.projectName} ($tag): ${e.message}")
                            } catch (e: Exception) {
                                errors.add("${rec.projectName} ($tag): ${e.message ?: "Error"}")
                            }
                        }
                    }
                }
            }
            snapshot.forEach { rec ->
                WorkManager.getInstance(appContext).cancelUniqueWork("nova_build_monitor_${rec.id}")
            }
            localStore.clearRecords()
            _activeRecordId.value = null
            if (errors.isNotEmpty()) {
                showDialog(
                    NovaDialogState(
                        title = "تم حذف السجل المحلي مع أخطاء في GitHub",
                        message = "تم حذف السجل المحلي بالكامل.\nتم حذف $deletedRuns عملية بناء و$deletedReleases إصدار من GitHub.\n\nأخطاء:\n" +
                            errors.take(8).joinToString("\n") +
                            (if (errors.size > 8) "\n... و${errors.size - 8} أخطاء أخرى" else "") +
                            "\n\n" + deletePermissionHintText(),
                        kind = DialogKind.WARNING
                    )
                )
            } else if (deleteRemoteRuns || deleteReleaseAssets) {
                showDialog(
                    NovaDialogState(
                        title = "تم الحذف",
                        message = "تم حذف ${snapshot.size} عملية من السجل المحلي.\nتم حذف $deletedRuns عملية بناء و$deletedReleases إصدار APK من GitHub.",
                        kind = DialogKind.SUCCESS
                    )
                )
            }
        }
    }

    private fun releaseTagOf(record: BuildRecord): String {
        if (record.apkVersion.isNotBlank()) return record.apkVersion.trim()
        val match = Regex("/tag/([^/?#]+)").find(record.releaseUrl)
        return match?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun deletePermissionHintText(): String =
        "ملاحظة الصلاحيات: لحذف المستودعات أو العمليات تحتاج Classic Token بصلاحية delete_repo وrepo، أو Fine-grained Token بصلاحية Administration (Read and write) وActions (Read and write) وContents (Read and write)."

    // --- GitHub Auth & Repos ---
    fun verifyGitHubToken(token: String, saveOnSuccess: Boolean) {
        viewModelScope.launch {
            _gitHubLoading.value = true
            try {
                val user = gitHubApi.verifyAndFetchUser(token)
                _verifiedGitHubPreview.value = user
                if (saveOnSuccess) {
                    prefs.saveGitHubSession(token.trim(), user)
                    if (!user.hasRepoScope || !user.hasWorkflowScope) {
                        localStore.addNotification(
                            AppNotification(
                                id = UUID.randomUUID().toString(),
                                category = NotificationCategory.INSUFFICIENT_PERMS,
                                title = "GitHub Permissions Notice",
                                message = "Ensure token includes 'repo' & 'workflow' (or Actions/Contents write) for full APK building."
                            )
                        )
                    }
                    refreshGitHubRepos()
                    showDialog(
                        NovaDialogState(
                            title = "GitHub Connected",
                            message = "@${user.login} (${user.tokenType})",
                            kind = DialogKind.SUCCESS
                        )
                    )
                } else {
                    showDialog(
                        NovaDialogState(
                            title = "Token Valid",
                            message = "@${user.login} • ${user.scopes.joinToString(", ")}",
                            kind = DialogKind.SUCCESS
                        )
                    )
                }
            } catch (e: Exception) {
                showDialog(
                    NovaDialogState(
                        title = "GitHub Verification Failed",
                        message = e.message ?: "Unable to verify token",
                        kind = DialogKind.ERROR
                    )
                )
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun disconnectGitHub() {
        viewModelScope.launch {
            prefs.clearGitHubSession()
            _verifiedGitHubPreview.value = null
            _repos.value = emptyList()
            _selectedRepo.value = null
        }
    }

    fun refreshGitHubRepos() {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            _gitHubLoading.value = true
            try {
                _repos.value = gitHubApi.listRepositories(token)
            } catch (e: ApiException) {
                handleGitHubApiError(e)
            } catch (e: Exception) {
                showDialog(NovaDialogState("Error", e.message ?: "Failed to load repositories", DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun selectGitHubRepo(repo: GitHubRepo) {
        _selectedRepo.value = repo
        loadRepoDetails(repo.ownerLogin, repo.name, repo.defaultBranch)
    }

    fun loadRepoDetails(owner: String, repoName: String, branch: String, path: String = "") {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            _gitHubLoading.value = true
            try {
                _repoBranches.value = gitHubApi.listBranches(token, owner, repoName)
                _repoContents.value = try {
                    gitHubApi.listContents(token, owner, repoName, path, branch)
                } catch (e: ApiException) {
                    if (e.statusCode == 404) emptyList() else throw e
                }
                _repoReleases.value = try {
                    gitHubApi.listReleases(token, owner, repoName)
                } catch (_: Exception) {
                    emptyList()
                }
            } catch (e: ApiException) {
                handleGitHubApiError(e)
            } catch (e: Exception) {
                showDialog(NovaDialogState("Error", e.message ?: "Failed to browse repository", DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun createGitHubRepo(name: String, description: String, isPrivate: Boolean, onCreated: (GitHubRepo) -> Unit = {}) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) {
                showDialog(NovaDialogState("GitHub Required", "Connect GitHub first.", DialogKind.WARNING))
                return@launch
            }
            _gitHubLoading.value = true
            try {
                val created = gitHubApi.createRepositoryUnique(
                    token = token,
                    desiredName = name,
                    description = description,
                    isPrivate = isPrivate,
                    existingNames = _repos.value.map { it.name }.toSet()
                )
                _repos.value = listOf(created) + _repos.value
                _selectedRepo.value = created
                onCreated(created)
                showDialog(NovaDialogState("Repository Created", created.fullName, DialogKind.SUCCESS))
            } catch (e: Exception) {
                showDialog(NovaDialogState("Create Repo Failed", repoCreationError(e), DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun createGitHubBranch(owner: String, repo: String, newBranch: String, fromSha: String) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            _gitHubLoading.value = true
            try {
                gitHubApi.createBranch(token, owner, repo, newBranch, fromSha)
                _repoBranches.value = gitHubApi.listBranches(token, owner, repo)
                showDialog(NovaDialogState("Branch Created", newBranch, DialogKind.SUCCESS))
            } catch (e: Exception) {
                showDialog(NovaDialogState("Failed", e.message ?: "Error", DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun uploadFilesToRepo(owner: String, repo: String, branch: String, currentDirPath: String, uris: List<Uri>) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank() || uris.isEmpty()) return@launch
            _gitHubLoading.value = true
            try {
                withContext(Dispatchers.IO) {
                    uris.forEachIndexed { idx, uri ->
                        val fileName = resolveUriFileName(uri) ?: "file_${idx + 1}"
                        val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IllegalStateException("Cannot read $fileName")
                        val targetPath = if (currentDirPath.isBlank()) fileName else "$currentDirPath/$fileName"
                        gitHubApi.upsertFileContent(
                            token = token,
                            owner = owner,
                            repo = repo,
                            path = targetPath,
                            bytes = bytes,
                            message = "feat: upload $fileName via Nova Build",
                            branch = branch
                        )
                    }
                }
                loadRepoDetails(owner, repo, branch, currentDirPath)
                showDialog(NovaDialogState("Uploaded", "${uris.size} file(s) uploaded.", DialogKind.SUCCESS))
            } catch (e: Exception) {
                showDialog(NovaDialogState("Upload Failed", e.message ?: "Error", DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun createRepoFolder(owner: String, repo: String, branch: String, currentDirPath: String, folderName: String) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            val clean = folderName.trim().trim('/')
            if (clean.isBlank()) return@launch
            val path = if (currentDirPath.isBlank()) "$clean/.gitkeep" else "$currentDirPath/$clean/.gitkeep"
            _gitHubLoading.value = true
            try {
                gitHubApi.upsertFileContent(
                    token = token,
                    owner = owner,
                    repo = repo,
                    path = path,
                    bytes = ByteArray(0),
                    message = "chore: create folder $clean",
                    branch = branch
                )
                loadRepoDetails(owner, repo, branch, currentDirPath)
            } catch (e: Exception) {
                showDialog(NovaDialogState("Failed", e.message ?: "Error", DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun deleteRepoFile(owner: String, repo: String, branch: String, currentDirPath: String, item: GitHubContentItem) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            _gitHubLoading.value = true
            try {
                gitHubApi.deleteFileContent(
                    token = token,
                    owner = owner,
                    repo = repo,
                    path = item.path,
                    sha = item.sha,
                    message = "chore: delete ${item.name}",
                    branch = branch
                )
                loadRepoDetails(owner, repo, branch, currentDirPath)
            } catch (e: Exception) {
                showDialog(NovaDialogState("Delete Failed", e.message ?: "Error", DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    suspend fun readRepoFileText(owner: String, repo: String, path: String, branch: String): Pair<String, String> {
        val token = prefs.getGitHubToken()
        return gitHubApi.readFileContent(token, owner, repo, path, branch)
    }

    fun saveRepoFileText(owner: String, repo: String, branch: String, path: String, content: String, sha: String?) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            _gitHubLoading.value = true
            try {
                gitHubApi.upsertFileContent(
                    token = token,
                    owner = owner,
                    repo = repo,
                    path = path,
                    bytes = content.toByteArray(Charsets.UTF_8),
                    message = "chore: update $path via Nova Build",
                    branch = branch,
                    existingSha = sha
                )
                showDialog(NovaDialogState("Saved", path, DialogKind.SUCCESS))
            } catch (e: Exception) {
                showDialog(NovaDialogState("Save Failed", e.message ?: "Error", DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    // --- Releases ---
    fun loadReleases(owner: String, repo: String) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            _gitHubLoading.value = true
            try {
                _repoReleases.value = gitHubApi.listReleases(token, owner, repo)
            } catch (e: Exception) {
                showDialog(NovaDialogState("Releases Error", e.message ?: "Failed", DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun createRelease(owner: String, repo: String, tag: String, title: String, notes: String, apkUri: Uri?) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            _gitHubLoading.value = true
            try {
                val created = gitHubApi.createRelease(token, owner, repo, tag, title, notes)
                if (apkUri != null) {
                    val fileName = resolveUriFileName(apkUri) ?: "$repo-$tag.apk"
                    val bytes = withContext(Dispatchers.IO) {
                        appContext.contentResolver.openInputStream(apkUri)?.use { it.readBytes() }
                    }
                    if (bytes != null) {
                        gitHubApi.uploadReleaseAsset(token, owner, repo, created.id, fileName, bytes)
                    }
                }
                _repoReleases.value = gitHubApi.listReleases(token, owner, repo)
                showDialog(NovaDialogState("Release Created", tag, DialogKind.SUCCESS))
            } catch (e: Exception) {
                showDialog(NovaDialogState("Release Failed", e.message ?: "Error", DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun deleteRelease(owner: String, repo: String, releaseId: Long, tagName: String = "") {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) return@launch
            _gitHubLoading.value = true
            try {
                if (tagName.isNotBlank()) {
                    gitHubApi.deleteReleaseByTag(token, owner, repo, tagName)
                } else {
                    gitHubApi.deleteRelease(token, owner, repo, releaseId)
                }
                _repoReleases.value = gitHubApi.listReleases(token, owner, repo)
                showDialog(NovaDialogState("Release Deleted", "تم حذف الإصدار والوسم من GitHub.", DialogKind.SUCCESS))
            } catch (e: Exception) {
                showDialog(NovaDialogState("Delete Release Failed", (e.message ?: "Error") + "\n\n" + deletePermissionHintText(), DialogKind.ERROR))
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    fun deleteGitHubRepository(repo: GitHubRepo) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) {
                showDialog(NovaDialogState("GitHub Required", "اربط حساب GitHub أولاً.", DialogKind.WARNING))
                return@launch
            }
            _gitHubLoading.value = true
            var alreadyGone = false
            try {
                gitHubApi.deleteRepository(token, repo.ownerLogin, repo.name)
            } catch (e: ApiException) {
                if (e.statusCode == 404) {
                    // Already deleted on GitHub or insufficient visibility: allow local cleanup
                    alreadyGone = true
                } else {
                    _gitHubLoading.value = false
                    showDialog(
                        NovaDialogState(
                            title = "تعذر حذف المستودع",
                            message = (e.message ?: "Repository deletion failed") + "\n\n" + deletePermissionHintText(),
                            kind = DialogKind.ERROR
                        )
                    )
                    return@launch
                }
            } catch (e: Exception) {
                _gitHubLoading.value = false
                showDialog(
                    NovaDialogState(
                        title = "تعذر حذف المستودع",
                        message = (e.message ?: "Repository deletion failed") + "\n\n" + deletePermissionHintText(),
                        kind = DialogKind.ERROR
                    )
                )
                return@launch
            }
            try {
                _repos.value = _repos.value.filterNot {
                    it.ownerLogin.equals(repo.ownerLogin, true) && it.name.equals(repo.name, true)
                }
                if (_selectedRepo.value?.fullName.equals(repo.fullName, true)) _selectedRepo.value = null
                val removedProjects = localStore.projects.value.filter {
                    it.repoOwner.equals(repo.ownerLogin, true) && it.repoName.equals(repo.name, true)
                }
                removedProjects.forEach { proj ->
                    localStore.records.value.filter { it.projectId == proj.id }.forEach { rec ->
                        WorkManager.getInstance(appContext).cancelUniqueWork("nova_build_monitor_${rec.id}")
                    }
                    localStore.deleteProject(proj.id)
                }
                val suffix = if (removedProjects.isNotEmpty()) "\nوتم حذف ${removedProjects.size} مشروع مرتبط من قائمة التطبيق." else ""
                showDialog(
                    NovaDialogState(
                        title = if (alreadyGone) "المستودع غير موجود بالفعل" else "تم حذف المستودع",
                        message = if (alreadyGone) {
                            "المستودع ${repo.fullName} غير موجود على GitHub (ربما حُذف مسبقاً). تم حذف بياناته من التطبيق.$suffix"
                        } else {
                            "تم حذف ${repo.fullName} من GitHub نهائياً.$suffix"
                        },
                        kind = DialogKind.SUCCESS
                    )
                )
            } finally {
                _gitHubLoading.value = false
            }
        }
    }

    // --- Project Inspection & Wizard Upload + Build ---
    suspend fun inspectProjectSource(
        sourceType: ProjectSourceType,
        uri: Uri?,
        githubUrl: String,
        existingRepo: GitHubRepo?,
        projectName: String,
        branch: String
    ): ProjectDetectionResult {
        val settings = buildSettings.value
        return when (sourceType) {
            ProjectSourceType.FOLDER_SAF -> {
                requireNotNull(uri) { "Folder not selected" }
                ProjectDetector.inspectSafFolder(appContext, uri, projectName, branch, settings)
            }
            ProjectSourceType.ZIP_FILE -> {
                requireNotNull(uri) { "ZIP not selected" }
                ProjectDetector.inspectZipFile(appContext, uri, projectName, branch, settings)
            }
            ProjectSourceType.GITHUB_URL -> {
                val (owner, repoName) = parseGitHubUrl(githubUrl)
                val token = prefs.getGitHubToken()
                val items = gitHubApi.listContents(token, owner, repoName, "", branch)
                ProjectDetector.analyzeRepoFileNames(projectName, branch, items.map { it.name }, settings)
            }
            ProjectSourceType.EXISTING_REPO -> {
                val r = requireNotNull(existingRepo) { "Repository not selected" }
                val token = prefs.getGitHubToken()
                val items = try {
                    gitHubApi.listContents(token, r.ownerLogin, r.name, "", branch)
                } catch (_: Exception) {
                    emptyList()
                }
                ProjectDetector.analyzeRepoFileNames(projectName, branch, items.map { it.name }, settings)
            }
        }
    }

    private fun repoCreationError(e: Exception): String {
        val base = e.message ?: "Repository creation failed"
        val lower = base.lowercase()
        return when {
            lower.contains("resource not accessible") || lower.contains("insufficient") || lower.contains("403") ->
                "$base\n\nالصلاحيات غير كافية لإنشاء مستودع. استخدم Classic Token بصلاحية repo، أو Fine-grained Token بصلاحية Administration (Read and write) وContents (Read and write)."
            lower.contains("already exists") ->
                "$base\n\nاسم المستودع مستخدم بالفعل؛ سيتم إنشاء اسم جديد تلقائياً عند إعادة المحاولة."
            lower.contains("401") || lower.contains("bad credentials") ->
                "$base\n\nالتوكن غير صالح أو منتهي الصلاحية. أعد ربط GitHub."
            else -> base
        }
    }

    fun startWizardOperation(
        projectName: String,
        description: String,
        sourceType: ProjectSourceType,
        sourceUri: Uri?,
        githubImportUrl: String,
        createNewRepo: Boolean,
        existingRepo: GitHubRepo?,
        newRepoName: String,
        isPrivate: Boolean,
        branch: String,
        projectType: ProjectType,
        workflowYaml: String,
        triggerBuild: Boolean,
        onNavigateToBuildProgress: (String) -> Unit
    ) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) {
                showDialog(NovaDialogState("GitHub Required", "Please connect your GitHub account first.", DialogKind.WARNING))
                return@launch
            }

            var createdNewRepo: GitHubRepo? = null
            var uploadCompleted = false
            var rolledBackCreatedRepo = false
            var insertedProjectId: String? = null
            var insertedRecordId: String? = null
            try {
                // 1. Resolve target repository
                val targetRepo: GitHubRepo = if (createNewRepo) {
                    val desiredName = newRepoName.ifBlank { projectName.ifBlank { "nova-project" } }
                    _uploadProgress.value = UploadProgressState(active = true, statusMessage = "Creating a new repository for $desiredName...")
                    val knownNames = (_repos.value.map { it.name } + localStore.projects.value.map { it.repoName }).toSet()
                    try {
                        gitHubApi.createRepositoryUnique(
                            token = token,
                            desiredName = desiredName,
                            description = description,
                            isPrivate = isPrivate,
                            existingNames = knownNames,
                            onAttempt = { candidate ->
                                _uploadProgress.value = UploadProgressState(
                                    active = true,
                                    statusMessage = "Creating new repository $candidate..."
                                )
                            }
                        ).also { createdNewRepo = it }
                    } catch (e: Exception) {
                        throw IllegalStateException(repoCreationError(e), e)
                    }
                } else if (existingRepo != null) {
                    existingRepo
                } else if (sourceType == ProjectSourceType.GITHUB_URL) {
                    val (owner, repoName) = parseGitHubUrl(githubImportUrl)
                    gitHubApi.getRepository(token, owner, repoName)
                } else {
                    throw IllegalStateException("No target repository specified")
                }

                val resolvedBranch = branch.ifBlank { targetRepo.defaultBranch.ifBlank { "main" } }
                val projectId = UUID.randomUUID().toString()
                insertedProjectId = projectId
                val project = ProjectItem(
                    id = projectId,
                    name = projectName.ifBlank { targetRepo.name },
                    description = description,
                    projectType = projectType,
                    sourceType = sourceType,
                    sourceUri = sourceUri?.toString().orEmpty(),
                    repoOwner = targetRepo.ownerLogin,
                    repoName = targetRepo.name,
                    branch = resolvedBranch,
                    isPrivate = targetRepo.isPrivate
                )
                localStore.upsertProject(project)

                val initialStages = createInitialStages(triggerBuild)
                val recordId = "rec_${System.currentTimeMillis()}"
                var record = BuildRecord(
                    id = recordId,
                    projectId = projectId,
                    projectName = project.name,
                    projectType = projectType,
                    operationType = if (triggerBuild) OperationType.BUILD_APK else OperationType.UPLOAD,
                    status = OperationStatus.IN_PROGRESS,
                    repoFullName = targetRepo.fullName,
                    branch = project.branch,
                    progressPercent = 15,
                    stages = initialStages,
                    isPrivateRepo = targetRepo.isPrivate
                )
                localStore.upsertRecord(record)
                insertedRecordId = record.id

                val preExistingRunIds: Set<Long> = if (triggerBuild) {
                    try {
                        gitHubApi.listNovaWorkflowRuns(token, targetRepo.ownerLogin, targetRepo.name, project.branch)
                            .map { it.id }.toSet()
                    } catch (_: Exception) {
                        emptySet()
                    }
                } else emptySet()

                // 2. Upload files if local source
                val settings = buildSettings.value
                if (sourceType == ProjectSourceType.FOLDER_SAF || sourceType == ProjectSourceType.ZIP_FILE) {
                    val uri = requireNotNull(sourceUri) { "Source URI missing" }
                    val (entries, _) = if (sourceType == ProjectSourceType.FOLDER_SAF) {
                        ProjectDetector.collectUploadEntriesFromFolder(appContext, uri, settings.skipSensitiveFiles)
                    } else {
                        ProjectDetector.collectUploadEntriesFromZip(appContext, uri, settings.skipSensitiveFiles)
                    }
                    if (entries.isEmpty()) throw IllegalStateException("No uploadable files found in project")

                    ProjectUploadService.uploadProjectFilesToGitHub(
                        api = gitHubApi,
                        token = token,
                        owner = targetRepo.ownerLogin,
                        repo = targetRepo.name,
                        branch = project.branch,
                        files = entries,
                        workflowYaml = if (triggerBuild) workflowYaml else null,
                        commitMessage = "feat: upload ${project.name} via Nova Build"
                    ) { progress ->
                        _uploadProgress.value = progress
                    }
                } else if (triggerBuild) {
                    // Existing repo or GitHub URL: make sure branch/empty repo is initialized, then commit workflow
                    gitHubApi.ensureBranchExists(token, targetRepo.ownerLogin, targetRepo.name, project.branch)
                    gitHubApi.upsertFileContent(
                        token = token,
                        owner = targetRepo.ownerLogin,
                        repo = targetRepo.name,
                        path = ".github/workflows/nova-build.yml",
                        bytes = workflowYaml.toByteArray(Charsets.UTF_8),
                        message = "ci: add Nova Build workflow",
                        branch = project.branch
                    )
                }
                uploadCompleted = true

                _uploadProgress.value = UploadProgressState(active = false)

                if (!triggerBuild) {
                    val completedUpload = record.copy(
                        status = OperationStatus.SUCCESS,
                        progressPercent = 100,
                        finishedAt = System.currentTimeMillis(),
                        stages = initialStages.map { it.copy(status = StageStatus.COMPLETED) }
                    )
                    localStore.upsertRecord(completedUpload)
                    localStore.upsertProject(project.copy(lastBuildStatus = OperationStatus.SUCCESS, lastBuildAt = System.currentTimeMillis()))
                    showDialog(NovaDialogState("Uploaded", "Project pushed to ${targetRepo.fullName}", DialogKind.SUCCESS))
                    return@launch
                }

                // 3. Track the run triggered by the push; avoid duplicate dispatches
                suspend fun findNewRun(): com.novabuild.app.model.GitHubWorkflowRun? {
                    val runs = try {
                        gitHubApi.listNovaWorkflowRuns(token, targetRepo.ownerLogin, targetRepo.name, project.branch)
                    } catch (_: Exception) {
                        emptyList()
                    }
                    return runs.firstOrNull { it.id !in preExistingRunIds }
                        ?: runs.firstOrNull { it.id !in preExistingRunIds && it.status != "completed" }
                }
                var latestRun: com.novabuild.app.model.GitHubWorkflowRun? = null
                repeat(14) {
                    if (latestRun == null) {
                        delay(1500)
                        latestRun = findNewRun()
                    }
                }
                if (latestRun == null) {
                    try {
                        gitHubApi.dispatchWorkflow(token, targetRepo.ownerLogin, targetRepo.name, "nova-build.yml", project.branch)
                    } catch (_: Exception) {
                        // push trigger might still be queuing
                    }
                    repeat(6) {
                        if (latestRun == null) {
                            delay(1500)
                            latestRun = findNewRun()
                        }
                    }
                }

                record = record.copy(
                    runId = latestRun?.id ?: 0L,
                    runNumber = latestRun?.runNumber ?: 0,
                    actionsUrl = latestRun?.htmlUrl ?: "${targetRepo.htmlUrl}/actions",
                    progressPercent = 35,
                    stages = initialStages.map {
                        when (it.id) {
                            "verify", "prepare", "upload" -> it.copy(status = StageStatus.COMPLETED)
                            "env" -> it.copy(status = StageStatus.RUNNING)
                            else -> it
                        }
                    }
                )
                localStore.upsertRecord(record)
                _activeRecordId.value = record.id

                val notifSettings = notificationSettings.value
                localStore.addNotification(
                    AppNotification(
                        id = UUID.randomUUID().toString(),
                        category = NotificationCategory.BUILD_STARTED,
                        title = "${project.name} Build Started",
                        message = "${targetRepo.fullName} (${project.branch})",
                        relatedRecordId = record.id
                    )
                )
                if (notifSettings.enabled && notifSettings.buildStarted) {
                    NotificationHelper.showNotification(
                        appContext,
                        NotificationHelper.CHANNEL_BUILDS,
                        record.id.hashCode(),
                        "Nova Build Started",
                        "Building ${project.name} on GitHub Actions..."
                    )
                }

                BuildMonitorWorker.enqueue(appContext, record.id, targetRepo.ownerLogin, targetRepo.name, project.branch)
                onNavigateToBuildProgress(record.id)
            } catch (e: Exception) {
                _uploadProgress.value = UploadProgressState(active = false)
                // Roll back newly-created empty repo if the initial upload never completed
                if (createdNewRepo != null && !uploadCompleted) {
                    val token = prefs.getGitHubToken()
                    if (token.isNotBlank()) {
                        try {
                            gitHubApi.deleteRepository(token, createdNewRepo!!.ownerLogin, createdNewRepo!!.name)
                            rolledBackCreatedRepo = true
                        } catch (_: Exception) {
                        }
                    }
                }
                insertedRecordId?.let { rid ->
                    val existing = localStore.records.value.firstOrNull { it.id == rid }
                    if (existing != null && existing.status == OperationStatus.IN_PROGRESS) {
                        val failed = existing.copy(
                            status = OperationStatus.FAILED,
                            errorMessage = e.message ?: "Unexpected error",
                            finishedAt = System.currentTimeMillis(),
                            stages = existing.stages.map {
                                when (it.status) {
                                    StageStatus.RUNNING -> it.copy(status = StageStatus.FAILED)
                                    StageStatus.PENDING -> it.copy(status = StageStatus.PENDING)
                                    else -> it
                                }
                            }
                        )
                        localStore.upsertRecord(failed)
                        insertedProjectId?.let { pid ->
                            if (rolledBackCreatedRepo) {
                                // Repo was rolled back, so remove the unusable project card; failed record stays in history
                                localStore.deleteProject(pid)
                            } else {
                                localStore.projects.value.firstOrNull { it.id == pid }?.let { proj ->
                                    localStore.upsertProject(proj.copy(lastBuildStatus = OperationStatus.FAILED, lastBuildAt = System.currentTimeMillis()))
                                }
                            }
                        }
                    }
                }
                val rawMessage = e.message ?: "Unexpected error"
                val friendly = when {
                    rawMessage.contains("Object does not exist", ignoreCase = true) ->
                        "$rawMessage\n\nتعذر العثور على فرع المستودع أو Git Object المطلوب. تم تحديث آلية تهيئة المستودع الجديد؛ أعد المحاولة مرة أخرى."
                    rawMessage.contains("Git Repository is empty", ignoreCase = true) ->
                        "$rawMessage\n\nالمستودع فارغ؛ أعد المحاولة وسيتم تهيئته تلقائياً."
                    else -> rawMessage
                }
                showDialog(
                    NovaDialogState(
                        title = "Operation Failed",
                        message = friendly,
                        kind = DialogKind.ERROR
                    )
                )
            }
        }
    }

    fun triggerBuildForProject(project: ProjectItem, onNavigateToBuildProgress: (String) -> Unit) {
        viewModelScope.launch {
            val token = prefs.getGitHubToken()
            if (token.isBlank()) {
                showDialog(NovaDialogState("GitHub Required", "Please connect GitHub first.", DialogKind.WARNING))
                return@launch
            }
            val workflow = WorkflowGenerator.generateWorkflow(project.name, project.projectType, project.branch, buildSettings.value)
            startWizardOperation(
                projectName = project.name,
                description = project.description,
                sourceType = ProjectSourceType.EXISTING_REPO,
                sourceUri = null,
                githubImportUrl = "",
                createNewRepo = false,
                existingRepo = GitHubRepo(
                    id = 0,
                    name = project.repoName,
                    fullName = project.fullRepoName,
                    ownerLogin = project.repoOwner,
                    description = project.description,
                    isPrivate = project.isPrivate,
                    defaultBranch = project.branch,
                    updatedAt = "",
                    htmlUrl = "https://github.com/${project.fullRepoName}",
                    language = "",
                    sizeKb = 0
                ),
                newRepoName = project.repoName,
                isPrivate = project.isPrivate,
                branch = project.branch,
                projectType = project.projectType,
                workflowYaml = workflow,
                triggerBuild = true,
                onNavigateToBuildProgress = onNavigateToBuildProgress
            )
        }
    }

    fun downloadBuildApk(record: BuildRecord) {
        viewModelScope.launch {
            _downloadProgress.value = 0
            try {
                val token = prefs.getGitHubToken().takeIf { it.isNotBlank() }
                val isArtifact = record.apkSourceLabel.contains("Artifact", ignoreCase = true)
                val targetUrl = if (record.isPrivateRepo && record.apkApiDownloadUrl.isNotBlank()) {
                    record.apkApiDownloadUrl
                } else {
                    record.apkDownloadUrl.ifBlank { record.apkApiDownloadUrl }
                }
                require(targetUrl.isNotBlank()) { "No APK download URL available" }

                val result = DownloadHelper.downloadAndPrepareApk(
                    context = appContext,
                    api = gitHubApi,
                    url = targetUrl,
                    token = token,
                    desiredFileName = record.apkFileName.ifBlank { "${record.projectName}.apk" },
                    isGitHubArtifactZip = isArtifact,
                    isGitHubApiAsset = record.isPrivateRepo && !isArtifact
                ) { pct ->
                    _downloadProgress.value = pct
                }
                _lastDownloadedApk.value = result
                _downloadProgress.value = null
                showDialog(
                    NovaDialogState(
                        title = "APK Downloaded",
                        message = "${result.publicDisplayPath}\n(${com.novabuild.app.ui.components.FormatUtils.formatBytes(result.sizeBytes)})",
                        kind = DialogKind.SUCCESS,
                        confirmLabel = "Install APK",
                        onConfirm = { DownloadHelper.launchApkInstaller(appContext, result.installUri) }
                    )
                )
            } catch (e: Exception) {
                _downloadProgress.value = null
                showDialog(
                    NovaDialogState(
                        title = "Download Failed",
                        message = e.message ?: "Unable to download APK",
                        kind = DialogKind.ERROR
                    )
                )
            }
        }
    }

    fun deleteProject(project: ProjectItem, alsoDeleteRemoteRepo: Boolean) {
        viewModelScope.launch {
            val hasRepo = project.repoOwner.isNotBlank() && project.repoName.isNotBlank()
            var remoteMissing = false
            var remoteDeleted = false
            if (alsoDeleteRemoteRepo && hasRepo) {
                val token = prefs.getGitHubToken()
                if (token.isBlank()) {
                    showDialog(NovaDialogState("GitHub Required", "اربط حساب GitHub أولاً لحذف المستودع من GitHub.", DialogKind.WARNING))
                    return@launch
                }
                try {
                    gitHubApi.deleteRepository(token, project.repoOwner, project.repoName)
                    remoteDeleted = true
                    _repos.value = _repos.value.filterNot {
                        it.ownerLogin.equals(project.repoOwner, true) && it.name.equals(project.repoName, true)
                    }
                    if (_selectedRepo.value?.fullName.equals(project.fullRepoName, true)) _selectedRepo.value = null
                } catch (e: ApiException) {
                    if (e.statusCode == 404) {
                        // Already deleted on GitHub (e.g. rolled back after a failed upload) -> allow local deletion
                        remoteMissing = true
                        _repos.value = _repos.value.filterNot {
                            it.ownerLogin.equals(project.repoOwner, true) && it.name.equals(project.repoName, true)
                        }
                        if (_selectedRepo.value?.fullName.equals(project.fullRepoName, true)) _selectedRepo.value = null
                    } else {
                        showDialog(
                            NovaDialogState(
                                title = "تعذر حذف المستودع من GitHub",
                                message = (e.message ?: "Repository deletion failed") + "\n\n" + deletePermissionHintText() +
                                    "\n\nلم يتم حذف بطاقة المشروع من التطبيق. يمكنك إعادة المحاولة أو حذف البطاقة فقط بدون المستودع.",
                                kind = DialogKind.ERROR
                            )
                        )
                        return@launch
                    }
                } catch (e: Exception) {
                    showDialog(
                        NovaDialogState(
                            title = "تعذر حذف المستودع من GitHub",
                            message = (e.message ?: "Repository deletion failed") + "\n\n" + deletePermissionHintText() +
                                "\n\nلم يتم حذف بطاقة المشروع من التطبيق. يمكنك إعادة المحاولة أو حذف البطاقة فقط بدون المستودع.",
                            kind = DialogKind.ERROR
                        )
                    )
                    return@launch
                }
            }
            localStore.records.value.filter { it.projectId == project.id }.forEach { rec ->
                WorkManager.getInstance(appContext).cancelUniqueWork("nova_build_monitor_${rec.id}")
            }
            localStore.deleteProject(project.id)
            if (alsoDeleteRemoteRepo && hasRepo) {
                val msg = when {
                    remoteDeleted -> "تم حذف بطاقة المشروع من التطبيق وحذف المستودع ${project.fullRepoName} من GitHub نهائياً."
                    remoteMissing -> "تم حذف بطاقة المشروع من التطبيق. المستودع ${project.fullRepoName} غير موجود على GitHub (ربما حُذف مسبقاً)."
                    else -> "تم حذف بطاقة المشروع من التطبيق."
                }
                showDialog(NovaDialogState("تم الحذف", msg, DialogKind.SUCCESS))
            }
        }
    }

    // --- Netlify Auth & Deploy ---
    fun verifyNetlifyToken(token: String, saveOnSuccess: Boolean) {
        viewModelScope.launch {
            _netlifyLoading.value = true
            try {
                val user = netlifyApi.verifyAndFetchUser(token)
                _verifiedNetlifyPreview.value = user
                val sites = netlifyApi.listSites(token)
                _netlifySites.value = sites
                if (saveOnSuccess) {
                    prefs.saveNetlifySession(token.trim(), user)
                    showDialog(
                        NovaDialogState(
                            title = "Netlify Connected",
                            message = "${user.fullName} (${sites.size} sites)",
                            kind = DialogKind.SUCCESS
                        )
                    )
                } else {
                    showDialog(
                        NovaDialogState(
                            title = "Netlify Token Valid",
                            message = "${user.fullName} • ${user.email}",
                            kind = DialogKind.SUCCESS
                        )
                    )
                }
            } catch (e: Exception) {
                showDialog(NovaDialogState("Netlify Failed", e.message ?: "Invalid token", DialogKind.ERROR))
            } finally {
                _netlifyLoading.value = false
            }
        }
    }

    fun disconnectNetlify() {
        viewModelScope.launch {
            prefs.clearNetlifySession()
            _verifiedNetlifyPreview.value = null
            _netlifySites.value = emptyList()
            _netlifyDeploys.value = emptyList()
        }
    }

    fun refreshNetlifySites() {
        viewModelScope.launch {
            val token = prefs.getNetlifyToken()
            if (token.isBlank()) return@launch
            _netlifyLoading.value = true
            try {
                _netlifySites.value = netlifyApi.listSites(token)
            } catch (e: ApiException) {
                if (e.isAuthError) {
                    localStore.addNotification(
                        AppNotification(
                            id = UUID.randomUUID().toString(),
                            category = NotificationCategory.TOKEN_EXPIRED,
                            title = "Netlify Token Expired",
                            message = e.message
                        )
                    )
                }
                showDialog(NovaDialogState("Netlify Error", e.message, DialogKind.ERROR))
            } finally {
                _netlifyLoading.value = false
            }
        }
    }

    fun loadSiteDeploys(siteId: String) {
        viewModelScope.launch {
            val token = prefs.getNetlifyToken()
            if (token.isBlank()) return@launch
            try {
                _netlifyDeploys.value = netlifyApi.listDeploys(token, siteId)
            } catch (_: Exception) {
            }
        }
    }

    fun deployToNetlify(
        existingSite: NetlifySite?,
        newSiteName: String,
        folderUri: Uri?,
        zipUri: Uri?
    ) {
        viewModelScope.launch {
            val token = prefs.getNetlifyToken()
            if (token.isBlank()) {
                showDialog(NovaDialogState("Netlify Required", "Please connect Netlify first.", DialogKind.WARNING))
                return@launch
            }
            _netlifyLoading.value = true
            try {
                val targetSite = existingSite ?: netlifyApi.createSite(token, newSiteName)
                if (existingSite == null) {
                    _netlifySites.value = listOf(targetSite) + _netlifySites.value
                }

                _uploadProgress.value = UploadProgressState(active = true, statusMessage = "Deploying to ${targetSite.name}...")
                val initialDeploy = when {
                    zipUri != null -> {
                        val zipBytes = withContext(Dispatchers.IO) {
                            appContext.contentResolver.openInputStream(zipUri)?.use { it.readBytes() }
                                ?: throw IllegalStateException("Cannot read ZIP file")
                        }
                        netlifyApi.deployZip(token, targetSite.id, zipBytes)
                    }
                    folderUri != null -> {
                        val (entries, _) = ProjectDetector.collectUploadEntriesFromFolder(appContext, folderUri, skipSensitive = true)
                        if (entries.isEmpty()) throw IllegalStateException("Selected folder is empty")
                        netlifyApi.deployFilesDigest(token, targetSite.id, entries) { uploaded, total, file ->
                            _uploadProgress.value = UploadProgressState(
                                active = true,
                                currentFile = file,
                                uploadedFiles = uploaded,
                                totalFiles = total,
                                statusMessage = "Uploading to Netlify..."
                            )
                        }
                    }
                    else -> throw IllegalArgumentException("Select a folder or ZIP file to deploy")
                }

                var deployStatus = initialDeploy
                var polls = 0
                while (polls < 30 && deployStatus.state != "ready" && deployStatus.state != "error") {
                    delay(2000)
                    deployStatus = netlifyApi.getDeployStatus(token, deployStatus.id)
                    polls++
                }
                _uploadProgress.value = UploadProgressState(active = false)

                val isSuccess = deployStatus.state != "error"
                val liveUrl = deployStatus.sslUrl.ifBlank { targetSite.sslUrl.ifBlank { targetSite.url } }
                val rec = BuildRecord(
                    id = "dep_${System.currentTimeMillis()}",
                    projectId = targetSite.id,
                    projectName = targetSite.name,
                    projectType = ProjectType.WEB_STATIC,
                    operationType = OperationType.NETLIFY_DEPLOY,
                    status = if (isSuccess) OperationStatus.SUCCESS else OperationStatus.FAILED,
                    netlifySiteId = targetSite.id,
                    netlifyUrl = liveUrl,
                    progressPercent = 100,
                    errorMessage = deployStatus.errorMessage,
                    finishedAt = System.currentTimeMillis()
                )
                localStore.upsertRecord(rec)
                _netlifySites.value = netlifyApi.listSites(token)
                _netlifyDeploys.value = netlifyApi.listDeploys(token, targetSite.id)

                val notifSettings = notificationSettings.value
                localStore.addNotification(
                    AppNotification(
                        id = UUID.randomUUID().toString(),
                        category = if (isSuccess) NotificationCategory.NETLIFY_SUCCESS else NotificationCategory.NETLIFY_FAILED,
                        title = if (isSuccess) "Netlify Deployed: ${targetSite.name}" else "Netlify Deploy Failed",
                        message = if (isSuccess) liveUrl else deployStatus.errorMessage,
                        relatedRecordId = rec.id
                    )
                )
                if (notifSettings.enabled && notifSettings.netlifyDeploy) {
                    NotificationHelper.showNotification(
                        appContext,
                        NotificationHelper.CHANNEL_DEPLOYS,
                        rec.id.hashCode(),
                        if (isSuccess) "Netlify Deployed" else "Netlify Deploy Failed",
                        if (isSuccess) liveUrl else deployStatus.errorMessage
                    )
                }

                showDialog(
                    NovaDialogState(
                        title = if (isSuccess) "Deployed Successfully" else "Deploy Failed",
                        message = if (isSuccess) liveUrl else deployStatus.errorMessage.ifBlank { "Deployment error" },
                        kind = if (isSuccess) DialogKind.SUCCESS else DialogKind.ERROR
                    )
                )
            } catch (e: Exception) {
                _uploadProgress.value = UploadProgressState(active = false)
                showDialog(NovaDialogState("Netlify Deploy Failed", e.message ?: "Error", DialogKind.ERROR))
            } finally {
                _netlifyLoading.value = false
            }
        }
    }

    // --- Backup & Security ---
    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val root = JSONObject().apply {
                    put("version", 1)
                    put("exportedAt", System.currentTimeMillis())
                    put("settings", prefs.exportSettingsJson())
                    put("data", localStore.exportDataJson())
                }
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                    }
                }
                showDialog(NovaDialogState("Backup Exported", "Settings and project metadata exported (tokens excluded for security).", DialogKind.SUCCESS))
            } catch (e: Exception) {
                showDialog(NovaDialogState("Export Failed", e.message ?: "Error", DialogKind.ERROR))
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                } ?: throw IllegalStateException("Cannot read backup file")
                val root = JSONObject(text)
                root.optJSONObject("settings")?.let { prefs.importSettingsJson(it) }
                root.optJSONObject("data")?.let { localStore.importDataJson(it) }
                showDialog(NovaDialogState("Backup Restored", "Settings and projects restored successfully.", DialogKind.SUCCESS))
            } catch (e: Exception) {
                showDialog(NovaDialogState("Restore Failed", e.message ?: "Invalid backup file", DialogKind.ERROR))
            }
        }
    }

    fun setAppPin(pin: String?) {
        viewModelScope.launch { prefs.setAppLockPin(pin) }
    }

    suspend fun verifyPin(pin: String): Boolean = prefs.verifyAppLockPin(pin)

    fun clearAllAccountData() {
        viewModelScope.launch {
            prefs.clearGitHubSession()
            prefs.clearNetlifySession()
            localStore.clearAll()
            _repos.value = emptyList()
            _netlifySites.value = emptyList()
            showDialog(NovaDialogState("Cleared", "All tokens and local history cleared.", DialogKind.INFO))
        }
    }

    private fun handleGitHubApiError(e: ApiException) {
        if (e.isAuthError) {
            localStore.addNotification(
                AppNotification(
                    id = UUID.randomUUID().toString(),
                    category = NotificationCategory.TOKEN_EXPIRED,
                    title = "GitHub Token Expired",
                    message = e.message
                )
            )
        } else if (e.isPermissionError) {
            localStore.addNotification(
                AppNotification(
                    id = UUID.randomUUID().toString(),
                    category = NotificationCategory.INSUFFICIENT_PERMS,
                    title = "Insufficient GitHub Permissions",
                    message = e.message
                )
            )
        }
        showDialog(NovaDialogState("GitHub API Error", e.message, DialogKind.ERROR))
    }

    private fun parseGitHubUrl(url: String): Pair<String, String> {
        val clean = url.trim().removeSuffix(".git").removeSuffix("/")
        val match = Regex("github\\.com[:/]([^/]+)/([^/]+)").find(clean)
            ?: throw IllegalArgumentException("Invalid GitHub repository URL")
        return match.groupValues[1] to match.groupValues[2]
    }

    private fun resolveUriFileName(uri: Uri): String? {
        return appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }

    private fun createInitialStages(includeBuild: Boolean): List<BuildStage> {
        val list = mutableListOf(
            BuildStage("verify", "stage_verify", StageStatus.COMPLETED),
            BuildStage("prepare", "stage_prepare", StageStatus.COMPLETED),
            BuildStage("upload", "stage_upload", StageStatus.RUNNING)
        )
        if (includeBuild) {
            list.addAll(
                listOf(
                    BuildStage("env", "stage_env"),
                    BuildStage("deps", "stage_deps"),
                    BuildStage("build", "stage_build"),
                    BuildStage("extract", "stage_extract"),
                    BuildStage("upload_apk", "stage_upload_apk"),
                    BuildStage("ready", "stage_ready")
                )
            )
        }
        return list
    }
}
