package com.novabuild.app.data

import android.content.Context
import com.novabuild.app.model.AppNotification
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.BuildStage
import com.novabuild.app.model.NotificationCategory
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.model.OperationType
import com.novabuild.app.model.ProjectItem
import com.novabuild.app.model.ProjectSourceType
import com.novabuild.app.model.ProjectType
import com.novabuild.app.model.StageStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class LocalDataStore private constructor(context: Context) {
    companion object {
        @Volatile
        private var INSTANCE: LocalDataStore? = null

        fun getInstance(context: Context): LocalDataStore =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalDataStore(context.applicationContext).also { INSTANCE = it }
            }
    }
    private val storeDir = File(context.filesDir, "nova_store").apply { mkdirs() }
    private val projectsFile = File(storeDir, "projects.json")
    private val recordsFile = File(storeDir, "records.json")
    private val notificationsFile = File(storeDir, "notifications.json")

    private val _projects = MutableStateFlow<List<ProjectItem>>(emptyList())
    val projects: StateFlow<List<ProjectItem>> = _projects.asStateFlow()

    private val _records = MutableStateFlow<List<BuildRecord>>(emptyList())
    val records: StateFlow<List<BuildRecord>> = _records.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    private val lock = Any()

    init {
        loadAll()
    }

    private fun loadAll() {
        synchronized(lock) {
            _projects.value = readProjects()
            _records.value = readRecords()
            _notifications.value = readNotifications()
        }
    }

    fun upsertProject(project: ProjectItem) {
        synchronized(lock) {
            val current = _projects.value.toMutableList()
            val idx = current.indexOfFirst { it.id == project.id }
            if (idx >= 0) current[idx] = project else current.add(0, project)
            _projects.value = current
            writeAtomic(projectsFile, projectsToJson(current).toString())
        }
    }

    fun deleteProject(projectId: String) {
        synchronized(lock) {
            val updated = _projects.value.filterNot { it.id == projectId }
            _projects.value = updated
            writeAtomic(projectsFile, projectsToJson(updated).toString())
        }
    }

    fun upsertRecord(record: BuildRecord) {
        synchronized(lock) {
            val current = _records.value.toMutableList()
            val idx = current.indexOfFirst { it.id == record.id }
            if (idx >= 0) current[idx] = record else current.add(0, record)
            val sorted = current.sortedByDescending { it.startedAt }
            _records.value = sorted
            writeAtomic(recordsFile, recordsToJson(sorted).toString())
        }
    }

    fun deleteRecord(recordId: String) {
        synchronized(lock) {
            val updated = _records.value.filterNot { it.id == recordId }
            _records.value = updated
            writeAtomic(recordsFile, recordsToJson(updated).toString())
        }
    }

    fun clearRecords() {
        synchronized(lock) {
            _records.value = emptyList()
            writeAtomic(recordsFile, "[]")
        }
    }

    fun addNotification(notification: AppNotification) {
        synchronized(lock) {
            val updated = (listOf(notification) + _notifications.value).take(100)
            _notifications.value = updated
            writeAtomic(notificationsFile, notificationsToJson(updated).toString())
        }
    }

    fun markAllNotificationsRead() {
        synchronized(lock) {
            val updated = _notifications.value.map { it.copy(isRead = true) }
            _notifications.value = updated
            writeAtomic(notificationsFile, notificationsToJson(updated).toString())
        }
    }

    fun clearNotifications() {
        synchronized(lock) {
            _notifications.value = emptyList()
            writeAtomic(notificationsFile, "[]")
        }
    }

    fun clearAll() {
        synchronized(lock) {
            _projects.value = emptyList()
            _records.value = emptyList()
            _notifications.value = emptyList()
            writeAtomic(projectsFile, "[]")
            writeAtomic(recordsFile, "[]")
            writeAtomic(notificationsFile, "[]")
        }
    }

    fun exportDataJson(): JSONObject = synchronized(lock) {
        JSONObject().apply {
            put("projects", projectsToJson(_projects.value))
            put("records", recordsToJson(_records.value))
        }
    }

    fun importDataJson(root: JSONObject) {
        synchronized(lock) {
            val pArr = root.optJSONArray("projects")
            if (pArr != null) {
                val parsed = parseProjectsArray(pArr)
                _projects.value = parsed
                writeAtomic(projectsFile, projectsToJson(parsed).toString())
            }
            val rArr = root.optJSONArray("records")
            if (rArr != null) {
                val parsed = parseRecordsArray(rArr)
                _records.value = parsed
                writeAtomic(recordsFile, recordsToJson(parsed).toString())
            }
        }
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content)
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    }

    private fun readProjects(): List<ProjectItem> {
        if (!projectsFile.exists()) return emptyList()
        return try {
            parseProjectsArray(JSONArray(projectsFile.readText()))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun readRecords(): List<BuildRecord> {
        if (!recordsFile.exists()) return emptyList()
        return try {
            parseRecordsArray(JSONArray(recordsFile.readText()))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun readNotifications(): List<AppNotification> {
        if (!notificationsFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(notificationsFile.readText())
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                AppNotification(
                    id = obj.optString("id"),
                    category = NotificationCategory.fromKey(obj.optString("category")),
                    title = obj.optString("title"),
                    message = obj.optString("message"),
                    timestamp = obj.optLong("timestamp"),
                    isRead = obj.optBoolean("isRead", false),
                    relatedRecordId = obj.optString("relatedRecordId")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun projectsToJson(list: List<ProjectItem>): JSONArray = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("description", p.description)
                put("projectType", p.projectType.key)
                put("sourceType", p.sourceType.key)
                put("sourceUri", p.sourceUri)
                put("repoOwner", p.repoOwner)
                put("repoName", p.repoName)
                put("branch", p.branch)
                put("isPrivate", p.isPrivate)
                put("netlifySiteId", p.netlifySiteId)
                put("netlifyUrl", p.netlifyUrl)
                put("lastBuildStatus", p.lastBuildStatus.key)
                put("lastBuildAt", p.lastBuildAt)
                put("lastApkUrl", p.lastApkUrl)
                put("lastApkSizeBytes", p.lastApkSizeBytes)
                put("createdAt", p.createdAt)
            })
        }
    }

    private fun parseProjectsArray(arr: JSONArray): List<ProjectItem> = List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        ProjectItem(
            id = obj.optString("id"),
            name = obj.optString("name"),
            description = obj.optString("description"),
            projectType = ProjectType.fromKey(obj.optString("projectType")),
            sourceType = ProjectSourceType.fromKey(obj.optString("sourceType")),
            sourceUri = obj.optString("sourceUri"),
            repoOwner = obj.optString("repoOwner"),
            repoName = obj.optString("repoName"),
            branch = obj.optString("branch", "main"),
            isPrivate = obj.optBoolean("isPrivate", false),
            netlifySiteId = obj.optString("netlifySiteId"),
            netlifyUrl = obj.optString("netlifyUrl"),
            lastBuildStatus = OperationStatus.fromKey(obj.optString("lastBuildStatus")),
            lastBuildAt = obj.optLong("lastBuildAt"),
            lastApkUrl = obj.optString("lastApkUrl"),
            lastApkSizeBytes = obj.optLong("lastApkSizeBytes"),
            createdAt = obj.optLong("createdAt")
        )
    }

    private fun recordsToJson(list: List<BuildRecord>): JSONArray = JSONArray().apply {
        list.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("projectId", r.projectId)
                put("projectName", r.projectName)
                put("projectType", r.projectType.key)
                put("operationType", r.operationType.key)
                put("status", r.status.key)
                put("repoFullName", r.repoFullName)
                put("branch", r.branch)
                put("runId", r.runId)
                put("runNumber", r.runNumber)
                put("actionsUrl", r.actionsUrl)
                put("releaseUrl", r.releaseUrl)
                put("apkDownloadUrl", r.apkDownloadUrl)
                put("apkApiDownloadUrl", r.apkApiDownloadUrl)
                put("apkFileName", r.apkFileName)
                put("apkSizeBytes", r.apkSizeBytes)
                put("apkVersion", r.apkVersion)
                put("apkSourceLabel", r.apkSourceLabel)
                put("netlifySiteId", r.netlifySiteId)
                put("netlifyUrl", r.netlifyUrl)
                put("progressPercent", r.progressPercent)
                put("errorMessage", r.errorMessage)
                put("logsExcerpt", r.logsExcerpt)
                put("startedAt", r.startedAt)
                put("finishedAt", r.finishedAt)
                put("isPrivateRepo", r.isPrivateRepo)
                put("stages", JSONArray().apply {
                    r.stages.forEach { st ->
                        put(JSONObject().apply {
                            put("id", st.id)
                            put("titleKey", st.titleKey)
                            put("status", st.status.name)
                            put("detail", st.detail)
                        })
                    }
                })
            })
        }
    }

    private fun parseRecordsArray(arr: JSONArray): List<BuildRecord> = List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        val stArr = obj.optJSONArray("stages") ?: JSONArray()
        val stages = List(stArr.length()) { j ->
            val st = stArr.getJSONObject(j)
            BuildStage(
                id = st.optString("id"),
                titleKey = st.optString("titleKey"),
                status = try {
                    StageStatus.valueOf(st.optString("status", StageStatus.PENDING.name))
                } catch (_: Exception) {
                    StageStatus.PENDING
                },
                detail = st.optString("detail")
            )
        }
        BuildRecord(
            id = obj.optString("id"),
            projectId = obj.optString("projectId"),
            projectName = obj.optString("projectName"),
            projectType = ProjectType.fromKey(obj.optString("projectType")),
            operationType = OperationType.fromKey(obj.optString("operationType")),
            status = OperationStatus.fromKey(obj.optString("status")),
            repoFullName = obj.optString("repoFullName"),
            branch = obj.optString("branch", "main"),
            runId = obj.optLong("runId"),
            runNumber = obj.optInt("runNumber"),
            actionsUrl = obj.optString("actionsUrl"),
            releaseUrl = obj.optString("releaseUrl"),
            apkDownloadUrl = obj.optString("apkDownloadUrl"),
            apkApiDownloadUrl = obj.optString("apkApiDownloadUrl"),
            apkFileName = obj.optString("apkFileName"),
            apkSizeBytes = obj.optLong("apkSizeBytes"),
            apkVersion = obj.optString("apkVersion"),
            apkSourceLabel = obj.optString("apkSourceLabel"),
            netlifySiteId = obj.optString("netlifySiteId"),
            netlifyUrl = obj.optString("netlifyUrl"),
            progressPercent = obj.optInt("progressPercent"),
            stages = stages,
            errorMessage = obj.optString("errorMessage"),
            logsExcerpt = obj.optString("logsExcerpt"),
            startedAt = obj.optLong("startedAt"),
            finishedAt = obj.optLong("finishedAt"),
            isPrivateRepo = obj.optBoolean("isPrivateRepo", false)
        )
    }

    private fun notificationsToJson(list: List<AppNotification>): JSONArray = JSONArray().apply {
        list.forEach { n ->
            put(JSONObject().apply {
                put("id", n.id)
                put("category", n.category.key)
                put("title", n.title)
                put("message", n.message)
                put("timestamp", n.timestamp)
                put("isRead", n.isRead)
                put("relatedRecordId", n.relatedRecordId)
            })
        }
    }
}
