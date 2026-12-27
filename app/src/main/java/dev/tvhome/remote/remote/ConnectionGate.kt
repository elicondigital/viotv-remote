package dev.tvhome.remote.remote

import java.util.concurrent.atomic.AtomicLong

/**
 * Serializes connection attempts and stamps each socket with a generation.
 *
 * A stale reader from an older socket must never close a newer healthy socket
 * or schedule another reconnect. Overlapping connect calls for the same live
 * target are ignored while a connect is already in flight or the socket is up.
 */
internal class ConnectionGate {
    private val sequence = AtomicLong(0)
    private val lock = Any()

    @Volatile
    var activeGeneration: Long = 0L
        private set

    @Volatile
    var inFlight: Boolean = false
        private set

    @Volatile
    var connected: Boolean = false
        private set

    fun beginConnect(sameLiveTarget: Boolean, force: Boolean): Long? = synchronized(lock) {
        if (!force && inFlight) return null
        if (!force && connected && sameLiveTarget) return null
        inFlight = true
        connected = false
        val generation = sequence.incrementAndGet()
        activeGeneration = generation
        generation
    }

    fun markConnected(generation: Long): Boolean = synchronized(lock) {
        if (generation != activeGeneration) return false
        connected = true
        inFlight = false
        true
    }

    fun isCurrent(generation: Long): Boolean = generation == activeGeneration

    fun shouldHandleDrop(generation: Long): Boolean = synchronized(lock) {
        if (generation != activeGeneration) return false
        connected = false
        inFlight = false
        true
    }

    fun invalidate(): Long = synchronized(lock) {
        val generation = sequence.incrementAndGet()
        activeGeneration = generation
        inFlight = false
        connected = false
        generation
    }
}
