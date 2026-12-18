package com.novabuild.app.model

import androidx.compose.ui.graphics.Color

enum class AppLanguage(val code: String, val displayName: String, val isRtl: Boolean) {
    ARABIC("ar", "العربية", true),
    KURDISH("ckb", "کوردی سۆرانی", true),
    ENGLISH("en", "English", false);

    companion object {
        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: ARABIC
    }
}

enum class ThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class BorderPreset(val key: String, val colorHex: Long) {
    GOLD("gold", 0xFFF59E0B),
    BLUE("blue", 0xFF3B82F6),
    PURPLE("purple", 0xFFA855F7),
    PINK("pink", 0xFFEC4899),
    RED("red", 0xFFEF4444),
    GREEN("green", 0xFF10B981),
    CYAN("cyan", 0xFF06B6D4),
    ORANGE("orange", 0xFFF97316),
    SILVER("silver", 0xFFE2E8F0),
    CUSTOM("custom", 0xFFF59E0B);

    fun toColor(customColorArgb: Long): Color =
        if (this == CUSTOM) Color(customColorArgb) else Color(colorHex)

    companion object {
        fun fromKey(key: String?): BorderPreset = entries.firstOrNull { it.key == key } ?: GOLD
    }
}

data class ThemeSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val borderPreset: BorderPreset = BorderPreset.GOLD,
    val customColorArgb: Long = 0xFFF59E0B,
    val glowIntensity: Float = 0.78f,
    val borderOpacity: Float = 0.88f,
    val shadowStrength: Float = 0.70f,
    val glowEnabled: Boolean = true,
    val fontScale: Float = 1.0f
) {
    val activeAccentColor: Color
        get() = borderPreset.toColor(customColorArgb)
}

data class BuildSettings(
    val flutterChannel: String = "stable",
    val gradleTask: String = "assembleRelease",
    val jdkVersion: String = "17",
    val createReleaseByDefault: Boolean = true,
    val autoGenerateWorkflow: Boolean = true,
    val releaseRetentionCount: Int = 10,
    val skipSensitiveFiles: Boolean = true,
    val runFlutterTests: Boolean = false
)

data class NotificationSettings(
    val enabled: Boolean = true,
    val buildStarted: Boolean = true,
    val buildSuccess: Boolean = true,
    val buildFailure: Boolean = true,
    val netlifyDeploy: Boolean = true
)

enum class ProjectType(
    val key: String,
    val displayName: String,
    val supportsApkBuild: Boolean,
    val supportsNetlify: Boolean
) {
    FLUTTER("flutter", "Flutter", true, true),
    ANDROID_KOTLIN("android_kotlin", "Android Native (Kotlin)", true, false),
    ANDROID_JAVA("android_java", "Android Native (Java)", true, false),
    GRADLE("gradle", "Gradle Project", true, false),
    REACT_NATIVE("react_native", "React Native", true, false),
    IONIC_CAPACITOR("ionic_capacitor", "Ionic / Capacitor", true, true),
    WEB_STATIC("web_static", "HTML / CSS / JS Web", false, true),
    OTHER("other", "Other Project", false, true);

    companion object {
        fun fromKey(key: String?): ProjectType = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

enum class ProjectSourceType(val key: String) {
    FOLDER_SAF("folder"),
    ZIP_FILE("zip"),
    GITHUB_URL("github_url"),
    EXISTING_REPO("existing_repo");

    companion object {
        fun fromKey(key: String?): ProjectSourceType = entries.firstOrNull { it.key == key } ?: FOLDER_SAF
    }
}

data class ProjectDetectionResult(
    val detectedType: ProjectType,
    val confidenceLabel: String,
    val filesCount: Int,
    val totalBytes: Long,
    val skippedSensitiveCount: Int,
    val skippedBuildArtifactsCount: Int,
    val detectedFiles: List<String>,
    val warnings: List<String>,
    val canBuildApk: Boolean,
    val suggestedWorkflowYaml: String,
    val gradleSummary: String = "",
    val flutterSummary: String = ""
)

data class ProjectItem(
    val id: String,
    val name: String,
    val description: String = "",
    val projectType: ProjectType,
    val sourceType: ProjectSourceType,
    val sourceUri: String = "",
    val repoOwner: String = "",
    val repoName: String = "",
    val branch: String = "main",
    val isPrivate: Boolean = false,
    val netlifySiteId: String = "",
    val netlifyUrl: String = "",
    val lastBuildStatus: OperationStatus = OperationStatus.IDLE,
    val lastBuildAt: Long = 0L,
    val lastApkUrl: String = "",
    val lastApkSizeBytes: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
) {
    val fullRepoName: String
        get() = if (repoOwner.isNotBlank() && repoName.isNotBlank()) "$repoOwner/$repoName" else ""
}

enum class OperationType(val key: String) {
    BUILD_APK("build_apk"),
    UPLOAD("upload"),
    NETLIFY_DEPLOY("netlify_deploy"),
    RELEASE("release");

    companion object {
        fun fromKey(key: String?): OperationType = entries.firstOrNull { it.key == key } ?: BUILD_APK
    }
}

enum class OperationStatus(val key: String) {
    IDLE("idle"),
    IN_PROGRESS("in_progress"),
    SUCCESS("success"),
    FAILED("failed"),
    CANCELLED("cancelled");

    companion object {
        fun fromKey(key: String?): OperationStatus = entries.firstOrNull { it.key == key } ?: IDLE
    }
}

enum class StageStatus {
    PENDING,
    RUNNING,
    COMPLETED,
    FAILED,
    SKIPPED
}

data class BuildStage(
    val id: String,
    val titleKey: String,
    val status: StageStatus = StageStatus.PENDING,
    val detail: String = ""
)

data class BuildRecord(
    val id: String,
    val projectId: String,
    val projectName: String,
    val projectType: ProjectType,
    val operationType: OperationType,
    val status: OperationStatus,
    val repoFullName: String = "",
    val branch: String = "main",
    val runId: Long = 0L,
    val runNumber: Int = 0,
    val actionsUrl: String = "",
    val releaseUrl: String = "",
    val apkDownloadUrl: String = "",
    val apkApiDownloadUrl: String = "",
    val apkFileName: String = "",
    val apkSizeBytes: Long = 0L,
    val apkVersion: String = "",
    val apkSourceLabel: String = "",
    val netlifySiteId: String = "",
    val netlifyUrl: String = "",
    val progressPercent: Int = 0,
    val stages: List<BuildStage> = emptyList(),
    val errorMessage: String = "",
    val logsExcerpt: String = "",
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long = 0L,
    val isPrivateRepo: Boolean = false
)

data class GitHubUser(
    val login: String,
    val name: String,
    val avatarUrl: String,
    val email: String,
    val htmlUrl: String,
    val tokenType: String,
    val scopes: List<String>,
    val hasRepoScope: Boolean,
    val hasWorkflowScope: Boolean
)

data class GitHubRepo(
    val id: Long,
    val name: String,
    val fullName: String,
    val ownerLogin: String,
    val description: String,
    val isPrivate: Boolean,
    val defaultBranch: String,
    val updatedAt: String,
    val htmlUrl: String,
    val language: String,
    val sizeKb: Long
)

data class GitHubBranch(
    val name: String,
    val commitSha: String,
    val protected: Boolean
)

data class GitHubContentItem(
    val name: String,
    val path: String,
    val type: String, // "file" or "dir"
    val size: Long,
    val sha: String,
    val downloadUrl: String
)

data class GitHubWorkflowRun(
    val id: Long,
    val runNumber: Int,
    val name: String,
    val status: String, // queued, in_progress, completed
    val conclusion: String, // success, failure, cancelled, etc.
    val htmlUrl: String,
    val createdAt: String,
    val updatedAt: String,
    val headBranch: String,
    val workflowPath: String = ""
)

data class GitHubJobStep(
    val name: String,
    val status: String,
    val conclusion: String,
    val number: Int
)

data class GitHubJob(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String,
    val steps: List<GitHubJobStep>
)

data class GitHubArtifact(
    val id: Long,
    val name: String,
    val sizeInBytes: Long,
    val archiveDownloadUrl: String,
    val expired: Boolean,
    val createdAt: String
)

data class GitHubReleaseAsset(
    val id: Long,
    val name: String,
    val size: Long,
    val browserDownloadUrl: String,
    val apiUrl: String,
    val contentType: String
)

data class GitHubRelease(
    val id: Long,
    val tagName: String,
    val name: String,
    val body: String,
    val draft: Boolean,
    val prerelease: Boolean,
    val createdAt: String,
    val htmlUrl: String,
    val assets: List<GitHubReleaseAsset>
)

data class NetlifyUser(
    val id: String,
    val fullName: String,
    val email: String,
    val avatarUrl: String
)

data class NetlifySite(
    val id: String,
    val name: String,
    val url: String,
    val sslUrl: String,
    val adminUrl: String,
    val updatedAt: String,
    val state: String,
    val deployUrl: String
)

data class NetlifyDeploy(
    val id: String,
    val siteId: String,
    val state: String, // uploading, uploaded, processing, ready, error
    val url: String,
    val sslUrl: String,
    val adminUrl: String,
    val errorMessage: String,
    val createdAt: String
)

enum class NotificationCategory(val key: String) {
    BUILD_STARTED("build_started"),
    BUILD_SUCCESS("build_success"),
    BUILD_FAILED("build_failed"),
    APK_READY("apk_ready"),
    NETLIFY_SUCCESS("netlify_success"),
    NETLIFY_FAILED("netlify_failed"),
    TOKEN_EXPIRED("token_expired"),
    INSUFFICIENT_PERMS("insufficient_perms");

    companion object {
        fun fromKey(key: String?): NotificationCategory = entries.firstOrNull { it.key == key } ?: BUILD_STARTED
    }
}

data class AppNotification(
    val id: String,
    val category: NotificationCategory,
    val title: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val relatedRecordId: String = ""
)

data class UploadProgressState(
    val active: Boolean = false,
    val currentFile: String = "",
    val uploadedFiles: Int = 0,
    val totalFiles: Int = 0,
    val uploadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val statusMessage: String = "",
    val fileErrors: List<String> = emptyList()
)

data class FileUploadEntry(
    val relativePath: String,
    val bytes: ByteArray,
    val size: Long
)
