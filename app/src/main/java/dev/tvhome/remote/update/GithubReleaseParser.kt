package dev.tvhome.remote.update

data class GithubRelease(
    val tagName: String,
    val versionName: String,
    val apkDownloadUrl: String?,
)

object GithubReleaseParser {
    fun parse(json: String): GithubRelease? {
        val tag = stringField(json, "tag_name")?.trim().orEmpty()
        if (tag.isEmpty()) return null
        return GithubRelease(
            tagName = tag,
            versionName = AppVersion.normalize(tag),
            apkDownloadUrl = firstApkUrl(json),
        )
    }

    internal fun stringField(json: String, key: String): String? {
        val needle = "\"$key\""
        var from = 0
        while (true) {
            val keyAt = json.indexOf(needle, from)
            if (keyAt < 0) return null
            val colon = json.indexOf(':', keyAt + needle.length)
            if (colon < 0) return null
            var i = colon + 1
            while (i < json.length && json[i].isWhitespace()) i++
            if (i < json.length && json[i] == '"') {
                return readJsonString(json, i)
            }
            from = keyAt + needle.length
        }
    }

    private fun firstApkUrl(json: String): String? {
        val assetsAt = json.indexOf("\"assets\"")
        val region = if (assetsAt >= 0) json.substring(assetsAt) else json
        var from = 0
        while (true) {
            val keyAt = region.indexOf("\"browser_download_url\"", from)
            if (keyAt < 0) break
            val colon = region.indexOf(':', keyAt)
            if (colon < 0) break
            var i = colon + 1
            while (i < region.length && region[i].isWhitespace()) i++
            val url = if (i < region.length && region[i] == '"') readJsonString(region, i) else null
            if (!url.isNullOrBlank()) {
                val path = url.substringBefore('?')
                if (path.endsWith(".apk", ignoreCase = true)) {
                    return url
                }
            }
            from = keyAt + 1
        }
        return null
    }

    private fun readJsonString(json: String, quoteAt: Int): String? {
        if (quoteAt >= json.length || json[quoteAt] != '"') return null
        val out = StringBuilder()
        var i = quoteAt + 1
        while (i < json.length) {
            val ch = json[i]
            when (ch) {
                '"' -> return out.toString()
                '\\' -> {
                    if (i + 1 >= json.length) return null
                    val next = json[i + 1]
                    out.append(
                        when (next) {
                            '"', '\\', '/' -> next
                            'b' -> '\b'
                            'f' -> '\u000C'
                            'n' -> '\n'
                            'r' -> '\r'
                            't' -> '\t'
                            'u' -> {
                                if (i + 5 >= json.length) return null
                                val hex = json.substring(i + 2, i + 6)
                                i += 4
                                hex.toIntOrNull(16)?.toChar() ?: return null
                            }
                            else -> next
                        },
                    )
                    i += 2
                }
                else -> {
                    out.append(ch)
                    i++
                }
            }
        }
        return null
    }
}
