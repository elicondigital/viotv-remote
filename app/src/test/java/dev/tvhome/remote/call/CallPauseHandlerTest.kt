package dev.tvhome.remote.call

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallPauseHandlerTest {
    @Test
    fun ringingPausesOnce() {
        val handler = CallPauseHandler()
        assertTrue(handler.onCallState(PhoneCallState.RINGING, enabled = true, connected = true))
        assertFalse(handler.onCallState(PhoneCallState.RINGING, enabled = true, connected = true))
    }

    @Test
    fun ringingThenOffhookDoesNotDoublePause() {
        val handler = CallPauseHandler()
        assertTrue(handler.onCallState(PhoneCallState.RINGING, enabled = true, connected = true))
        assertFalse(handler.onCallState(PhoneCallState.OFFHOOK, enabled = true, connected = true))
    }

    @Test
    fun idleThenRingingPausesAgain() {
        val handler = CallPauseHandler()
        assertTrue(handler.onCallState(PhoneCallState.RINGING, enabled = true, connected = true))
        assertFalse(handler.onCallState(PhoneCallState.IDLE, enabled = true, connected = true))
        assertTrue(handler.onCallState(PhoneCallState.RINGING, enabled = true, connected = true))
    }

    @Test
    fun toggleOffDoesNothing() {
        val handler = CallPauseHandler()
        assertFalse(handler.onCallState(PhoneCallState.RINGING, enabled = false, connected = true))
        assertFalse(handler.onCallState(PhoneCallState.OFFHOOK, enabled = false, connected = true))
    }

    @Test
    fun disconnectedDoesNothing() {
        val handler = CallPauseHandler()
        assertFalse(handler.onCallState(PhoneCallState.RINGING, enabled = true, connected = false))
    }
}
