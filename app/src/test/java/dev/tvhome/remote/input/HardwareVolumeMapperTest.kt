package dev.tvhome.remote.input

import dev.tvhome.remote.protocol.RemoteKeyCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareVolumeMapperTest {
    @Test
    fun mapsPhoneVolumeKeysToTvVolume() {
        assertEquals(RemoteKeyCode.VOLUME_UP, HardwareVolumeMapper.tvKeyForPhoneKey(24))
        assertEquals(RemoteKeyCode.VOLUME_DOWN, HardwareVolumeMapper.tvKeyForPhoneKey(25))
        assertNull(HardwareVolumeMapper.tvKeyForPhoneKey(26))
    }

    @Test
    fun interceptsOnlyWhenEnabledConnectedAndForeground() {
        assertTrue(HardwareVolumeMapper.shouldIntercept(24, true, true, true))
        assertFalse(HardwareVolumeMapper.shouldIntercept(24, false, true, true))
        assertFalse(HardwareVolumeMapper.shouldIntercept(24, true, false, true))
        assertFalse(HardwareVolumeMapper.shouldIntercept(24, true, true, false))
    }
}
