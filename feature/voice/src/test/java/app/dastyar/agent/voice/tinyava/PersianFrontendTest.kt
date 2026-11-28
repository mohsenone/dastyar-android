package app.dastyar.agent.voice.tinyava

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianFrontendTest {
    @Test
    fun foldsArabicLettersAndKeepsPersian() {
        assertEquals("", PersianTextNormalizer.normalize("  "))
        assertEquals("کتاب", PersianTextNormalizer.normalize("\u0643\u062a\u0627\u0628"))
        assertEquals("علی", PersianTextNormalizer.normalize("\u0639\u0644\u064a"))
        assertEquals("وای‌فای", PersianTextNormalizer.normalize("wifi"))
        assertEquals("دو", PersianTextNormalizer.normalize("2"))
        assertEquals("سلام.", PersianTextNormalizer.ensureTerminalMark("سلام"))
    }

    @Test
    fun splitsSentencesAndKeepsShortClauses() {
        val parts = PersianTextNormalizer.splitSentences("سلام. خوبی؟")
        assertEquals(listOf("سلام.", "خوبی؟"), parts)
        assertTrue(PersianTextNormalizer.splitSentences("   ").isEmpty())
    }

    @Test
    fun byt5RoundTripAndEzafeStress() {
        val ids = PersianPhonemeMapper.byt5Encode("سلام")
        assertEquals(1L, ids.last())
        val decoded = PersianPhonemeMapper.byt5Decode(ids.map { it.toInt() })
        assertEquals("سلام", decoded)
        val words = PersianPhonemeMapper.repr1ToWords("ketAb-e")
        assertEquals(1, words.size)
        assertTrue(words[0].any { it.first == "ɑ" && it.second == 1 })
        assertEquals("e" to 2, words[0].last())
        val tokens = PersianPhonemeMapper.buildTokenSequence(listOf(false to words))
        assertEquals(PersianPhonemeMapper.BOS, tokens!!.symbols.first())
        assertEquals(PersianPhonemeMapper.EOS, tokens.symbols.last())
        assertTrue(tokens.stressIds.any { it == 2L })
    }

    @Test
    fun symbolTableHasEightyFourPhones() {
        assertEquals(84, PersianPhonemeMapper.SYMBOLS.size)
        assertEquals(84, PersianPhonemeMapper.SYMBOL_TO_ID.size)
        assertTrue(PersianPhonemeMapper.SYMBOLS.contains("ʒ"))
        assertTrue(PersianPhonemeMapper.SYMBOLS.contains("ɑ"))
        assertEquals(",", PersianPhonemeMapper.foldSharedPunctuation("،"))
    }

    @Test
    fun splitterKeepsPersianAndEnglishSpans() {
        val mixed = LanguageSpanSplitter.split("سلام hello")
        assertEquals(2, mixed.size)
        assertEquals(LanguageSpanSplitter.Lang.FA, mixed[0].lang)
        assertEquals(LanguageSpanSplitter.Lang.EN, mixed[1].lang)
        assertEquals("سلام", LanguageSpanSplitter.stripEmojisAndNoise("سلام 😀"))
        assertTrue(LanguageSpanSplitter.split("   ").isEmpty())
    }
}
