package app.dastyar.agent.voice.tinyava

import app.dastyar.agent.data.PersianEnginePreference
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeakRoutingTest {
    @Test
    fun routesPersianEnglishMixedAndEmpty() {
        assertEquals(SpeakRouting.Route.Empty, SpeakRouting.choose("  ", "fa", "fa", PersianEnginePreference.TINY_AVA))
        assertEquals(SpeakRouting.Route.TinyAva, SpeakRouting.choose("سلام", "en", "en", PersianEnginePreference.TINY_AVA))
        assertEquals(SpeakRouting.Route.TinyAva, SpeakRouting.choose("سلام hello", "en", "en", PersianEnginePreference.TINY_AVA))
        assertEquals(SpeakRouting.Route.System, SpeakRouting.choose("Hello", "fa-IR", "fa", PersianEnginePreference.TINY_AVA))
        assertEquals(SpeakRouting.Route.TinyAva, SpeakRouting.choose("...", "fa-IR", "en", PersianEnginePreference.TINY_AVA))
        assertEquals(SpeakRouting.Route.TinyAva, SpeakRouting.choose("123", "en", "fa", PersianEnginePreference.TINY_AVA))
        assertEquals(SpeakRouting.Route.System, SpeakRouting.choose("123", "en", "en", PersianEnginePreference.TINY_AVA))
        assertEquals(SpeakRouting.Route.System, SpeakRouting.choose("سلام", "fa", "fa", PersianEnginePreference.SYSTEM))
        assertEquals(SpeakRouting.Route.System, SpeakRouting.choose("سلام", "fa", "fa", "SYSTEM"))
    }

    @Test
    fun failureOfTinyAvaFallsBackToSystem() {
        assertEquals(
            SpeakRouting.Route.System,
            SpeakRouting.afterFailure(SpeakRouting.Route.TinyAva, "ort"),
        )
        assertEquals(
            SpeakRouting.Route.TinyAva,
            SpeakRouting.afterFailure(SpeakRouting.Route.TinyAva, "  "),
        )
        assertEquals(
            SpeakRouting.Route.System,
            SpeakRouting.afterFailure(SpeakRouting.Route.System, "ort"),
        )
        assertEquals(
            SpeakRouting.Route.Empty,
            SpeakRouting.afterFailure(SpeakRouting.Route.Empty, "oom"),
        )
    }
}
