package dev.tvhome.remote.update

/**
 * Semantic version comparison for GitHub release tags and [versionName] values.
 * A leading `v` or `V` is ignored. Missing numeric parts are treated as zero,
 * so `1.1` equals `1.1.0`.
 */
object AppVersion {
    fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V").trim()

    fun compare(left: String, right: String): Int {
        val a = parts(left)
        val b = parts(right)
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val delta = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
            if (delta != 0) return delta
        }
        return 0
    }

    fun isNewer(candidate: String, current: String): Boolean = compare(candidate, current) > 0

    private fun parts(raw: String): List<Int> {
        val core = normalize(raw).substringBefore('-').substringBefore('+')
        if (core.isBlank()) return listOf(0)
        return core.split('.').map { token ->
            token.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}
