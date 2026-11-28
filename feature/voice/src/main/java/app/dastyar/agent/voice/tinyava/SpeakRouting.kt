package app.dastyar.agent.voice.tinyava

import app.dastyar.agent.data.PersianEnginePreference

/**
 * Where a spoken reply goes.
 *
 * A reply with any Arabic-script letter is Persian (including mixed Latin) and uses tiny-ava
 * when that engine is selected. A reply that is only Latin is English and stays on system TTS,
 * even when the voice language is Persian. A reply with no letters is ambiguous: tiny-ava when
 * the voice language or the app language is Persian.
 */
object SpeakRouting {
    enum class Route { TinyAva, System, Empty }

    fun choose(
        text: String,
        voiceLanguage: String,
        appLanguage: String,
        persianEngine: String,
    ): Route {
        val clean = text.trim()
        if (clean.isEmpty() || clean.none { !it.isWhitespace() }) return Route.Empty
        if (PersianEnginePreference.normalize(persianEngine) != PersianEnginePreference.TINY_AVA) {
            return Route.System
        }
        var arabic = 0
        var latin = 0
        for (ch in clean) {
            if (isArabicScript(ch)) arabic++
            else if (ch in 'A'..'Z' || ch in 'a'..'z') latin++
        }
        return when {
            arabic == 0 && latin == 0 -> if (isFa(voiceLanguage) || isFa(appLanguage)) Route.TinyAva else Route.System
            arabic == 0 -> Route.System
            else -> Route.TinyAva
        }
    }

    /** After tiny-ava was chosen, a load or synth failure speaks the same reply with system TTS. */
    fun afterFailure(route: Route, reason: String?): Route = when {
        route != Route.TinyAva -> route
        reason.isNullOrBlank() -> Route.TinyAva
        else -> Route.System
    }

    private fun isFa(tag: String): Boolean = tag.trim().lowercase().startsWith("fa")

    private fun isArabicScript(ch: Char): Boolean =
        ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\uFB50'..'\uFDFF' || ch in '\uFE70'..'\uFEFF'
}
