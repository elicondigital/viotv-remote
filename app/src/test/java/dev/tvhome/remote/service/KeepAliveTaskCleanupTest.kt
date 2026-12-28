package dev.tvhome.remote.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepAliveTaskCleanupTest {
    @Test
    fun taskRemovedDisconnectsSessionCancelsSleepAndClearsNotification() {
        val state = FakeKeepAliveState(
            sessionConnected = true,
            sleepMinutes = 30,
            notificationVisible = true,
            serviceRunning = true,
            tileActive = true,
        )
        KeepAliveTaskCleanup(state).handleTaskRemoved()

        assertFalse(state.sessionConnected)
        assertEquals(null, state.sleepMinutes)
        assertFalse(state.notificationVisible)
        assertFalse(state.serviceRunning)
        assertFalse(state.tileActive)
        assertEquals(
            listOf(
                "cancelSleepTimer",
                "disconnectRemoteSession",
                "clearForegroundNotification",
                "refreshQuickSettingsTile",
                "stopKeepAliveService",
            ),
            state.calls,
        )
    }

    @Test
    fun taskRemovedIsIdempotentWhenAlreadyIdle() {
        val state = FakeKeepAliveState(
            sessionConnected = false,
            sleepMinutes = null,
            notificationVisible = false,
            serviceRunning = false,
            tileActive = false,
        )
        KeepAliveTaskCleanup(state).handleTaskRemoved()

        assertFalse(state.sessionConnected)
        assertEquals(null, state.sleepMinutes)
        assertFalse(state.notificationVisible)
        assertFalse(state.serviceRunning)
        assertTrue(state.calls.contains("clearForegroundNotification"))
        assertTrue(state.calls.contains("stopKeepAliveService"))
    }

    @Test
    fun startModeIsNotStickySoRecentsClearDoesNotRestartService() {
        assertEquals(2, KeepAliveTaskCleanup.START_MODE)
    }

    private class FakeKeepAliveState(
        var sessionConnected: Boolean,
        var sleepMinutes: Int?,
        var notificationVisible: Boolean,
        var serviceRunning: Boolean,
        var tileActive: Boolean,
    ) : KeepAliveTaskCleanup.Actions {
        val calls = mutableListOf<String>()

        override fun cancelSleepTimer() {
            calls += "cancelSleepTimer"
            sleepMinutes = null
        }

        override fun disconnectRemoteSession() {
            calls += "disconnectRemoteSession"
            sessionConnected = false
        }

        override fun clearForegroundNotification() {
            calls += "clearForegroundNotification"
            notificationVisible = false
        }

        override fun refreshQuickSettingsTile() {
            calls += "refreshQuickSettingsTile"
            tileActive = sessionConnected
        }

        override fun stopKeepAliveService() {
            calls += "stopKeepAliveService"
            serviceRunning = false
        }
    }
}
