package dev.tvhome.remote.protocol

data class AppShortcut(
    val id: String,
    val label: String,
    val appLink: String,
    val packageName: String? = null,
)

object AppLinks {
    val defaults: List<AppShortcut> = listOf(
        AppShortcut("netflix", "Netflix", "https://www.netflix.com/title", "com.netflix.ninja"),
        AppShortcut("prime", "Prime Video", "https://app.primevideo.com", "com.amazon.amazonvideo.livingroom"),
        AppShortcut("appletv", "Apple TV+", "https://tv.apple.com", "com.apple.atve.androidtv.appletv"),
        AppShortcut("plex", "Plex", "plex://", "com.plexapp.android"),
        AppShortcut("youtube", "YouTube", "https://www.youtube.com", "com.google.android.youtube.tv"),
    )

    fun custom(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Deep link cannot be empty" }
        return trimmed
    }
}
