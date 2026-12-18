package com.novabuild.app.network

import android.util.Base64
import com.novabuild.app.model.GitHubArtifact
import com.novabuild.app.model.GitHubBranch
import com.novabuild.app.model.GitHubContentItem
import com.novabuild.app.model.GitHubJob
import com.novabuild.app.model.GitHubJobStep
import com.novabuild.app.model.GitHubRelease
import com.novabuild.app.model.GitHubReleaseAsset
import com.novabuild.app.model.GitHubRepo
import com.novabuild.app.model.GitHubUser
import com.novabuild.app.model.GitHubWorkflowRun
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

class GitHubApiClient {
    companion object {
        private const val BASE_URL = "https://api.github.com"
        private const val UPLOADS_URL = "https://uploads.github.com"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private fun baseRequest(url: String, token: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "NovaBuild-Android/1.0")
            .apply {
                if (token.isNotBlank()) {
                    header("Authorization", "Bearer $token")
                }
            }

    suspend fun verifyAndFetchUser(token: String): GitHubUser {
        val trimmed = token.trim()
        require(trimmed.isNotBlank()) { "Token cannot be empty" }
        val tokenType = when {
            trimmed.startsWith("github_pat_") -> "Fine-grained PAT"
            trimmed.startsWith("ghp_") -> "Classic PAT"
            else -> "Personal Access Token"
        }
        return HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/user", trimmed).get().build() }
        ) { response, body ->
            val obj = JSONObject(body)
            val scopesHeader = response.header("X-OAuth-Scopes").orEmpty()
            val scopes = scopesHeader.split(",").map { it.trim() }.filter { it.isNotBlank() }
            val isFineGrained = trimmed.startsWith("github_pat_") || scopes.isEmpty()
            val hasRepo = isFineGrained || scopes.any { it == "repo" || it == "public_repo" }
            val hasWorkflow = isFineGrained || scopes.any { it == "workflow" || it == "repo" }
            GitHubUser(
                login = obj.optString("login"),
                name = obj.optString("name").ifBlank { obj.optString("login") },
                avatarUrl = obj.optString("avatar_url"),
                email = obj.optString("email").takeIf { it != "null" }.orEmpty(),
                htmlUrl = obj.optString("html_url"),
                tokenType = tokenType,
                scopes = if (scopes.isNotEmpty()) scopes else listOf("fine-grained (check repo/actions)"),
                hasRepoScope = hasRepo,
                hasWorkflowScope = hasWorkflow
            )
        }
    }

    suspend fun listRepositories(token: String): List<GitHubRepo> =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = {
                baseRequest("$BASE_URL/user/repos?sort=updated&per_page=100&affiliation=owner,collaborator", token)
                    .get()
                    .build()
            }
        ) { _, body ->
            val arr = JSONArray(body)
            List(arr.length()) { i -> parseRepo(arr.getJSONObject(i)) }
        }

    suspend fun getRepository(token: String, owner: String, repo: String): GitHubRepo =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo", token).get().build() }
        ) { _, body ->
            parseRepo(JSONObject(body))
        }

    suspend fun createRepository(
        token: String,
        name: String,
        description: String,
        isPrivate: Boolean,
        autoInit: Boolean = true
    ): GitHubRepo {
        val payload = JSONObject().apply {
            put("name", name.trim())
            put("description", description.trim())
            put("private", isPrivate)
            put("auto_init", autoInit)
        }.toString()
        return HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/user/repos", token)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, body ->
            parseRepo(JSONObject(body))
        }
    }

    fun sanitizeRepoName(raw: String): String {
        val cleaned = raw.trim().lowercase()
            .replace(Regex("[^a-z0-9._-]+"), "-")
            .replace(Regex("-{2,}"), "-")
            .trim('-', '.', '_')
            .take(90)
        return cleaned.ifBlank { "nova-project" }
    }

    /**
     * Always creates a brand-new repository with a unique name.
     * If the desired name is already taken (or taken concurrently), it retries
     * with -2, -3, ... suffixes so each project upload gets its own repository.
     */
    suspend fun createRepositoryUnique(
        token: String,
        desiredName: String,
        description: String,
        isPrivate: Boolean,
        existingNames: Set<String> = emptySet(),
        onAttempt: (String) -> Unit = {}
    ): GitHubRepo {
        val base = sanitizeRepoName(desiredName)
        val lowerExisting = existingNames.map { it.lowercase() }.toMutableSet()
        var lastError: Exception? = null
        for (index in 1..60) {
            val suffix = if (index == 1) "" else "-$index"
            val candidate = (base.take(90 - suffix.length) + suffix).trim('-', '.', '_').ifBlank { "nova-project$suffix" }
            if (candidate.lowercase() in lowerExisting) continue
            onAttempt(candidate)
            try {
                return createRepository(token, candidate, description, isPrivate, autoInit = true)
            } catch (e: ApiException) {
                lastError = e
                val msg = e.message.lowercase()
                val nameConflict = e.statusCode == 422 && (
                    msg.contains("already exists") || msg.contains("creation failed") ||
                    msg.contains("name") || msg.contains("validation failed")
                )
                if (nameConflict) {
                    lowerExisting.add(candidate.lowercase())
                    continue
                }
                throw e
            }
        }
        throw lastError ?: IllegalStateException("Could not find a unique repository name")
    }

    suspend fun deleteRepository(token: String, owner: String, repo: String) {
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo", token).delete().build() }
        ) { _, _ -> Unit }
    }

    suspend fun deleteWorkflowRun(token: String, owner: String, repo: String, runId: Long) {
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/actions/runs/$runId", token).delete().build()
            }
        ) { _, _ -> Unit }
    }

    suspend fun listBranches(token: String, owner: String, repo: String): List<GitHubBranch> =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/branches?per_page=100", token).get().build() }
        ) { _, body ->
            val arr = JSONArray(body)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                GitHubBranch(
                    name = obj.optString("name"),
                    commitSha = obj.optJSONObject("commit")?.optString("sha").orEmpty(),
                    protected = obj.optBoolean("protected", false)
                )
            }
        }

    suspend fun createBranch(token: String, owner: String, repo: String, newBranch: String, fromCommitSha: String) {
        val payload = JSONObject().apply {
            put("ref", "refs/heads/${newBranch.trim()}")
            put("sha", fromCommitSha)
        }.toString()
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/git/refs", token)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, _ -> Unit }
    }

    suspend fun listContents(
        token: String,
        owner: String,
        repo: String,
        path: String = "",
        branch: String = ""
    ): List<GitHubContentItem> {
        val cleanPath = path.trimStart('/')
        val encodedPath = cleanPath.split("/").filter { it.isNotEmpty() }.joinToString("/") { encodeSegment(it) }
        val refQuery = if (branch.isNotBlank()) "?ref=${encodeSegment(branch)}" else ""
        val url = if (encodedPath.isEmpty()) {
            "$BASE_URL/repos/$owner/$repo/contents$refQuery"
        } else {
            "$BASE_URL/repos/$owner/$repo/contents/$encodedPath$refQuery"
        }
        return HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest(url, token).get().build() }
        ) { _, body ->
            val trimmed = body.trim()
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                List(arr.length()) { i -> parseContentItem(arr.getJSONObject(i)) }
                    .sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
            } else {
                listOf(parseContentItem(JSONObject(trimmed)))
            }
        }
    }

    suspend fun readFileContent(
        token: String,
        owner: String,
        repo: String,
        path: String,
        branch: String = ""
    ): Pair<String, String> {
        val encodedPath = path.trimStart('/').split("/").joinToString("/") { encodeSegment(it) }
        val refQuery = if (branch.isNotBlank()) "?ref=${encodeSegment(branch)}" else ""
        return HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/contents/$encodedPath$refQuery", token).get().build() }
        ) { _, body ->
            val obj = JSONObject(body)
            val sha = obj.optString("sha")
            val contentB64 = obj.optString("content").replace("\n", "")
            val text = if (contentB64.isNotBlank()) {
                String(Base64.decode(contentB64, Base64.DEFAULT), Charsets.UTF_8)
            } else ""
            text to sha
        }
    }

    suspend fun upsertFileContent(
        token: String,
        owner: String,
        repo: String,
        path: String,
        bytes: ByteArray,
        message: String,
        branch: String,
        existingSha: String? = null
    ) {
        val cleanPath = path.trimStart('/')
        val encodedPath = cleanPath.split("/").joinToString("/") { encodeSegment(it) }
        val shaToUse = existingSha ?: tryGetFileSha(token, owner, repo, cleanPath, branch)
        val payload = JSONObject().apply {
            put("message", message)
            put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
            put("branch", branch)
            if (!shaToUse.isNullOrBlank()) put("sha", shaToUse)
        }.toString()
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/contents/$encodedPath", token)
                    .put(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, _ -> Unit }
    }

    suspend fun deleteFileContent(
        token: String,
        owner: String,
        repo: String,
        path: String,
        sha: String,
        message: String,
        branch: String
    ) {
        val encodedPath = path.trimStart('/').split("/").joinToString("/") { encodeSegment(it) }
        val payload = JSONObject().apply {
            put("message", message)
            put("sha", sha)
            put("branch", branch)
        }.toString()
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/contents/$encodedPath", token)
                    .delete(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, _ -> Unit }
    }

    private suspend fun tryGetFileSha(
        token: String,
        owner: String,
        repo: String,
        path: String,
        branch: String
    ): String? = try {
        val encodedPath = path.trimStart('/').split("/").joinToString("/") { encodeSegment(it) }
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/contents/$encodedPath?ref=${encodeSegment(branch)}", token)
                    .get()
                    .build()
            }
        ) { _, body ->
            JSONObject(body).optString("sha").takeIf { it.isNotBlank() }
        }
    } catch (_: Exception) {
        null
    }

    suspend fun ensureBranchExists(token: String, owner: String, repo: String, branch: String): Pair<String, String> {
        val cleanBranch = branch.trim().ifBlank { "main" }

        suspend fun tryHeadTree(branchName: String): Pair<String, String>? = try {
            val head = getBranchHeadSha(token, owner, repo, branchName)
            val tree = getCommitTreeSha(token, owner, repo, head)
            head to tree
        } catch (e: ApiException) {
            if (e.isAuthError || e.isPermissionError) throw e
            null
        }

        suspend fun branchesSafely(): List<GitHubBranch> = try {
            listBranches(token, owner, repo)
        } catch (e: ApiException) {
            if (e.isAuthError || e.isPermissionError) throw e
            emptyList()
        }

        // 1) Branch already exists
        tryHeadTree(cleanBranch)?.let { return it }

        // 2) Repo may still be initializing (auto_init can be briefly empty)
        var branches = branchesSafely()
        var waits = 0
        while (branches.isEmpty() && waits < 3) {
            delay(800L * (waits + 1))
            tryHeadTree(cleanBranch)?.let { return it }
            branches = branchesSafely()
            waits++
        }

        // 3) Target branch is missing but other branches exist: create it from the default branch
        val target = branches.firstOrNull { it.name.equals(cleanBranch, ignoreCase = true) }
        if (target != null) {
            val head = tryHeadTree(cleanBranch)?.first ?: target.commitSha
            val tree = try { getCommitTreeSha(token, owner, repo, head) } catch (_: Exception) { null }
            if (tree != null) return head to tree
        }
        val base = branches.firstOrNull()
        if (base != null) {
            val baseHead = base.commitSha
            val baseTree = try { getCommitTreeSha(token, owner, repo, baseHead) } catch (_: Exception) { null }
            if (baseTree != null) {
                try {
                    createBranch(token, owner, repo, cleanBranch, baseHead)
                } catch (e: ApiException) {
                    if (e.statusCode != 422) throw e
                }
                tryHeadTree(cleanBranch)?.let { return it }
                // Branch ref created at baseHead; its commit/tree are the same
                return baseHead to baseTree
            }
        }

        // 4) Completely empty repository: create the first commit through the Contents API
        //    WITHOUT a branch parameter (Git Data API blob/tree endpoints return 409 on empty repos;
        //    putting a file with a branch parameter can fail with "Object does not exist").
        val readmePath = "README.md"
        try {
            createInitialFile(
                token = token,
                owner = owner,
                repo = repo,
                path = readmePath,
                bytes = "# $repo\n\nInitialized by Nova Build.\n".toByteArray(Charsets.UTF_8),
                message = "chore: initialize repository"
            )
        } catch (e: ApiException) {
            // 422 usually means the initial commit already appeared concurrently
            if (e.statusCode != 422 && e.statusCode != 409) throw e
        }

        // Poll for the newly created branch
        for (attempt in 0 until 6) {
            tryHeadTree(cleanBranch)?.let { return it }
            if (attempt < 5) delay(600L * (attempt + 1))
        }
        branches = branchesSafely()
        val created = branches.firstOrNull { it.name.equals(cleanBranch, ignoreCase = true) }
            ?: branches.firstOrNull()
        if (created != null) {
            val head = created.commitSha.ifBlank { tryHeadTree(created.name)?.first.orEmpty() }
            if (head.isNotBlank()) {
                val tree = try { getCommitTreeSha(token, owner, repo, head) } catch (_: Exception) { null }
                if (tree != null) {
                    if (!created.name.equals(cleanBranch, ignoreCase = true)) {
                        try {
                            createRef(token, owner, repo, cleanBranch, head)
                        } catch (e: ApiException) {
                            if (e.statusCode != 422) throw e
                        }
                    }
                    try {
                        updateDefaultBranch(token, owner, repo, cleanBranch)
                    } catch (_: Exception) {
                    }
                    val targetHead = tryHeadTree(cleanBranch)
                    return targetHead ?: (head to tree)
                }
            }
        }
        // Final direct attempt for target branch
        tryHeadTree(cleanBranch)?.let { return it }
        throw IllegalStateException("Repository initialized but branch '$cleanBranch' could not be resolved")
    }

    suspend fun createInitialFile(
        token: String,
        owner: String,
        repo: String,
        path: String,
        bytes: ByteArray,
        message: String
    ) {
        val cleanPath = path.trimStart('/')
        val encodedPath = cleanPath.split("/").joinToString("/") { encodeSegment(it) }
        val payload = JSONObject().apply {
            put("message", message)
            put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
        }.toString()
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/contents/$encodedPath", token)
                    .put(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, _ -> Unit }
    }

    suspend fun createRef(token: String, owner: String, repo: String, branch: String, sha: String) {
        val clean = branch.trim().ifBlank { "main" }
        val payload = JSONObject().apply {
            put("ref", "refs/heads/$clean")
            put("sha", sha)
        }.toString()
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/git/refs", token)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, _ -> Unit }
    }

    private suspend fun updateDefaultBranch(token: String, owner: String, repo: String, branch: String) {
        val payload = JSONObject().apply { put("default_branch", branch) }.toString()
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo", token)
                    .patch(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, _ -> Unit }
    }

    private suspend fun getBranchHeadSha(token: String, owner: String, repo: String, branch: String): String =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/git/ref/heads/${encodeSegment(branch)}", token).get().build() }
        ) { _, body ->
            JSONObject(body).getJSONObject("object").getString("sha")
        }

    private suspend fun getCommitTreeSha(token: String, owner: String, repo: String, commitSha: String): String =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/git/commits/$commitSha", token).get().build() }
        ) { _, body ->
            JSONObject(body).getJSONObject("tree").getString("sha")
        }

    suspend fun createBlob(token: String, owner: String, repo: String, bytes: ByteArray): String {
        val payload = JSONObject().apply {
            put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
            put("encoding", "base64")
        }.toString()
        return HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/git/blobs", token)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, body ->
            JSONObject(body).getString("sha")
        }
    }

    suspend fun createTree(
        token: String,
        owner: String,
        repo: String,
        baseTreeSha: String?,
        entries: List<Triple<String, String, String>> // path, mode (100644/100755), blobSha
    ): String {
        val treeArr = JSONArray().apply {
            entries.forEach { (path, mode, sha) ->
                put(JSONObject().apply {
                    put("path", path)
                    put("mode", mode)
                    put("type", "blob")
                    put("sha", sha)
                })
            }
        }
        val payload = JSONObject().apply {
            if (!baseTreeSha.isNullOrBlank()) put("base_tree", baseTreeSha)
            put("tree", treeArr)
        }.toString()
        return HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/git/trees", token)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, body ->
            JSONObject(body).getString("sha")
        }
    }

    suspend fun createCommit(
        token: String,
        owner: String,
        repo: String,
        message: String,
        treeSha: String,
        parentSha: String?
    ): String {
        val payload = JSONObject().apply {
            put("message", message)
            put("tree", treeSha)
            if (!parentSha.isNullOrBlank()) {
                put("parents", JSONArray(listOf(parentSha)))
            }
        }.toString()
        return HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/git/commits", token)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, body ->
            JSONObject(body).getString("sha")
        }
    }

    suspend fun updateBranchRef(token: String, owner: String, repo: String, branch: String, commitSha: String) {
        val payload = JSONObject().apply {
            put("sha", commitSha)
            put("force", false)
        }.toString()
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/git/refs/heads/${encodeSegment(branch)}", token)
                    .patch(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, _ -> Unit }
    }

    suspend fun dispatchWorkflow(
        token: String,
        owner: String,
        repo: String,
        workflowFileName: String,
        branch: String
    ) {
        val payload = JSONObject().apply {
            put("ref", branch)
        }.toString()
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/actions/workflows/$workflowFileName/dispatches", token)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, _ -> Unit }
    }

    suspend fun listWorkflowRuns(
        token: String,
        owner: String,
        repo: String,
        branch: String? = null
    ): List<GitHubWorkflowRun> {
        val query = buildString {
            append("?per_page=30")
            if (!branch.isNullOrBlank()) append("&branch=${encodeSegment(branch)}")
        }
        return HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/actions/runs$query", token).get().build() }
        ) { _, body ->
            val arr = JSONObject(body).optJSONArray("workflow_runs") ?: JSONArray()
            List(arr.length()) { i -> parseWorkflowRun(arr.getJSONObject(i)) }
        }
    }

    /**
     * Lists runs of the Nova Build workflow only, so other workflows that may
     * exist in an imported project cannot be mistaken for the build run.
     */
    suspend fun listNovaWorkflowRuns(
        token: String,
        owner: String,
        repo: String,
        branch: String? = null,
        workflowFile: String = "nova-build.yml"
    ): List<GitHubWorkflowRun> {
        val query = buildString {
            append("?per_page=30")
            if (!branch.isNullOrBlank()) append("&branch=${encodeSegment(branch)}")
        }
        try {
            val runs = HttpClientProvider.executeWithRetry(
                isIdempotent = true,
                requestBuilder = {
                    val file = workflowFile.substringAfterLast('/')
                    baseRequest("$BASE_URL/repos/$owner/$repo/actions/workflows/${encodeSegment(file)}/runs$query", token)
                        .get().build()
                }
            ) { _, body ->
                val arr = JSONObject(body).optJSONArray("workflow_runs") ?: JSONArray()
                List(arr.length()) { i -> parseWorkflowRun(arr.getJSONObject(i)) }
            }
            if (runs.isNotEmpty()) return runs
        } catch (e: ApiException) {
            if (e.isAuthError || e.isPermissionError) throw e
        } catch (_: Exception) {
        }
        val all = try {
            listWorkflowRuns(token, owner, repo, branch)
        } catch (_: Exception) {
            emptyList()
        }
        val file = workflowFile.substringAfterLast('/')
        val filtered = all.filter { run ->
            run.workflowPath.isBlank() || run.workflowPath.substringAfterLast('/').equals(file, ignoreCase = true)
        }
        return filtered.ifEmpty { all }
    }

    suspend fun getWorkflowRun(token: String, owner: String, repo: String, runId: Long): GitHubWorkflowRun =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/actions/runs/$runId", token).get().build() }
        ) { _, body ->
            parseWorkflowRun(JSONObject(body))
        }

    suspend fun listRunJobs(token: String, owner: String, repo: String, runId: Long): List<GitHubJob> =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/actions/runs/$runId/jobs", token).get().build() }
        ) { _, body ->
            val arr = JSONObject(body).optJSONArray("jobs") ?: JSONArray()
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                val stepsArr = obj.optJSONArray("steps") ?: JSONArray()
                val steps = List(stepsArr.length()) { j ->
                    val s = stepsArr.getJSONObject(j)
                    GitHubJobStep(
                        name = s.optString("name"),
                        status = s.optString("status"),
                        conclusion = s.optString("conclusion").takeIf { it != "null" }.orEmpty(),
                        number = s.optInt("number")
                    )
                }
                GitHubJob(
                    id = obj.optLong("id"),
                    name = obj.optString("name"),
                    status = obj.optString("status"),
                    conclusion = obj.optString("conclusion").takeIf { it != "null" }.orEmpty(),
                    steps = steps
                )
            }
        }

    suspend fun getJobLogsTail(token: String, owner: String, repo: String, jobId: Long, maxChars: Int = 14000): String =
        withContext(Dispatchers.IO) {
            try {
                HttpClientProvider.client.newCall(
                    baseRequest("$BASE_URL/repos/$owner/$repo/actions/jobs/$jobId/logs", token).get().build()
                ).execute().use { response ->
                    if (!response.isSuccessful) return@use ""
                    val text = response.body?.string().orEmpty()
                    extractFailureExcerpt(text, maxChars)
                }
            } catch (_: Exception) {
                ""
            }
        }

    private fun extractFailureExcerpt(rawLog: String, maxChars: Int): String {
        if (rawLog.isBlank()) return ""
        val cleanedLines = rawLog.lines().map { line ->
            line.replace(Regex("^\\d{4}-\\d{2}-\\d{2}T[0-9:.]+Z\\s?"), "")
        }
        val compilerErrorIndex = cleanedLines.indexOfFirst { line ->
            line.contains(": error:") ||
                line.trimStart().startsWith("error:") ||
                Regex("\\.(java|kt|kts|xml|gradle):\\d+: error").containsMatchIn(line)
        }
        val markers = listOf(
            "What went wrong",
            "FAILURE: Build failed",
            "Execution failed for task",
            "Could not resolve all",
            "SDK location not found",
            "Unsupported class file major version",
            "##[error]"
        )
        val markerIndex = if (compilerErrorIndex >= 0) {
            compilerErrorIndex
        } else {
            val firstMarker = cleanedLines.indexOfFirst { line ->
                markers.any { line.contains(it, ignoreCase = true) }
            }
            if (firstMarker >= 0) {
                firstMarker
            } else {
                val fallback = cleanedLines.indexOfFirst { it.contains("error:", ignoreCase = true) }
                fallback
            }
        }
        val excerpt = if (markerIndex >= 0) {
            val start = (markerIndex - 3).coerceAtLeast(0)
            cleanedLines.subList(start, minOf(cleanedLines.size, start + 260)).joinToString("\n")
        } else {
            cleanedLines.takeLast(180).joinToString("\n")
        }
        return if (excerpt.length > maxChars) excerpt.take(maxChars) else excerpt
    }

    suspend fun listRunArtifacts(token: String, owner: String, repo: String, runId: Long): List<GitHubArtifact> =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/actions/runs/$runId/artifacts", token).get().build() }
        ) { _, body ->
            val arr = JSONObject(body).optJSONArray("artifacts") ?: JSONArray()
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                GitHubArtifact(
                    id = obj.optLong("id"),
                    name = obj.optString("name"),
                    sizeInBytes = obj.optLong("size_in_bytes"),
                    archiveDownloadUrl = obj.optString("archive_download_url"),
                    expired = obj.optBoolean("expired", false),
                    createdAt = obj.optString("created_at")
                )
            }
        }

    suspend fun listReleases(token: String, owner: String, repo: String): List<GitHubRelease> =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/releases?per_page=30", token).get().build() }
        ) { _, body ->
            val arr = JSONArray(body)
            List(arr.length()) { i -> parseRelease(arr.getJSONObject(i)) }
        }

    suspend fun createRelease(
        token: String,
        owner: String,
        repo: String,
        tagName: String,
        name: String,
        bodyText: String,
        prerelease: Boolean = false
    ): GitHubRelease {
        val payload = JSONObject().apply {
            put("tag_name", tagName.trim())
            put("name", name.trim())
            put("body", bodyText)
            put("draft", false)
            put("prerelease", prerelease)
        }.toString()
        return HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/repos/$owner/$repo/releases", token)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, body ->
            parseRelease(JSONObject(body))
        }
    }

    suspend fun deleteRelease(token: String, owner: String, repo: String, releaseId: Long) {
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = { baseRequest("$BASE_URL/repos/$owner/$repo/releases/$releaseId", token).delete().build() }
        ) { _, _ -> Unit }
    }

    suspend fun deleteReleaseByTag(token: String, owner: String, repo: String, tagName: String): Boolean {
        val tag = tagName.trim()
        if (tag.isBlank()) return false
        var deletedRelease = false
        try {
            val release = HttpClientProvider.executeWithRetry(
                isIdempotent = true,
                requestBuilder = {
                    baseRequest("$BASE_URL/repos/$owner/$repo/releases/tags/${encodeSegment(tag)}", token).get().build()
                }
            ) { _, body -> JSONObject(body) }
            val releaseId = release.optLong("id")
            if (releaseId > 0L) {
                try {
                    deleteRelease(token, owner, repo, releaseId)
                } catch (e: ApiException) {
                    if (e.statusCode != 404) throw e
                }
                deletedRelease = true
            }
        } catch (e: ApiException) {
            if (e.statusCode != 404) throw e
        }
        // Delete the git tag as well (ignore if already gone)
        try {
            HttpClientProvider.executeWithRetry(
                isIdempotent = false,
                requestBuilder = {
                    baseRequest("$BASE_URL/repos/$owner/$repo/git/refs/tags/${encodeSegment(tag)}", token).delete().build()
                }
            ) { _, _ -> Unit }
        } catch (e: ApiException) {
            if (e.statusCode != 404 && e.statusCode != 422) throw e
        }
        return deletedRelease
    }

    suspend fun uploadReleaseAsset(
        token: String,
        owner: String,
        repo: String,
        releaseId: Long,
        fileName: String,
        bytes: ByteArray
    ): GitHubReleaseAsset {
        val encodedName = encodeSegment(fileName)
        return HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                Request.Builder()
                    .url("$UPLOADS_URL/repos/$owner/$repo/releases/$releaseId/assets?name=$encodedName")
                    .header("Accept", "application/vnd.github+json")
                    .header("Authorization", "Bearer $token")
                    .header("User-Agent", "NovaBuild-Android/1.0")
                    .post(bytes.toRequestBody("application/vnd.android.package-archive".toMediaType()))
                    .build()
            }
        ) { _, body ->
            val obj = JSONObject(body)
            GitHubReleaseAsset(
                id = obj.optLong("id"),
                name = obj.optString("name"),
                size = obj.optLong("size"),
                browserDownloadUrl = obj.optString("browser_download_url"),
                apiUrl = obj.optString("url"),
                contentType = obj.optString("content_type")
            )
        }
    }

    suspend fun downloadFile(
        url: String,
        token: String?,
        destFile: File,
        isGitHubApiAsset: Boolean = false,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "NovaBuild-Android/1.0")
        if (!token.isNullOrBlank() && url.startsWith("https://api.github.com")) {
            builder.header("Authorization", "Bearer $token")
            builder.header("Accept", if (isGitHubApiAsset) "application/octet-stream" else "application/vnd.github+json")
        }
        HttpClientProvider.client.newCall(builder.get().build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw ApiException(response.code, "Download failed (HTTP ${response.code})")
            }
            val body = response.body ?: throw ApiException(500, "Empty response body")
            val total = body.contentLength()
            destFile.parentFile?.mkdirs()
            body.byteStream().use { input ->
                FileOutputStream(destFile).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        readTotal += read
                        onProgress(readTotal, total)
                    }
                }
            }
        }
    }

    private fun parseRepo(obj: JSONObject): GitHubRepo = GitHubRepo(
        id = obj.optLong("id"),
        name = obj.optString("name"),
        fullName = obj.optString("full_name"),
        ownerLogin = obj.optJSONObject("owner")?.optString("login").orEmpty(),
        description = obj.optString("description").takeIf { it != "null" }.orEmpty(),
        isPrivate = obj.optBoolean("private", false),
        defaultBranch = obj.optString("default_branch").takeIf { it.isNotBlank() && it != "null" } ?: "main",
        updatedAt = obj.optString("updated_at"),
        htmlUrl = obj.optString("html_url"),
        language = obj.optString("language").takeIf { it != "null" }.orEmpty(),
        sizeKb = obj.optLong("size")
    )

    private fun parseContentItem(obj: JSONObject): GitHubContentItem = GitHubContentItem(
        name = obj.optString("name"),
        path = obj.optString("path"),
        type = obj.optString("type"),
        size = obj.optLong("size"),
        sha = obj.optString("sha"),
        downloadUrl = obj.optString("download_url").takeIf { it != "null" }.orEmpty()
    )

    private fun parseWorkflowRun(obj: JSONObject): GitHubWorkflowRun = GitHubWorkflowRun(
        id = obj.optLong("id"),
        runNumber = obj.optInt("run_number"),
        name = obj.optString("name"),
        status = obj.optString("status"),
        conclusion = obj.optString("conclusion").takeIf { it != "null" }.orEmpty(),
        htmlUrl = obj.optString("html_url"),
        createdAt = obj.optString("created_at"),
        updatedAt = obj.optString("updated_at"),
        headBranch = obj.optString("head_branch"),
        workflowPath = obj.optString("path").takeIf { it != "null" }.orEmpty()
    )

    private fun parseRelease(obj: JSONObject): GitHubRelease {
        val assetsArr = obj.optJSONArray("assets") ?: JSONArray()
        val assets = List(assetsArr.length()) { i ->
            val a = assetsArr.getJSONObject(i)
            GitHubReleaseAsset(
                id = a.optLong("id"),
                name = a.optString("name"),
                size = a.optLong("size"),
                browserDownloadUrl = a.optString("browser_download_url"),
                apiUrl = a.optString("url"),
                contentType = a.optString("content_type")
            )
        }
        return GitHubRelease(
            id = obj.optLong("id"),
            tagName = obj.optString("tag_name"),
            name = obj.optString("name").ifBlank { obj.optString("tag_name") },
            body = obj.optString("body").takeIf { it != "null" }.orEmpty(),
            draft = obj.optBoolean("draft", false),
            prerelease = obj.optBoolean("prerelease", false),
            createdAt = obj.optString("created_at"),
            htmlUrl = obj.optString("html_url"),
            assets = assets
        )
    }

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
