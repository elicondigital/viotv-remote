package dev.tvhome.remote.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionGateTest {
    @Test
    fun overlappingBeginConnectIsIgnoredWhileInFlight() {
        val gate = ConnectionGate()
        val first = gate.beginConnect(sameLiveTarget = false, force = true)
        assertNotNull(first)
        assertNull(gate.beginConnect(sameLiveTarget = true, force = false))
        assertEquals(first, gate.activeGeneration)
    }

    @Test
    fun staleDropIsIgnoredAfterNewerGeneration() {
        val gate = ConnectionGate()
        val first = gate.beginConnect(sameLiveTarget = false, force = true)!!
        val second = gate.beginConnect(sameLiveTarget = false, force = true)!!
        assertTrue(second > first)
        assertFalse(gate.shouldHandleDrop(first))
        assertTrue(gate.isCurrent(second))
        assertTrue(gate.shouldHandleDrop(second))
    }
}
