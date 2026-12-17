package com.novabuild.app.network

import com.novabuild.app.model.FileUploadEntry
import com.novabuild.app.model.NetlifyDeploy
import com.novabuild.app.model.NetlifySite
import com.novabuild.app.model.NetlifyUser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest

class NetlifyApiClient {
    companion object {
        private const val BASE_URL = "https://api.netlify.com/api/v1"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val ZIP_MEDIA = "application/zip".toMediaType()
        private val OCTET_MEDIA = "application/octet-stream".toMediaType()
    }

    private fun baseRequest(url: String, token: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${token.trim()}")
            .header("User-Agent", "NovaBuild-Android/1.0")

    suspend fun verifyAndFetchUser(token: String): NetlifyUser {
        val trimmed = token.trim()
        require(trimmed.isNotBlank()) { "Netlify token cannot be empty" }
        return HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/user", trimmed).get().build() }
        ) { _, body ->
            val obj = JSONObject(body)
            NetlifyUser(
                id = obj.optString("id"),
                fullName = obj.optString("full_name").ifBlank { obj.optString("email") },
                email = obj.optString("email"),
                avatarUrl = obj.optString("avatar_url").takeIf { it != "null" }.orEmpty()
            )
        }
    }

    suspend fun listSites(token: String): List<NetlifySite> =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/sites?per_page=100", token).get().build() }
        ) { _, body ->
            val arr = JSONArray(body)
            List(arr.length()) { i -> parseSite(arr.getJSONObject(i)) }
        }

    suspend fun createSite(token: String, customName: String = ""): NetlifySite {
        val payload = JSONObject().apply {
            val clean = customName.trim().lowercase().replace(Regex("[^a-z0-9-]"), "-")
            if (clean.isNotBlank()) put("name", clean)
        }.toString()
        return HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/sites", token)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, body ->
            parseSite(JSONObject(body))
        }
    }

    suspend fun listDeploys(token: String, siteId: String): List<NetlifyDeploy> =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/sites/$siteId/deploys?per_page=25", token).get().build() }
        ) { _, body ->
            val arr = JSONArray(body)
            List(arr.length()) { i -> parseDeploy(arr.getJSONObject(i)) }
        }

    suspend fun deployZip(token: String, siteId: String, zipBytes: ByteArray): NetlifyDeploy =
        HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/sites/$siteId/deploys", token)
                    .post(zipBytes.toRequestBody(ZIP_MEDIA))
                    .build()
            }
        ) { _, body ->
            parseDeploy(JSONObject(body))
        }

    suspend fun deployFilesDigest(
        token: String,
        siteId: String,
        files: List<FileUploadEntry>,
        onProgress: (uploaded: Int, total: Int, currentFile: String) -> Unit
    ): NetlifyDeploy {
        val shaToEntries = mutableMapOf<String, MutableList<FileUploadEntry>>()
        val filesJson = JSONObject()

        files.forEach { entry ->
            val normalizedPath = "/" + entry.relativePath.trimStart('/')
            val sha1 = sha1Hex(entry.bytes)
            filesJson.put(normalizedPath, sha1)
            shaToEntries.getOrPut(sha1) { mutableListOf() }.add(entry.copy(relativePath = normalizedPath))
        }

        val manifestPayload = JSONObject().apply {
            put("files", filesJson)
        }.toString()

        val (deploy, requiredShas) = HttpClientProvider.executeWithRetry(
            isIdempotent = false,
            requestBuilder = {
                baseRequest("$BASE_URL/sites/$siteId/deploys", token)
                    .post(manifestPayload.toRequestBody(JSON_MEDIA))
                    .build()
            }
        ) { _, body ->
            val obj = JSONObject(body)
            val reqArr = obj.optJSONArray("required") ?: JSONArray()
            val reqList = List(reqArr.length()) { i -> reqArr.optString(i) }.toSet()
            parseDeploy(obj) to reqList
        }

        val entriesToUpload = requiredShas.flatMap { sha -> shaToEntries[sha].orEmpty() }
        val total = entriesToUpload.size.coerceAtLeast(1)
        entriesToUpload.forEachIndexed { idx, entry ->
            onProgress(idx + 1, total, entry.relativePath)
            val encodedPath = entry.relativePath.trimStart('/')
                .split("/")
                .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            HttpClientProvider.executeWithRetry(
                isIdempotent = true,
                requestBuilder = {
                    baseRequest("$BASE_URL/deploys/${deploy.id}/files/$encodedPath", token)
                        .put(entry.bytes.toRequestBody(OCTET_MEDIA))
                        .build()
                }
            ) { _, _ -> Unit }
        }
        return deploy
    }

    suspend fun getDeployStatus(token: String, deployId: String): NetlifyDeploy =
        HttpClientProvider.executeWithRetry(
            isIdempotent = true,
            requestBuilder = { baseRequest("$BASE_URL/deploys/$deployId", token).get().build() }
        ) { _, body ->
            parseDeploy(JSONObject(body))
        }

    private fun parseSite(obj: JSONObject): NetlifySite {
        val pubDeploy = obj.optJSONObject("published_deploy")
        return NetlifySite(
            id = obj.optString("id"),
            name = obj.optString("name"),
            url = obj.optString("url"),
            sslUrl = obj.optString("ssl_url").ifBlank { obj.optString("url") },
            adminUrl = obj.optString("admin_url"),
            updatedAt = obj.optString("updated_at"),
            state = pubDeploy?.optString("state").orEmpty().ifBlank { obj.optString("state", "ready") },
            deployUrl = obj.optString("deploy_url")
        )
    }

    private fun parseDeploy(obj: JSONObject): NetlifyDeploy = NetlifyDeploy(
        id = obj.optString("id"),
        siteId = obj.optString("site_id"),
        state = obj.optString("state"),
        url = obj.optString("url"),
        sslUrl = obj.optString("ssl_url").ifBlank { obj.optString("url") },
        adminUrl = obj.optString("admin_url"),
        errorMessage = obj.optString("error_message").takeIf { it != "null" }.orEmpty(),
        createdAt = obj.optString("created_at")
    )

    private fun sha1Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
