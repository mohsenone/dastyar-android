package app.dastyar.agent.voice.tinyava

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TinyAvaChecksumTest {
    @Test
    fun sha256AndSizeMustBothMatch() {
        val hello = "hello".toByteArray(Charsets.UTF_8)
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            TinyAvaChecksum.sha256(hello),
        )
        val spec = TinyAvaModels.ACOUSTIC
        assertTrue(TinyAvaChecksum.matches(spec.size, spec.sha256.uppercase(), spec))
        assertFalse(TinyAvaChecksum.matches(spec.size - 1, spec.sha256, spec))
        assertFalse(TinyAvaChecksum.matches(spec.size, "ab", spec))
        assertFalse(TinyAvaChecksum.matches(hello, spec))
        assertEquals(36_034_045L, TinyAvaModels.ACOUSTIC.size)
        assertEquals(3_459_754L, TinyAvaModels.G2P_ENCODER.size)
        assertEquals(5_305_604L, TinyAvaModels.G2P_DECODER.size)
        assertEquals(3_454_357L, TinyAvaModels.LEXICON.size)
        assertTrue(TinyAvaModels.ACOUSTIC.url.contains(TinyAvaModels.MODEL_COMMIT))
        assertTrue(TinyAvaModels.G2P_ENCODER.url.contains(TinyAvaModels.SPACE_COMMIT))
        assertFalse(TinyAvaModels.files.any { it.url.endsWith("/main") || it.url.contains("/resolve/main/") })
        assertEquals("ee49d4f51882", TinyAvaModels.DIR_PREFIX)
    }
}
