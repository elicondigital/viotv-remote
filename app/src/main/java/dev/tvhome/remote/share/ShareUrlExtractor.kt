package dev.tvhome.remote.share

object ShareUrlExtractor {
    private val urlPattern = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val trailingJunk = charArrayOf('.', ',', ';', ':', ')', ']', '>', '"', '\'', '!', '?')

    fun extract(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val match = urlPattern.find(text) ?: return null
        val cleaned = match.value.trimEnd(*trailingJunk)
        if (cleaned.length < "http://x".length) return null
        val lower = cleaned.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
        return cleaned
    }
}
