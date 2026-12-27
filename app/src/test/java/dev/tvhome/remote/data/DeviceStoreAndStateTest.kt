package dev.tvhome.remote.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DeviceStoreAndStateTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun persistsAndReloadsPairedDevices() {
        val store = DeviceStore(tmp.newFile("devices.db"))
        val tv = SavedDevice(
            id = "tv-1",
            name = "Living Room TCL",
            host = "192.168.1.40",
            paired = true,
            serverCertSha256 = "abc123",
            lastConnectedAt = 42L,
            manufacturer = "TCL",
            model = "Google TV",
        )
        store.upsert(tv)
        val loaded = DeviceStore(storeFile()).load()
        assertEquals(1, loaded.size)
        assertEquals(tv, loaded[0])
        store.markPaired("tv-1", "ffff")
        assertEquals("ffff", store.load().single().serverCertSha256)
        store.remove("tv-1")
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun upsertReplacesSameHost() {
        val store = DeviceStore(tmp.newFile("devices2.db"))
        store.upsert(SavedDevice("a", "Old", "10.0.0.8"))
        store.upsert(SavedDevice("b", "New", "10.0.0.8", paired = true))
        val loaded = store.load()
        assertEquals(1, loaded.size)
        assertEquals("a", loaded[0].id)
        assertEquals("New", loaded[0].name)
        assertTrue(loaded[0].paired)
    }

    @Test
    fun connectionStateMachineFollowsRemoteLifecycle() {
        val machine = ConnectionStateMachine()
        assertEquals(ConnectionStatus.DISCONNECTED, machine.status)
        assertEquals(ConnectionStatus.DISCOVERING, machine.on(ConnectionEvent.START_DISCOVERY))
        assertEquals(ConnectionStatus.PAIRING, machine.on(ConnectionEvent.START_PAIRING))
        assertEquals(ConnectionStatus.CONNECTING, machine.on(ConnectionEvent.START_CONNECT))
        assertEquals(ConnectionStatus.CONNECTED, machine.on(ConnectionEvent.CONNECTED))
        assertEquals(ConnectionStatus.RECONNECTING, machine.on(ConnectionEvent.CONNECTION_LOST))
        assertEquals(ConnectionStatus.CONNECTED, machine.on(ConnectionEvent.CONNECTED))
        assertEquals(ConnectionStatus.DISCONNECTED, machine.on(ConnectionEvent.DISCONNECT))
        assertEquals("Reconnecting", ConnectionStateMachine.label(ConnectionStatus.RECONNECTING))
        assertEquals("Connected", ConnectionStateMachine.label(ConnectionStatus.CONNECTED))
        assertEquals("Disconnected", ConnectionStateMachine.label(ConnectionStatus.DISCONNECTED))
    }

    @Test
    fun pairingFailureReturnsToDisconnected() {
        val machine = ConnectionStateMachine(ConnectionStatus.PAIRING)
        assertEquals(ConnectionStatus.DISCONNECTED, machine.on(ConnectionEvent.PAIRING_FAILED))
        assertFalse(machine.status == ConnectionStatus.CONNECTED)
    }

    private fun storeFile() = tmp.root.listFiles()!!.first { it.name == "devices.db" }
}
