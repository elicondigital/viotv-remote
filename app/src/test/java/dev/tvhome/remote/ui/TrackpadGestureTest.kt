package dev.tvhome.remote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackpadGestureTest {
    private val slop = 18f
    private val swipe = 48f

    @Test
    fun stationaryTapSendsOk() {
        assertEquals(TrackpadAction.TAP_OK, TrackpadGesture.resolve(0f, 0f, slop, swipe))
    }

    @Test
    fun movementUnderTouchSlopSendsOk() {
        assertEquals(TrackpadAction.TAP_OK, TrackpadGesture.resolve(10f, -8f, slop, swipe))
    }

    @Test
    fun jitterBetweenSlopAndSwipeStillSendsOk() {
        assertEquals(TrackpadAction.TAP_OK, TrackpadGesture.resolve(30f, 12f, slop, swipe))
    }

    @Test
    fun swipePastThresholdSendsDirection() {
        assertEquals(TrackpadAction.SWIPE_RIGHT, TrackpadGesture.resolve(80f, 10f, slop, swipe))
        assertEquals(TrackpadAction.SWIPE_LEFT, TrackpadGesture.resolve(-72f, 6f, slop, swipe))
        assertEquals(TrackpadAction.SWIPE_DOWN, TrackpadGesture.resolve(8f, 90f, slop, swipe))
        assertEquals(TrackpadAction.SWIPE_UP, TrackpadGesture.resolve(-4f, -64f, slop, swipe))
    }

    @Test
    fun diagonalSwipePrefersDominantAxis() {
        assertEquals(TrackpadAction.SWIPE_RIGHT, TrackpadGesture.resolve(60f, 50f, slop, swipe))
        assertEquals(TrackpadAction.SWIPE_UP, TrackpadGesture.resolve(40f, -70f, slop, swipe))
    }
}
