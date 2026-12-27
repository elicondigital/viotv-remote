package dev.tvhome.remote.remote

import dev.tvhome.remote.data.DeviceStore
import dev.tvhome.remote.data.SavedDevice
import dev.tvhome.remote.pairing.ClientCertificateStore
import dev.tvhome.remote.protocol.DeviceIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class RemoteSessionReconnectTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun staleReaderDropDoesNotCloseCurrentSocketOrReconnect() {
        val factory = RecordingFactory()
        val session = newSession(factory, reconnectDelayMs = 40L)
        val tv = device(" living", "192.168.1.20")
        session.connect(tv)
        assertTrue(factory.awaitOpens(1, 2_000))
        val first = factory.opened[0]
        val firstGeneration = session.currentGeneration()

        val other = device("Bedroom", "192.168.1.21")
        session.connect(other)
        assertTrue(factory.awaitOpens(2, 2_000))
        val second = factory.opened[1]
        waitUntil(2_000) { !session.currentSocketClosed() && session.currentGeneration() != firstGeneration }

        session.handleDropForTest(firstGeneration, IOException("stale reader"))
        Thread.sleep(120)

        assertFalse(second.isClosed)
        assertFalse(session.currentSocketClosed())
        assertEquals(2, factory.openCount.get())
        session.disconnect()
        assertTrue(first.isClosed)
    }

    @Test
    fun overlappingConnectAndResumeDoNotSpawnDuplicateConnections() {
        val factory = RecordingFactory(openDelayMs = 180L)
        val session = newSession(factory, reconnectDelayMs = 40L)
        val tv = device("Living Room", "192.168.1.40")
        session.connect(tv)
        session.onAppResumed()
        session.connect(tv, reconnecting = true)
        session.onAppResumed()
        session.connect(tv)
        assertTrue(factory.awaitOpens(1, 3_000))
        Thread.sleep(350)
        assertEquals(1, factory.openCount.get())
        assertEquals(1, session.connectOpenCount.get())
        session.disconnect()
    }

    private fun newSession(factory: RecordingFactory, reconnectDelayMs: Long): RemoteSession {
        val certs = ClientCertificateStore(tmp.newFolder("certs-${System.nanoTime()}"))
        val store = DeviceStore(tmp.newFile("devices-${System.nanoTime()}.db"))
        return RemoteSession(
            certificates = certs,
            store = store,
            identity = DeviceIdentity("Pixel", "Google", "14", appVersion = "1.1.0"),
            transportFactory = factory,
            reconnectBaseDelayMs = reconnectDelayMs,
        )
    }

    private fun device(name: String, host: String) = SavedDevice(
        id = host,
        name = name.trim(),
        host = host,
        paired = true,
    )

    private fun waitUntil(timeoutMs: Long, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError("condition not met in ${timeoutMs}ms")
    }

    private class RecordingFactory(
        private val openDelayMs: Long = 0L,
    ) : RemoteTransportFactory {
        val opened = CopyOnWriteArrayList<FakeTransport>()
        val openCount = AtomicInteger(0)
        private val opens = CountDownLatch(8)

        override fun open(device: SavedDevice): RemoteTransport {
            if (openDelayMs > 0) Thread.sleep(openDelayMs)
            val transport = FakeTransport()
            opened += transport
            openCount.incrementAndGet()
            opens.countDown()
            return transport
        }

        fun awaitOpens(count: Int, timeoutMs: Long): Boolean {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                if (openCount.get() >= count) return true
                Thread.sleep(15)
            }
            return openCount.get() >= count
        }
    }

    private class FakeTransport : RemoteTransport {
        private val pipeIn = PipedInputStream(8 * 1024)
        private val pipeOut = PipedOutputStream(pipeIn)
        private val closed = AtomicBoolean(false)

        override val inputStream: InputStream = pipeIn
        override val outputStream: OutputStream = object : OutputStream() {
            override fun write(b: Int) = Unit
            override fun write(b: ByteArray, off: Int, len: Int) = Unit
        }
        override val isClosed: Boolean
            get() = closed.get()

        override fun close() {
            if (closed.compareAndSet(false, true)) {
                runCatching { pipeIn.close() }
                runCatching { pipeOut.close() }
            }
        }
    }
}
