package dev.tvhome.remote.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareUrlExtractorTest {
    @Test
    fun extractsYoutubeShareText() {
        assertEquals(
            "https://youtu.be/xyz",
            ShareUrlExtractor.extract("Check this out https://youtu.be/xyz"),
        )
    }

    @Test
    fun extractsNetflixTitleUrl() {
        assertEquals(
            "https://www.netflix.com/title/80057281",
            ShareUrlExtractor.extract("Watch on Netflix https://www.netflix.com/title/80057281"),
        )
    }

    @Test
    fun extractsPrimeVideoUrl() {
        assertEquals(
            "https://app.primevideo.com/detail?gti=abc",
            ShareUrlExtractor.extract("Prime Video https://app.primevideo.com/detail?gti=abc"),
        )
    }

    @Test
    fun extractsPlexHttpsUrl() {
        assertEquals(
            "https://watch.plex.tv/movie/dune",
            ShareUrlExtractor.extract("Plex: https://watch.plex.tv/movie/dune"),
        )
    }

    @Test
    fun extractsPlainHttpsUrl() {
        assertEquals("https://example.com/watch", ShareUrlExtractor.extract("https://example.com/watch"))
    }

    @Test
    fun extractsPlainHttpUrl() {
        assertEquals("http://tv.local/play", ShareUrlExtractor.extract("http://tv.local/play"))
    }

    @Test
    fun stripsTrailingPunctuation() {
        assertEquals(
            "https://youtu.be/xyz",
            ShareUrlExtractor.extract("See (https://youtu.be/xyz)."),
        )
    }

    @Test
    fun returnsFirstUrlWhenSeveralArePresent() {
        assertEquals(
            "https://youtu.be/one",
            ShareUrlExtractor.extract("https://youtu.be/one and https://youtu.be/two"),
        )
    }

    @Test
    fun returnsNullWhenNoHttpUrlExists() {
        assertNull(ShareUrlExtractor.extract("no link here"))
        assertNull(ShareUrlExtractor.extract("plex://movie/1"))
        assertNull(ShareUrlExtractor.extract("   "))
        assertNull(ShareUrlExtractor.extract(null))
    }
}
