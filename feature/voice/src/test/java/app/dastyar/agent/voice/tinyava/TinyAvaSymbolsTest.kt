package app.dastyar.agent.voice.tinyava

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TinyAvaSymbolsTest {
    @Test
    fun bundledSymbolTableMatchesTheMapper() {
        val json = javaClass.classLoader.getResourceAsStream("tiny-ava-v2.json")!!.bufferedReader().readText()
        val table = TinyAvaSymbols.parse(json)
        assertEquals(84, table.symbols.size)
        assertEquals(listOf("parisa", "voa_man", "mana", "en_f2"), table.voices)
        assertEquals(24_000, table.sampleRate)
        assertTrue(TinyAvaSymbols.matchesMapper(table))
        assertEquals(1_146, json.toByteArray(Charsets.UTF_8).size)
        assertEquals(TinyAvaModels.SYMBOLS.sha256, TinyAvaChecksum.sha256(json.toByteArray(Charsets.UTF_8)))
    }
}
