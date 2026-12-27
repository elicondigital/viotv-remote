package dev.tvhome.remote.sleep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
    @Test
    fun countdownReportsRemainingMinutes() {
        var now = 1_000_000L
        val timer = SleepTimer { now }
        timer.start(15)
        assertTrue(timer.active)
        assertEquals(15, timer.remainingMinutes())
        now += 60_000L
        assertEquals(14, timer.remainingMinutes())
        now += 30_000L
        assertEquals(14, timer.remainingMinutes())
        assertFalse(timer.isExpired())
    }

    @Test
    fun cancelClearsTheTimer() {
        var now = 5_000L
        val timer = SleepTimer { now }
        timer.start(30)
        timer.cancel()
        assertFalse(timer.active)
        assertEquals(0, timer.remainingMinutes())
        now += 30 * 60_000L
        assertFalse(timer.isExpired())
    }

    @Test
    fun expiryFiresWhenCountdownReachesZero() {
        var now = 0L
        val timer = SleepTimer { now }
        timer.start(15)
        now = 15 * 60_000L
        assertTrue(timer.isExpired())
        assertEquals(0, timer.remainingMinutes())
        assertEquals(0L, timer.remainingMs())
    }

    @Test
    fun presetsAreFifteenThroughSixty() {
        assertEquals(listOf(15, 30, 45, 60), SleepTimer.PRESETS)
    }
}
