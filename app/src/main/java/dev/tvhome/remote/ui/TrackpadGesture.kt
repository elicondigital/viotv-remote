package dev.tvhome.remote.ui

import kotlin.math.abs
import kotlin.math.hypot

enum class TrackpadAction {
    TAP_OK,
    SWIPE_LEFT,
    SWIPE_RIGHT,
    SWIPE_UP,
    SWIPE_DOWN,
}

/**
 * Classifies a completed trackpad gesture.
 *
 * A tap is any release whose travel stays under [tapSlopPx] (touch slop).
 * A swipe is any release whose travel reaches [swipeThresholdPx].
 * Travel between those two values is treated as a tap so a slightly jittery
 * one-thumb press still sends OK instead of being dropped.
 */
object TrackpadGesture {
    const val DEFAULT_SWIPE_THRESHOLD_DP = 48f

    fun resolve(
        dx: Float,
        dy: Float,
        tapSlopPx: Float,
        swipeThresholdPx: Float,
    ): TrackpadAction {
        val distance = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        val swipeAt = maxOf(swipeThresholdPx, tapSlopPx)
        if (distance < swipeAt) {
            return TrackpadAction.TAP_OK
        }
        return if (abs(dx) >= abs(dy)) {
            if (dx >= 0f) TrackpadAction.SWIPE_RIGHT else TrackpadAction.SWIPE_LEFT
        } else {
            if (dy >= 0f) TrackpadAction.SWIPE_DOWN else TrackpadAction.SWIPE_UP
        }
    }
}
