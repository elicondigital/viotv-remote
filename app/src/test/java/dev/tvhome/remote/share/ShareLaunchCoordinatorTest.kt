package dev.tvhome.remote.share

import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.data.SavedDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareLaunchCoordinatorTest {
    private val tv = SavedDevice(id = "1", name = "Living Room", host = "192.168.1.20", paired = true)

    @Test
    fun launchesImmediatelyWhenConnected() {
        val plan = ShareLaunchCoordinator.plan(
            "Check this out https://youtu.be/xyz",
            ConnectionStatus.CONNECTED,
            tv,
        )!!
        assertTrue(plan.launchNow)
        assertEquals("https://youtu.be/xyz", plan.url)
        assertNull(plan.autoConnect)
    }

    @Test
    fun autoConnectsLastPairedTvWhenDisconnected() {
        val plan = ShareLaunchCoordinator.plan(
            "https://www.netflix.com/title/1",
            ConnectionStatus.DISCONNECTED,
            tv,
        )!!
        assertFalse(plan.launchNow)
        assertEquals(tv, plan.autoConnect)
    }

    @Test
    fun returnsNullWithoutAUrl() {
        assertNull(ShareLaunchCoordinator.plan("hello", ConnectionStatus.CONNECTED, tv))
    }
}
