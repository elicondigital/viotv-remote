package dev.tvhome.remote.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSerializationTest {
    @Test
    fun keyInjectSerializesKeycodeAndShortDirection() {
        val payload = RemoteMessages.keyInject(RemoteKeyCode.DPAD_CENTER, RemoteDirection.SHORT)
        val fields = ProtoReader.parse(payload)
        val inject = ProtoReader.message(fields, RemoteField.KEY_INJECT)!!
        assertEquals(RemoteKeyCode.DPAD_CENTER, ProtoReader.int(inject, 1))
        assertEquals(RemoteDirection.SHORT, ProtoReader.int(inject, 2))
    }

    @Test
    fun appLinkLaunchSerializesUrl() {
        val payload = RemoteMessages.appLinkLaunch("https://www.youtube.com")
        val fields = ProtoReader.parse(payload)
        val link = ProtoReader.message(fields, RemoteField.APP_LINK_LAUNCH_REQUEST)!!
        assertEquals("https://www.youtube.com", ProtoReader.string(link, 1))
    }

    @Test
    fun imeBatchEditSerializesCountersAndReplacement() {
        val payload = RemoteMessages.imeBatchEdit(
            imeCounter = 7,
            fieldCounter = 3,
            start = 0,
            end = 4,
            text = "VioTV",
        )
        val fields = ProtoReader.parse(payload)
        val batch = ProtoReader.message(fields, RemoteField.IME_BATCH_EDIT)!!
        assertEquals(7, ProtoReader.int(batch, 1))
        assertEquals(3, ProtoReader.int(batch, 2))
        val edit = ProtoReader.message(batch, 3)!!
        assertEquals(1, ProtoReader.int(edit, 1))
        val obj = ProtoReader.message(edit, 2)!!
        assertEquals(0, ProtoReader.int(obj, 1))
        assertEquals(4, ProtoReader.int(obj, 2))
        assertEquals("VioTV", ProtoReader.string(obj, 3))
    }

    @Test
    fun imeKeyInjectSerializesAndroidKeyCode() {
        val payload = RemoteMessages.imeKeyInject(RemoteKeyCode.DEL)
        val fields = ProtoReader.parse(payload)
        val inject = ProtoReader.message(fields, RemoteField.IME_KEY_INJECT)!!
        assertEquals(RemoteKeyCode.DEL, ProtoReader.int(inject, 1))
    }

    @Test
    fun voicePacketsSerializeSessionAndPadPcm() {
        val begin = ProtoReader.message(ProtoReader.parse(RemoteMessages.voiceBegin(42)), RemoteField.VOICE_BEGIN)!!
        assertEquals(42, ProtoReader.int(begin, 1))

        val pcm = ByteArray(100) { 7 }
        val payloadMsg = ProtoReader.message(
            ProtoReader.parse(RemoteMessages.voicePayload(42, pcm)),
            RemoteField.VOICE_PAYLOAD,
        )!!
        assertEquals(42, ProtoReader.int(payloadMsg, 1))
        val samples = ProtoReader.bytes(payloadMsg, 2)
        assertEquals(RemoteMessages.VOICE_CHUNK_MIN, samples.size)
        assertArrayEquals(pcm, samples.copyOf(pcm.size))
        assertTrue(samples.drop(pcm.size).all { it == 0.toByte() })

        val end = ProtoReader.message(ProtoReader.parse(RemoteMessages.voiceEnd(42)), RemoteField.VOICE_END)!!
        assertEquals(42, ProtoReader.int(end, 1))
    }

    @Test
    fun pairingMessagesCarryProtocolVersionAndHexOptions() {
        val request = PairingMessages.parse(
            // parse expects a TV-style message; encode then decode our request fields
            PairingMessages.pairingRequest("VioTV"),
        )
        assertEquals(2, request.protocolVersion)
        assertEquals(200, request.status)
        val fields = ProtoReader.parse(PairingMessages.pairingRequest("VioTV"))
        val body = ProtoReader.message(fields, PairingField.PAIRING_REQUEST)!!
        assertEquals("androidtvremote", ProtoReader.string(body, 1))
        assertEquals("VioTV", ProtoReader.string(body, 2))

        val options = ProtoReader.message(ProtoReader.parse(PairingMessages.options()), PairingField.OPTIONS)!!
        val encoding = ProtoReader.message(options, 1)!!
        assertEquals(3, ProtoReader.int(encoding, 1))
        assertEquals(6, ProtoReader.int(encoding, 2))
        assertEquals(1, ProtoReader.int(options, 3))
    }
}
