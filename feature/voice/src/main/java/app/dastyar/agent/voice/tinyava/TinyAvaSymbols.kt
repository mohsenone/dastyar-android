package app.dastyar.agent.voice.tinyava

import org.json.JSONObject

/** Symbol table and speaker list from `onnx/tiny-ava-v2.json`. */
object TinyAvaSymbols {
    data class Table(
        val symbols: List<String>,
        val voices: List<String>,
        val sampleRate: Int,
    )

    fun parse(json: String): Table {
        val obj = JSONObject(json)
        val symbols = obj.getJSONArray("symbols")
        val voices = obj.getJSONArray("voices")
        return Table(
            symbols = List(symbols.length()) { symbols.getString(it) },
            voices = List(voices.length()) { voices.getString(it) },
            sampleRate = obj.optInt("sample_rate", TinyAvaModels.SAMPLE_RATE),
        )
    }

    /**
     * The ported mapper's table must be the v2 table. Voice index 1 is voa_man and is not offered.
     * English spans use index 3 (`en_f2`), which is what the reference engine passes.
     */
    fun matchesMapper(table: Table): Boolean {
        if (table.symbols != PersianPhonemeMapper.SYMBOLS) return false
        if (table.symbols.size != 84) return false
        if (table.voices.size < 4) return false
        if (table.voices[0] != "parisa" || table.voices[2] != "mana") return false
        if (table.voices[1] != "voa_man" || table.voices[3] != "en_f2") return false
        if (table.sampleRate != TinyAvaModels.SAMPLE_RATE) return false
        return true
    }
}
