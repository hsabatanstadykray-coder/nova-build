package com.novabuild.app.domain

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.novabuild.app.network.GitHubApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class DownloadedApkResult(
    val localCacheFile: File,
    val publicDisplayPath: String,
    val installUri: Uri,
    val sizeBytes: Long
)

object DownloadHelper {
    suspend fun downloadAndPrepareApk(
        context: Context,
        api: GitHubApiClient,
        url: String,
        token: String?,
        desiredFileName: String,
        isGitHubArtifactZip: Boolean,
        isGitHubApiAsset: Boolean,
        onProgress: (Int) -> Unit
    ): DownloadedApkResult = withContext(Dispatchers.IO) {
        val apksDir = File(context.cacheDir, "apks").apply { mkdirs() }
        val safeName = desiredFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }

        val tempDownload = File(apksDir, if (isGitHubArtifactZip) "artifact_${System.currentTimeMillis()}.zip" else safeName)
        api.downloadFile(
            url = url,
            token = token,
            destFile = tempDownload,
            isGitHubApiAsset = isGitHubApiAsset
        ) { read, total ->
            if (total > 0) {
                onProgress(((read * 90) / total).toInt().coerceIn(0, 90))
            }
        }

        val apkFile: File = if (isGitHubArtifactZip) {
            extractApkFromArtifactZip(tempDownload, File(apksDir, safeName)).also {
                tempDownload.delete()
            }
        } else {
            tempDownload
        }

        if (!apkFile.exists() || apkFile.length() < 100) {
            throw IllegalStateException("Downloaded APK file is empty or invalid.")
        }

        val publicPath = copyApkToDownloads(context, apkFile, safeName)
        onProgress(100)

        val providerUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        DownloadedApkResult(
            localCacheFile = apkFile,
            publicDisplayPath = publicPath,
            installUri = providerUri,
            sizeBytes = apkFile.length()
        )
    }

    private fun extractApkFromArtifactZip(zipFile: File, targetApk: File): File {
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                    FileOutputStream(targetApk).use { out ->
                        zis.copyTo(out)
                    }
                    zis.closeEntry()
                    return targetApk
                }
                zis.closeEntry()
            }
        }
        throw IllegalStateException("No .apk file found inside GitHub Actions artifact archive.")
    }

    private fun copyApkToDownloads(context: Context, sourceApk: File, fileName: String): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NovaBuild")
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceApk).use { it.copyTo(out) }
                }
                "Downloads/NovaBuild/$fileName"
            } else {
                sourceApk.absolutePath
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "NovaBuild")
            dir.mkdirs()
            val outFile = File(dir, fileName)
            FileInputStream(sourceApk).use { input ->
                FileOutputStream(outFile).use { out -> input.copyTo(out) }
            }
            outFile.absolutePath
        }
    }

    fun launchApkInstaller(context: Context, installUri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(installUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
