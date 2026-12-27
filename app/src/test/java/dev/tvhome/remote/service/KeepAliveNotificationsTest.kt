package dev.tvhome.remote.service

import org.junit.Assert.assertEquals
import org.junit.Test

class KeepAliveNotificationsTest {
    @Test
    fun titleUsesTvName() {
        assertEquals("VioTV · Living Room", KeepAliveNotifications.title("Living Room", null))
    }

    @Test
    fun titleShowsSleepCountdown() {
        assertEquals("Living Room · Sleep in 24m", KeepAliveNotifications.title("Living Room", 24))
    }
}
