package com.novabuild.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(
    val statusCode: Int,
    override val message: String,
    val isAuthError: Boolean = statusCode == 401,
    val isPermissionError: Boolean = statusCode == 403
) : IOException(message)

object HttpClientProvider {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun <T> executeWithRetry(
        retries: Int = 2,
        isIdempotent: Boolean = true,
        requestBuilder: () -> Request,
        parser: (Response, String) -> T
    ): T = withContext(Dispatchers.IO) {
        var attempt = 0
        var lastError: Exception? = null
        val maxAttempts = if (isIdempotent) retries + 1 else 1
        while (attempt < maxAttempts) {
            try {
                client.newCall(requestBuilder()).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val msg = extractErrorMessage(response.code, bodyStr)
                        throw ApiException(
                            statusCode = response.code,
                            message = msg,
                            isAuthError = response.code == 401,
                            isPermissionError = response.code == 403
                        )
                    }
                    return@withContext parser(response, bodyStr)
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                attempt++
                if (attempt < maxAttempts) {
                    delay(700L * attempt)
                }
            }
        }
        throw lastError ?: IOException("Network error")
    }

    fun extractErrorMessage(code: Int, body: String): String {
        val parsed = try {
            val obj = JSONObject(body)
            val main = obj.optString("message").ifBlank { obj.optString("error") }
            val details = mutableListOf<String>()
            val errors = obj.optJSONArray("errors")
            if (errors != null) {
                for (i in 0 until errors.length()) {
                    val item = errors.optJSONObject(i) ?: continue
                    val field = item.optString("field")
                    val msg = item.optString("message").ifBlank { item.optString("code") }
                    if (msg.isNotBlank()) {
                        details.add(if (field.isNotBlank()) "$field: $msg" else msg)
                    }
                }
            }
            if (main.isNotBlank() && details.isNotEmpty()) "$main (${details.joinToString("; ")})"
            else main.ifBlank { details.joinToString("; ") }
        } catch (_: Exception) {
            ""
        }
        return when (code) {
            401 -> parsed.ifBlank { "Invalid or expired API token (401)" }
            403 -> parsed.ifBlank { "Insufficient permissions or rate limit exceeded (403)" }
            404 -> parsed.ifBlank { "Resource not found (404)" }
            422 -> parsed.ifBlank { "Validation failed (422)" }
            else -> parsed.ifBlank { "HTTP Error $code" }
        }
    }
}
