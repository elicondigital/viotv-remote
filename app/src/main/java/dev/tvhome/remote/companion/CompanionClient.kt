package dev.tvhome.remote.companion

/**
 * Future hook for local HTTP communication with viotv-launcher.
 * VioTV works fully standalone; these calls are no-ops until a launcher
 * endpoint is configured.
 */
interface CompanionClient {
    val launcherPackage: String get() = "dev.tvhome.launcher"

    suspend fun ping(): CompanionResult
    suspend fun triggerUniversalSearch(query: String): CompanionResult
    suspend fun syncBackup(jsonPayload: String): CompanionResult
}

data class CompanionResult(
    val ok: Boolean,
    val message: String,
    val body: String? = null,
)

class UnavailableCompanionClient : CompanionClient {
    override suspend fun ping(): CompanionResult =
        CompanionResult(false, "viotv-launcher companion is not connected")

    override suspend fun triggerUniversalSearch(query: String): CompanionResult =
        CompanionResult(false, "Universal Search requires viotv-launcher")

    override suspend fun syncBackup(jsonPayload: String): CompanionResult =
        CompanionResult(false, "Backup sync requires viotv-launcher")
}

class HttpCompanionClient(
    private val baseUrl: String,
) : CompanionClient {
    override suspend fun ping(): CompanionResult = request("GET", "/v1/ping")

    override suspend fun triggerUniversalSearch(query: String): CompanionResult =
        request("POST", "/v1/search", """{"query":${jsonString(query)}}""")

    override suspend fun syncBackup(jsonPayload: String): CompanionResult =
        request("POST", "/v1/backup", jsonPayload)

    private fun request(method: String, path: String, body: String? = null): CompanionResult {
        return try {
            val url = java.net.URL(baseUrl.trimEnd('/') + path)
            val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 1500
                readTimeout = 2500
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    outputStream.use { it.write(body.toByteArray()) }
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.readText()
            CompanionResult(code in 200..299, "HTTP $code", text)
        } catch (error: Exception) {
            CompanionResult(false, error.message ?: "Companion request failed")
        }
    }

    private fun jsonString(value: String): String =
        buildString {
            append('"')
            value.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    else -> append(ch)
                }
            }
            append('"')
        }
}
