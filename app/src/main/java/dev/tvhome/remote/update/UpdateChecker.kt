package dev.tvhome.remote.update

import java.net.HttpURLConnection
import java.net.URL

data class AvailableUpdate(
    val versionName: String,
    val tagName: String,
    val apkDownloadUrl: String,
)

class UpdateChecker(
    private val currentVersion: String,
    private val latestUrl: String = LATEST_RELEASE_URL,
    private val fetch: (String) -> String? = ::fetchLatestJson,
) {
    fun check(): AvailableUpdate? {
        val body = try {
            fetch(latestUrl)
        } catch (_: Exception) {
            null
        } ?: return null
        val release = GithubReleaseParser.parse(body) ?: return null
        val apk = release.apkDownloadUrl ?: return null
        if (!AppVersion.isNewer(release.versionName, currentVersion)) return null
        return AvailableUpdate(
            versionName = release.versionName,
            tagName = release.tagName,
            apkDownloadUrl = apk,
        )
    }

    companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/elicondigital/viotv-remote/releases/latest"
        const val USER_AGENT = "VioTV-Remote"

        fun fetchLatestJson(url: String): String? {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            return try {
                val code = connection.responseCode
                if (code !in 200..299) return null
                connection.inputStream.bufferedReader().use { it.readText() }
            } catch (_: Exception) {
                null
            } finally {
                connection.disconnect()
            }
        }
    }
}
