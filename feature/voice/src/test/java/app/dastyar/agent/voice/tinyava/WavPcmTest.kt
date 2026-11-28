package app.dastyar.agent.voice.tinyava

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class WavPcmTest {
    @Test
    fun headerIsPcm16MonoAt24kHz() {
        val pcm = byteArrayOf(0, 1, 2, 3)
        val wav = WavPcm.wrap(pcm)
        assertEquals(48, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        assertEquals(40, leInt(wav, 4))
        assertEquals(16, leInt(wav, 16))
        assertEquals(1, wav[20].toInt() and 0xff)
        assertEquals(1, wav[22].toInt() and 0xff)
        assertEquals(24_000, leInt(wav, 24))
        assertEquals(48_000, leInt(wav, 28))
        assertEquals(2, wav[32].toInt() and 0xff)
        assertEquals(16, wav[34].toInt() and 0xff)
        assertEquals(4, leInt(wav, 40))
        assertEquals(0, wav[44].toInt())
        assertEquals(3, wav[47].toInt())
    }

    @Test
    fun peakLimitScalesOnlyWhenNeeded() {
        val quiet = floatArrayOf(0.2f, -0.4f)
        assertEquals(quiet[1], WavPcm.limitPeak(quiet)[1], 0.0001f)
        val hot = floatArrayOf(2f, -2f)
        val limited = WavPcm.limitPeak(hot, 0.99f)
        assertEquals(0.99f, limited[0], 0.0001f)
        assertEquals(-0.99f, limited[1], 0.0001f)
        val pcm = WavPcm.floatToPcm16(floatArrayOf(1f, -1f))
        assertEquals(4, pcm.size)
    }

    private fun leInt(bytes: ByteArray, offset: Int): Int =
        ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int
}
