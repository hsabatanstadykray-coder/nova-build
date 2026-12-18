package com.novabuild.app.domain

import com.novabuild.app.model.FileUploadEntry
import com.novabuild.app.model.UploadProgressState
import com.novabuild.app.network.GitHubApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ProjectUploadService {

    suspend fun uploadProjectFilesToGitHub(
        api: GitHubApiClient,
        token: String,
        owner: String,
        repo: String,
        branch: String,
        files: List<FileUploadEntry>,
        workflowYaml: String?,
        commitMessage: String,
        onProgress: (UploadProgressState) -> Unit
    ) = withContext(Dispatchers.IO) {
        val allEntries = files.toMutableList()
        if (!workflowYaml.isNullOrBlank()) {
            // Skip the project's own GitHub workflows so they cannot trigger extra/failing CI runs;
            // Nova Build uploads and controls its own workflow file below.
            allEntries.removeAll {
                it.relativePath.startsWith(".github/workflows/", ignoreCase = true)
            }
            allEntries.add(
                FileUploadEntry(
                    relativePath = ".github/workflows/nova-build.yml",
                    bytes = workflowYaml.toByteArray(Charsets.UTF_8),
                    size = workflowYaml.toByteArray(Charsets.UTF_8).size.toLong()
                )
            )
        }

        val totalFiles = allEntries.size
        val totalBytes = allEntries.sumOf { it.size }.coerceAtLeast(1L)
        onProgress(
            UploadProgressState(
                active = true,
                currentFile = "Preparing repository branch...",
                uploadedFiles = 0,
                totalFiles = totalFiles,
                uploadedBytes = 0L,
                totalBytes = totalBytes,
                statusMessage = "Initializing $owner/$repo ($branch)"
            )
        )

        val (headSha, baseTreeSha) = try {
            api.ensureBranchExists(token, owner, repo, branch)
        } catch (e: Exception) {
            throw IllegalStateException("Prepare branch '$branch' failed: ${e.message}", e)
        }

        val treeItems = mutableListOf<Triple<String, String, String>>()
        val fileErrors = mutableListOf<String>()
        var uploadedCount = 0
        var uploadedBytes = 0L

        for (entry in allEntries) {
            onProgress(
                UploadProgressState(
                    active = true,
                    currentFile = entry.relativePath,
                    uploadedFiles = uploadedCount,
                    totalFiles = totalFiles,
                    uploadedBytes = uploadedBytes,
                    totalBytes = totalBytes,
                    statusMessage = "Uploading ${entry.relativePath}",
                    fileErrors = fileErrors.toList()
                )
            )
            try {
                val blobSha = api.createBlob(token, owner, repo, entry.bytes)
                val fileName = entry.relativePath.substringAfterLast('/')
                val mode = if (fileName == "gradlew" || fileName.endsWith(".sh")) "100755" else "100644"
                treeItems.add(Triple(entry.relativePath, mode, blobSha))
                uploadedCount++
                uploadedBytes += entry.size
            } catch (e: Exception) {
                fileErrors.add("${entry.relativePath}: ${e.message}")
                throw IllegalStateException("Upload failed for ${entry.relativePath}: ${e.message}", e)
            }
        }

        onProgress(
            UploadProgressState(
                active = true,
                currentFile = "Creating Git Tree & Commit...",
                uploadedFiles = uploadedCount,
                totalFiles = totalFiles,
                uploadedBytes = uploadedBytes,
                totalBytes = totalBytes,
                statusMessage = "Finalizing commit on $branch",
                fileErrors = fileErrors
            )
        )

        val newTreeSha = try {
            api.createTree(token, owner, repo, baseTreeSha, treeItems)
        } catch (e: Exception) {
            throw IllegalStateException("Create Git Tree failed: ${e.message}", e)
        }
        val newCommitSha = try {
            api.createCommit(token, owner, repo, commitMessage, newTreeSha, headSha)
        } catch (e: Exception) {
            throw IllegalStateException("Create Git Commit failed: ${e.message}", e)
        }
        try {
            api.updateBranchRef(token, owner, repo, branch, newCommitSha)
        } catch (e: Exception) {
            throw IllegalStateException("Update Branch failed: ${e.message}", e)
        }

        onProgress(
            UploadProgressState(
                active = false,
                currentFile = "",
                uploadedFiles = totalFiles,
                totalFiles = totalFiles,
                uploadedBytes = totalBytes,
                totalBytes = totalBytes,
                statusMessage = "Upload complete",
                fileErrors = fileErrors
            )
        )
    }
}
