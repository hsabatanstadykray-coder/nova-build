package com.novabuild.app.domain

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.novabuild.app.model.BuildSettings
import com.novabuild.app.model.FileUploadEntry
import com.novabuild.app.model.ProjectDetectionResult
import com.novabuild.app.model.ProjectType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

object ProjectDetector {
    private const val MAX_GITHUB_FILE_BYTES = 45L * 1024L * 1024L // Safe under GitHub 50MB/100MB limits

    private val IGNORED_DIR_NAMES = setOf(
        ".git", ".gradle", ".idea", ".dart_tool", ".cxx", "build", "node_modules", "dist", "__pycache__"
    )

    private val SENSITIVE_FILENAMES = setOf(
        ".env", ".env.local", ".env.production", "local.properties",
        "secrets.properties", "keystore.properties", "service-account.json",
        "google-services.json", "id_rsa", "id_ed25519"
    )

    private val SENSITIVE_EXTENSIONS = setOf("jks", "keystore", "p12", "pfx", "pem", "key")

    fun isIgnoredPath(relativePath: String): Boolean {
        val parts = relativePath.trimStart('/').split("/")
        return parts.dropLast(1).any { it in IGNORED_DIR_NAMES }
    }

    fun isSensitivePath(relativePath: String): Boolean {
        val fileName = relativePath.substringAfterLast('/').lowercase()
        if (fileName in SENSITIVE_FILENAMES) return true
        val ext = fileName.substringAfterLast('.', "")
        if (ext in SENSITIVE_EXTENSIONS) return true
        return false
    }

    suspend fun inspectSafFolder(
        context: Context,
        treeUri: Uri,
        projectName: String,
        branch: String,
        buildSettings: BuildSettings
    ): ProjectDetectionResult = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalArgumentException("Unable to open selected folder")
        val paths = mutableListOf<String>()
        val fileContents = mutableMapOf<String, String>()
        var totalBytes = 0L
        var skippedSensitive = 0
        var skippedArtifacts = 0

        fun walk(dir: DocumentFile, prefix: String) {
            val children = dir.listFiles()
            for (child in children) {
                val name = child.name ?: continue
                val rel = if (prefix.isEmpty()) name else "$prefix/$name"
                if (child.isDirectory) {
                    if (name in IGNORED_DIR_NAMES) {
                        skippedArtifacts++
                    } else {
                        walk(child, rel)
                    }
                } else if (child.isFile) {
                    if (isSensitivePath(rel) && buildSettings.skipSensitiveFiles) {
                        skippedSensitive++
                        continue
                    }
                    val size = child.length().coerceAtLeast(0L)
                    totalBytes += size
                    paths.add(rel)
                    val lower = rel.lowercase()
                    if (lower.endsWith("pubspec.yaml") ||
                        lower.endsWith("package.json") ||
                        lower.endsWith("build.gradle") ||
                        lower.endsWith("build.gradle.kts") ||
                        lower.endsWith("settings.gradle") ||
                        lower.endsWith("settings.gradle.kts") ||
                        lower.endsWith("gradle-wrapper.properties") ||
                        lower.endsWith("androidmanifest.xml")
                    ) {
                        if (size in 1..200_000) {
                            context.contentResolver.openInputStream(child.uri)?.use { input ->
                                fileContents[rel] = input.bufferedReader().readText()
                            }
                        }
                    }
                }
            }
        }

        walk(root, "")
        analyzeFiles(projectName, branch, paths, fileContents, totalBytes, skippedSensitive, skippedArtifacts, buildSettings)
    }

    suspend fun inspectZipFile(
        context: Context,
        zipUri: Uri,
        projectName: String,
        branch: String,
        buildSettings: BuildSettings
    ): ProjectDetectionResult = withContext(Dispatchers.IO) {
        val rawPaths = mutableListOf<String>()
        val rawContents = mutableMapOf<String, String>()
        var totalBytes = 0L
        var skippedSensitive = 0
        var skippedArtifacts = 0

        context.contentResolver.openInputStream(zipUri)?.use { rawStream ->
            ZipInputStream(rawStream).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory) {
                        val rel = entry.name.replace("\\", "/").trimStart('/')
                        if (isIgnoredPath(rel)) {
                            skippedArtifacts++
                        } else if (isSensitivePath(rel) && buildSettings.skipSensitiveFiles) {
                            skippedSensitive++
                        } else {
                            rawPaths.add(rel)
                            val lower = rel.lowercase()
                            val needText = lower.endsWith("pubspec.yaml") ||
                                lower.endsWith("package.json") ||
                                lower.endsWith("build.gradle") ||
                                lower.endsWith("build.gradle.kts") ||
                                lower.endsWith("settings.gradle") ||
                                lower.endsWith("settings.gradle.kts") ||
                                lower.endsWith("gradle-wrapper.properties") ||
                                lower.endsWith("androidmanifest.xml")
                            val baos = ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var size = 0L
                            while (true) {
                                val r = zis.read(buf)
                                if (r == -1) break
                                size += r
                                if (needText && size <= 200_000) baos.write(buf, 0, r)
                            }
                            totalBytes += size
                            if (needText) {
                                rawContents[rel] = baos.toString("UTF-8")
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        } ?: throw IllegalArgumentException("Unable to open ZIP file")

        val stripped = stripCommonTopFolder(rawPaths)
        val normalizedContents = mutableMapOf<String, String>()
        val prefixToDrop = commonTopFolderPrefix(rawPaths)
        rawContents.forEach { (k, v) ->
            normalizedContents[if (prefixToDrop.isNotEmpty()) k.removePrefix(prefixToDrop) else k] = v
        }
        analyzeFiles(projectName, branch, stripped, normalizedContents, totalBytes, skippedSensitive, skippedArtifacts, buildSettings)
    }

    fun analyzeRepoFileNames(
        projectName: String,
        branch: String,
        paths: List<String>,
        buildSettings: BuildSettings
    ): ProjectDetectionResult = analyzeFiles(
        projectName = projectName,
        branch = branch,
        paths = paths,
        fileContents = emptyMap(),
        totalBytes = 0L,
        skippedSensitive = 0,
        skippedArtifacts = 0,
        buildSettings = buildSettings
    )

    private fun analyzeFiles(
        projectName: String,
        branch: String,
        paths: List<String>,
        fileContents: Map<String, String>,
        totalBytes: Long,
        skippedSensitive: Int,
        skippedArtifacts: Int,
        buildSettings: BuildSettings
    ): ProjectDetectionResult {
        val lowerPaths = paths.map { it.lowercase() }
        val hasPubspec = lowerPaths.any { it == "pubspec.yaml" || it.endsWith("/pubspec.yaml") }
        val hasPackageJson = lowerPaths.any { it == "package.json" }
        val hasCapacitor = lowerPaths.any { it.startsWith("capacitor.config.") || it == "ionic.config.json" }
        val hasGradle = lowerPaths.any {
            it == "settings.gradle" || it == "settings.gradle.kts" || it == "build.gradle" || it == "build.gradle.kts" || it == "gradlew"
        }
        val hasGradlew = lowerPaths.any { it == "gradlew" || it.endsWith("/gradlew") }
        val hasManifest = lowerPaths.any { it.endsWith("androidmanifest.xml") }
        val hasKotlinFiles = lowerPaths.any { it.endsWith(".kt") || it.endsWith(".kts") }
        val hasJavaFiles = lowerPaths.any { it.endsWith(".java") }
        val hasIndexHtml = lowerPaths.any { it == "index.html" || it.endsWith("/index.html") }

        val packageJsonText = fileContents.entries.firstOrNull { it.key.equals("package.json", true) }?.value.orEmpty()
        val pubspecText = fileContents.entries.firstOrNull { it.key.equals("pubspec.yaml", true) }?.value.orEmpty()
        val allGradleText = fileContents.filterKeys { it.lowercase().contains("gradle") }.values.joinToString("\n")

        val isReactNative = hasPackageJson && packageJsonText.contains("\"react-native\"")
        val isCapacitorInPkg = hasPackageJson && (packageJsonText.contains("@capacitor/") || packageJsonText.contains("@ionic/"))

        val detectedType = when {
            hasPubspec -> ProjectType.FLUTTER
            isReactNative -> ProjectType.REACT_NATIVE
            hasCapacitor || isCapacitorInPkg -> ProjectType.IONIC_CAPACITOR
            (hasGradle || hasManifest) && (hasKotlinFiles || allGradleText.contains("kotlin")) -> ProjectType.ANDROID_KOTLIN
            (hasGradle || hasManifest) && hasJavaFiles -> ProjectType.ANDROID_JAVA
            hasGradle -> ProjectType.GRADLE
            hasIndexHtml || hasPackageJson -> ProjectType.WEB_STATIC
            else -> ProjectType.OTHER
        }

        val warnings = mutableListOf<String>()
        if (detectedType in listOf(ProjectType.ANDROID_KOTLIN, ProjectType.ANDROID_JAVA, ProjectType.GRADLE) && !hasGradlew) {
            warnings.add("gradlew not found; workflow will use setup-gradle fallback.")
        }
        if (detectedType == ProjectType.FLUTTER && lowerPaths.none { it.startsWith("android/") }) {
            warnings.add("android/ folder missing in Flutter project; APK build requires Android platform folder.")
        }
        if (detectedType == ProjectType.WEB_STATIC) {
            warnings.add("Static Web projects cannot build a native APK directly; deploy to Netlify or wrap with Capacitor.")
        }
        if (skippedSensitive > 0) {
            warnings.add("$skippedSensitive sensitive/secret files (.env, keystores, keys) were automatically excluded.")
        }

        val gradleSummary = if (allGradleText.isNotBlank()) analyzeGradleText(allGradleText) else ""
        val flutterSummary = if (pubspecText.isNotBlank()) analyzePubspecText(pubspecText) else ""
        val canBuildApk = detectedType.supportsApkBuild && !(detectedType == ProjectType.FLUTTER && lowerPaths.none { it.startsWith("android/") } && paths.size > 1)

        val keyFiles = paths.filter { p ->
            val l = p.lowercase()
            l.endsWith("pubspec.yaml") || l.endsWith("package.json") || l.endsWith(".gradle") ||
                l.endsWith(".gradle.kts") || l == "gradlew" || l.endsWith("androidmanifest.xml") || l == "index.html"
        }.take(12)

        return ProjectDetectionResult(
            detectedType = detectedType,
            confidenceLabel = if (keyFiles.isNotEmpty()) "High (${keyFiles.size} build files)" else "Estimated",
            filesCount = paths.size,
            totalBytes = totalBytes,
            skippedSensitiveCount = skippedSensitive,
            skippedBuildArtifactsCount = skippedArtifacts,
            detectedFiles = keyFiles,
            warnings = warnings,
            canBuildApk = canBuildApk,
            suggestedWorkflowYaml = WorkflowGenerator.generateWorkflow(projectName, detectedType, branch, buildSettings),
            gradleSummary = gradleSummary,
            flutterSummary = flutterSummary
        )
    }

    fun analyzeGradleText(text: String): String {
        val compileSdk = Regex("compileSdk\\s*=?\\s*(\\d+)").find(text)?.groupValues?.getOrNull(1)
        val minSdk = Regex("minSdk\\s*=?\\s*(\\d+)").find(text)?.groupValues?.getOrNull(1)
        val targetSdk = Regex("targetSdk\\s*=?\\s*(\\d+)").find(text)?.groupValues?.getOrNull(1)
        val agp = Regex("com\\.android\\.application[\"']?\\)?\\s+version\\s+[\"']([^\"']+)[\"']").find(text)?.groupValues?.getOrNull(1)
        val kotlin = Regex("org\\.jetbrains\\.kotlin\\.android[\"']?\\)?\\s+version\\s+[\"']([^\"']+)[\"']").find(text)?.groupValues?.getOrNull(1)
        return buildString {
            appendLine("AGP: ${agp ?: "Not declared / subproject"}")
            appendLine("Kotlin: ${kotlin ?: "Not declared"}")
            appendLine("compileSdk: ${compileSdk ?: "?"} | minSdk: ${minSdk ?: "?"} | targetSdk: ${targetSdk ?: "?"}")
            if (text.contains("signingConfigs")) appendLine("Signing: signingConfigs block found")
            else appendLine("Signing: default debug/CI signing")
        }.trim()
    }

    fun analyzePubspecText(text: String): String {
        val name = Regex("^name:\\s*(.+)$", RegexOption.MULTILINE).find(text)?.groupValues?.getOrNull(1)?.trim()
        val version = Regex("^version:\\s*(.+)$", RegexOption.MULTILINE).find(text)?.groupValues?.getOrNull(1)?.trim()
        val sdk = Regex("sdk:\\s*[\"']?([^\"'\n]+)[\"']?").find(text)?.groupValues?.getOrNull(1)?.trim()
        return buildString {
            appendLine("Package: ${name ?: "Unknown"}")
            appendLine("Version: ${version ?: "Unknown"}")
            appendLine("Dart SDK: ${sdk ?: "Not specified"}")
            appendLine("Flutter SDK block: ${if (text.contains("flutter:")) "Present" else "Missing"}")
        }.trim()
    }

    suspend fun collectUploadEntriesFromFolder(
        context: Context,
        treeUri: Uri,
        skipSensitive: Boolean
    ): Pair<List<FileUploadEntry>, List<String>> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalArgumentException("Unable to open folder")
        val entries = mutableListOf<FileUploadEntry>()
        val warnings = mutableListOf<String>()

        fun walk(dir: DocumentFile, prefix: String) {
            for (child in dir.listFiles()) {
                val name = child.name ?: continue
                val rel = if (prefix.isEmpty()) name else "$prefix/$name"
                if (child.isDirectory) {
                    if (name !in IGNORED_DIR_NAMES) walk(child, rel)
                } else if (child.isFile) {
                    if (skipSensitive && isSensitivePath(rel)) {
                        warnings.add("Skipped sensitive file: $rel")
                        continue
                    }
                    val size = child.length()
                    if (size > MAX_GITHUB_FILE_BYTES) {
                        warnings.add("Skipped large file (>45MB): $rel")
                        continue
                    }
                    val bytes = context.contentResolver.openInputStream(child.uri)?.use { it.readBytes() }
                    if (bytes != null) {
                        entries.add(FileUploadEntry(rel, bytes, bytes.size.toLong()))
                    }
                }
            }
        }
        walk(root, "")
        entries to warnings
    }

    suspend fun collectUploadEntriesFromZip(
        context: Context,
        zipUri: Uri,
        skipSensitive: Boolean
    ): Pair<List<FileUploadEntry>, List<String>> = withContext(Dispatchers.IO) {
        val rawEntries = mutableListOf<FileUploadEntry>()
        val warnings = mutableListOf<String>()
        context.contentResolver.openInputStream(zipUri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory) {
                        val rel = entry.name.replace("\\", "/").trimStart('/')
                        if (!isIgnoredPath(rel)) {
                            if (skipSensitive && isSensitivePath(rel)) {
                                warnings.add("Skipped sensitive file: $rel")
                            } else {
                                val baos = ByteArrayOutputStream()
                                val buf = ByteArray(8192)
                                var tooBig = false
                                while (true) {
                                    val r = zis.read(buf)
                                    if (r == -1) break
                                    baos.write(buf, 0, r)
                                    if (baos.size() > MAX_GITHUB_FILE_BYTES) {
                                        tooBig = true
                                        break
                                    }
                                }
                                if (tooBig) {
                                    warnings.add("Skipped large file (>45MB): $rel")
                                } else {
                                    val bytes = baos.toByteArray()
                                    rawEntries.add(FileUploadEntry(rel, bytes, bytes.size.toLong()))
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        } ?: throw IllegalArgumentException("Unable to open ZIP file")

        val prefix = commonTopFolderPrefix(rawEntries.map { it.relativePath })
        val normalized = if (prefix.isNotEmpty()) {
            rawEntries.map { it.copy(relativePath = it.relativePath.removePrefix(prefix)) }
        } else {
            rawEntries
        }
        normalized to warnings
    }

    private fun commonTopFolderPrefix(paths: List<String>): String {
        if (paths.isEmpty()) return ""
        val firstSegments = paths.mapNotNull { p ->
            val idx = p.indexOf('/')
            if (idx > 0) p.substring(0, idx + 1) else null
        }
        if (firstSegments.size != paths.size) return ""
        val candidate = firstSegments.first()
        return if (firstSegments.all { it == candidate }) candidate else ""
    }

    private fun stripCommonTopFolder(paths: List<String>): List<String> {
        val prefix = commonTopFolderPrefix(paths)
        return if (prefix.isNotEmpty()) paths.map { it.removePrefix(prefix) } else paths
    }
}
