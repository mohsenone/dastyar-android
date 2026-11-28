package app.dastyar.agent.voice.tinyava

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * Persian G2P plus tiny-ava v2. English spans inside a Persian reply use [EnglishPhonemizer]
 * and voice id 3 (`en_f2`), matching the reference engine. Voice id 1 is never used.
 * Call [synthesize] off the main thread. [close] is safe to call twice.
 */
class TinyAvaEngine(
    private val modelDir: File,
    private val english: EnglishPhonemizer?,
) {
    private val lock = Any()
    private var env: OrtEnvironment? = null
    private var g2pEncoder: OrtSession? = null
    private var g2pDecoder: OrtSession? = null
    private var tts: OrtSession? = null

    val loaded: Boolean get() = tts != null

    fun load() {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            val environment = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
                setInterOpNumThreads(1)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            try {
                g2pEncoder = environment.createSession(File(modelDir, TinyAvaModels.G2P_ENCODER.name).absolutePath, opts)
                g2pDecoder = environment.createSession(File(modelDir, TinyAvaModels.G2P_DECODER.name).absolutePath, opts)
                tts = environment.createSession(File(modelDir, TinyAvaModels.ACOUSTIC.name).absolutePath, opts)
                env = environment
            } catch (error: Throwable) {
                closeSessions()
                throw error
            }
        }
    }

    fun close() {
        synchronized(lock) { closeSessions() }
    }

    /**
     * One clause or sentence at 24 kHz. Empty when cancelled or when nothing was speakable.
     * Persian voice id is 0 (Parisa) or 2 (Mana).
     */
    fun synthesize(
        text: String,
        persianVoiceId: Long,
        cancelled: () -> Boolean,
    ): FloatArray {
        load()
        if (cancelled()) return FloatArray(0)
        val voice = if (persianVoiceId == 2L) 2L else 0L
        val cleaned = LanguageSpanSplitter.stripEmojisAndNoise(text)
        if (cleaned.isBlank()) return FloatArray(0)
        val spans = LanguageSpanSplitter.split(cleaned, LanguageSpanSplitter.Lang.FA)
        if (spans.isEmpty()) return FloatArray(0)
        val parts = ArrayList<FloatArray>(spans.size * 2)
        val gap = FloatArray((TinyAvaModels.SAMPLE_RATE * 0.05f).toInt())
        for ((index, span) in spans.withIndex()) {
            if (cancelled()) return FloatArray(0)
            val part = when (span.lang) {
                LanguageSpanSplitter.Lang.FA -> synthPersian(span.text, voice, cancelled)
                LanguageSpanSplitter.Lang.EN -> synthEnglish(span.text, cancelled)
            }
            if (cancelled()) return FloatArray(0)
            if (part.isNotEmpty()) {
                parts.add(part)
                if (index < spans.lastIndex) parts.add(gap)
            }
        }
        if (parts.isEmpty()) return FloatArray(0)
        val joined = if (parts.size == 1) parts[0] else {
            val total = parts.sumOf { it.size }
            FloatArray(total).also { dst ->
                var offset = 0
                for (part in parts) {
                    part.copyInto(dst, offset)
                    offset += part.size
                }
            }
        }
        return WavPcm.limitPeak(joined)
    }

    private fun synthPersian(text: String, voiceId: Long, cancelled: () -> Boolean): FloatArray {
        val normalized = PersianTextNormalizer.normalize(
            text = text,
            convertNumbers = true,
            convertEnglishUi = false,
            customDictionary = emptyMap(),
        )
        if (normalized.isBlank() || cancelled()) return FloatArray(0)
        val chunks = PersianPhonemeMapper.splitPunctChunks(PersianTextNormalizer.ensureTerminalMark(normalized))
        val assembled = ArrayList<Pair<Boolean, Any>>(chunks.size)
        synchronized(lock) {
            for ((punct, piece) in chunks) {
                if (cancelled()) return FloatArray(0)
                if (punct) {
                    assembled.add(true to piece)
                } else {
                    val repr = runG2p(piece, cancelled)
                    if (cancelled()) return FloatArray(0)
                    assembled.add(false to PersianPhonemeMapper.repr1ToWords(repr))
                }
            }
        }
        val tokenized = PersianPhonemeMapper.buildTokenSequence(assembled) ?: return FloatArray(0)
        if (tokenized.tokenIds.size > 512 || cancelled()) return FloatArray(0)
        return synchronized(lock) {
            if (cancelled()) FloatArray(0) else runTts(tokenized.tokenIds, tokenized.stressIds, voiceId)
        }
    }

    private fun synthEnglish(text: String, cancelled: () -> Boolean): FloatArray {
        val phonemizer = english ?: return FloatArray(0)
        val tokens = phonemizer.phonemize(text) ?: return FloatArray(0)
        if (tokens.tokenIds.size > 512 || cancelled()) return FloatArray(0)
        return synchronized(lock) {
            if (cancelled()) FloatArray(0) else runTts(tokens.tokenIds, tokens.stressIds, ENGLISH_VOICE)
        }
    }

    private fun runG2p(clause: String, cancelled: () -> Boolean): String {
        val environment = env ?: return ""
        val encoder = g2pEncoder ?: return ""
        val decoder = g2pDecoder ?: return ""
        val ids = PersianPhonemeMapper.byt5Encode(clause)
        val length = ids.size.toLong()
        val attention = LongArray(ids.size) { 1L }
        val input = OnnxTensor.createTensor(environment, LongBuffer.wrap(ids), longArrayOf(1L, length))
        val mask = OnnxTensor.createTensor(environment, LongBuffer.wrap(attention), longArrayOf(1L, length))
        val encoded = try {
            encoder.run(mapOf("input_ids" to input, "attention_mask" to mask))
        } finally {
            input.close()
        }
        val hidden = encoded.get("encoder_hidden_states").get() as OnnxTensor
        val decoded = ArrayList<Int>(96)
        decoded.add(0)
        try {
            for (step in 0 until 256) {
                if (cancelled()) break
                val arr = LongArray(decoded.size) { decoded[it].toLong() }
                val decoderInput = OnnxTensor.createTensor(
                    environment,
                    LongBuffer.wrap(arr),
                    longArrayOf(1L, arr.size.toLong()),
                )
                val next = try {
                    decoder.run(
                        mapOf(
                            "decoder_input_ids" to decoderInput,
                            "encoder_hidden_states" to hidden,
                            "encoder_attention_mask" to mask,
                        ),
                    ).use { out ->
                        val logits = out.get("logits").get() as OnnxTensor
                        val vocab = logits.info.shape[2].toInt()
                        val buffer = logits.floatBuffer
                        val offset = (decoded.size - 1) * vocab
                        var best = 0
                        var bestVal = Float.NEGATIVE_INFINITY
                        for (v in 0 until vocab) {
                            val value = buffer.get(offset + v)
                            if (value > bestVal) {
                                bestVal = value
                                best = v
                            }
                        }
                        best
                    }
                } finally {
                    decoderInput.close()
                }
                if (next == 1) break
                decoded.add(next)
                if (step == 255) break
            }
        } finally {
            encoded.close()
            mask.close()
        }
        return PersianPhonemeMapper.byt5Decode(decoded.subList(1, decoded.size))
    }

    private fun runTts(tokenIds: LongArray, stressIds: LongArray, voiceId: Long): FloatArray {
        val environment = env ?: return FloatArray(0)
        val session = tts ?: return FloatArray(0)
        val n = tokenIds.size.toLong()
        val speed = TinyAvaModels.SPEED.coerceIn(TinyAvaModels.MIN_SPEED, TinyAvaModels.MAX_SPEED)
        val tokens = OnnxTensor.createTensor(environment, LongBuffer.wrap(tokenIds), longArrayOf(1L, n))
        val stress = OnnxTensor.createTensor(environment, LongBuffer.wrap(stressIds), longArrayOf(1L, n))
        val voice = OnnxTensor.createTensor(environment, LongBuffer.wrap(longArrayOf(voiceId)), longArrayOf(1L))
        val speedTensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(floatArrayOf(speed)), longArrayOf(1L))
        val pitch = OnnxTensor.createTensor(environment, FloatBuffer.wrap(floatArrayOf(TinyAvaModels.PITCH_SHIFT)), longArrayOf(1L))
        val range = OnnxTensor.createTensor(environment, FloatBuffer.wrap(floatArrayOf(TinyAvaModels.PITCH_RANGE)), longArrayOf(1L))
        return try {
            session.run(
                mapOf(
                    "tokens" to tokens,
                    "stress" to stress,
                    "voice" to voice,
                    "speed" to speedTensor,
                    "pitch_shift" to pitch,
                    "pitch_range" to range,
                ),
            ).use { out ->
                val audio = out.get("audio").get() as OnnxTensor
                val buffer = audio.floatBuffer
                val result = FloatArray(buffer.remaining())
                buffer.get(result)
                result
            }
        } finally {
            tokens.close()
            stress.close()
            voice.close()
            speedTensor.close()
            pitch.close()
            range.close()
        }
    }

    private fun closeSessions() {
        runCatching { g2pEncoder?.close() }
        runCatching { g2pDecoder?.close() }
        runCatching { tts?.close() }
        g2pEncoder = null
        g2pDecoder = null
        tts = null
        env = null
    }

    companion object {
        /** en_f2 inside tiny-ava-v2. Not a settings choice. Not voice id 1. */
        const val ENGLISH_VOICE = 3L
    }
}

/** Maps ORT and link errors to a short reason that does not include the reply. */
fun tinyAvaFailureReason(error: Throwable): String {
    val kind = when (error) {
        is UnsatisfiedLinkError, is LinkageError -> "abi"
        is OutOfMemoryError -> "oom"
        is OrtException -> "ort"
        else -> error.javaClass.simpleName ?: "error"
    }
    val detail = error.message?.lineSequence()?.firstOrNull()?.take(80)?.replace(Regex("\\s+"), " ").orEmpty()
    return if (detail.isBlank()) kind else "$kind:$detail"
}
