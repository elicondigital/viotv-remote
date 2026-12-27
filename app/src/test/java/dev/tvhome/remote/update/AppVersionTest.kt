package dev.tvhome.remote.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    @Test
    fun olderPatchIsLessThanMinorBump() {
        assertTrue(AppVersion.compare("1.0.2", "1.1.0") < 0)
        assertTrue(AppVersion.isNewer("1.1.0", "1.0.2"))
    }

    @Test
    fun equalVersionsCompareAsZero() {
        assertEquals(0, AppVersion.compare("1.1.0", "1.1.0"))
        assertFalse(AppVersion.isNewer("1.1.0", "1.1.0"))
    }

    @Test
    fun tenIsGreaterThanTwo() {
        assertTrue(AppVersion.compare("1.10.0", "1.2.0") > 0)
        assertTrue(AppVersion.isNewer("1.10.0", "1.2.0"))
    }

    @Test
    fun leadingVPrefixIsIgnored() {
        assertEquals(0, AppVersion.compare("v1.1.0", "1.1.0"))
        assertTrue(AppVersion.isNewer("v1.1.0", "v1.0.2"))
        assertEquals("1.1.0", AppVersion.normalize("v1.1.0"))
        assertEquals("1.1.0", AppVersion.normalize("V1.1.0"))
    }
}
