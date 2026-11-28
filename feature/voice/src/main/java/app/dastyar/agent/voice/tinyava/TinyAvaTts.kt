package app.dastyar.agent.voice.tinyava

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import app.dastyar.agent.data.PersianVoicePreference
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class TinyAvaStatus(
    val bundled: Boolean = false,
    val verified: Boolean = false,
    val loaded: Boolean = false,
    val failure: String? = null,
    val voiceName: String = PersianVoicePreference.PARISA,
    val modelVersion: String = TinyAvaModels.MODEL_VERSION,
    val lastChars: Int = 0,
    val lastAudioMs: Long = 0,
    val lastSynthMs: Long = 0,
    val lastRtf: Double = 0.0,
    val ortVersion: String = TinyAvaModels.ORT_VERSION,
) {
    fun modelLine(): String {
        failure?.let { return it }
        fun mark(ok: Boolean) = if (ok) "✓" else "…"
        return "bundled ${mark(bundled)} / verified ${mark(verified)} / loaded ${mark(loaded)}"
    }

    fun versionLine(): String = "$modelVersion, ${PersianVoicePreference.label(voiceName)}"

    fun synthLine(): String {
        if (lastChars == 0 && lastSynthMs == 0L) return if (failure == null) "—" else failure
        val rtf = ((lastRtf * 100).roundToInt() / 100.0)
        return "chars $lastChars, audio ${lastAudioMs}ms, synth ${lastSynthMs}ms, rtf $rtf"
    }
}

sealed class TinySpeak {
    data class Spoken(val chars: Int, val samples: Int, val synthMs: Long) : TinySpeak()
    data object Stopped : TinySpeak()
    data class Failed(val reason: String) : TinySpeak()
}

/**
 * Lazy, single-flight tiny-ava speaker. Synthesis and playback stay off the main thread.
 * [stop] ends the current utterance immediately.
 */
@Singleton
class TinyAvaTts @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val gate = Any()
    private val generation = AtomicInteger(0)
    @Volatile private var engine: TinyAvaEngine? = null
    private var track: AudioTrack? = null
    private var snapshot = TinyAvaStatus()

    fun status(voiceName: String = PersianVoicePreference.PARISA): TinyAvaStatus {
        val names = runCatching { context.assets.list("tinyava")?.toSet().orEmpty() }.getOrDefault(emptySet())
        val bundled = TinyAvaModels.files.all { it.name in names }
        val marker = File(context.filesDir, "tiny-ava/${TinyAvaModels.DIR_PREFIX}/verified")
        val verified = marker.isFile && runCatching { marker.readText() == TinyAvaModels.marker }.getOrDefault(false)
        val current = synchronized(gate) { snapshot }
        return current.copy(
            bundled = bundled,
            verified = verified || current.verified,
            loaded = engine?.loaded == true || current.loaded,
            voiceName = PersianVoicePreference.normalize(voiceName),
        )
    }

    fun stop() {
        generation.incrementAndGet()
        releaseTrack()
    }

    fun speak(
        text: String,
        voiceName: String,
        preview: Boolean,
        onPhase: (String) -> Unit = {},
    ): TinySpeak {
        val gen = generation.get()
        fun cancelled() = gen != generation.get()
        val chars = text.length
        onPhase("loading")
        val prepared = synchronized(gate) {
            runCatching { prepareLocked(onPhase) }
        }
        val ready = prepared.getOrElse { error ->
            val reason = tinyAvaFailureReason(error)
            rememberFailure(reason)
            return TinySpeak.Failed(reason)
        }
        if (ready is Prepare.Failed) {
            rememberFailure(ready.reason)
            return TinySpeak.Failed(ready.reason)
        }
        val session = (ready as Prepare.Ok).engine
        if (cancelled()) return TinySpeak.Stopped
        val sentences = sentencesOf(text)
        val pcmAll = if (preview) ByteArrayOutputStream() else null
        var samples = 0
        var synthMs = 0L
        var started = false
        try {
            for (sentence in sentences) {
                if (cancelled()) return TinySpeak.Stopped
                val startedAt = SystemClock.elapsedRealtime()
                val wave = session.synthesize(
                    sentence,
                    PersianVoicePreference.onnxId(voiceName),
                    ::cancelled,
                )
                synthMs += SystemClock.elapsedRealtime() - startedAt
                if (cancelled()) return TinySpeak.Stopped
                if (wave.isEmpty()) continue
                val pcm = WavPcm.floatToPcm16(wave)
                samples += wave.size
                pcmAll?.write(pcm)
                onPhase("speaking")
                if (!started) {
                    TinyAvaLog.info("play start")
                    started = true
                }
                writePcm(pcm, ::cancelled)
                if (cancelled()) return TinySpeak.Stopped
            }
        } catch (error: Throwable) {
            val reason = tinyAvaFailureReason(error)
            rememberFailure(reason)
            releaseTrack()
            return TinySpeak.Failed(reason)
        }
        if (samples == 0) {
            rememberFailure("empty")
            return TinySpeak.Failed("empty")
        }
        if (!awaitDrained(samples, ::cancelled)) {
            releaseTrack()
            return TinySpeak.Stopped
        }
        TinyAvaLog.info("play done")
        val audioMs = samples * 1000L / TinyAvaModels.SAMPLE_RATE
        val rtf = if (audioMs <= 0L) 0.0 else synthMs.toDouble() / audioMs.toDouble()
        TinyAvaLog.info("synth chars=$chars samples=$samples audio_ms=$audioMs synth_ms=$synthMs rtf=${"%.2f".format(rtf)}")
        synchronized(gate) {
            snapshot = snapshot.copy(
                loaded = true,
                verified = true,
                failure = null,
                voiceName = PersianVoicePreference.normalize(voiceName),
                lastChars = chars,
                lastAudioMs = audioMs,
                lastSynthMs = synthMs,
                lastRtf = rtf,
            )
        }
        if (preview) {
            val pcm = pcmAll?.toByteArray() ?: ByteArray(0)
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            val file = File(dir, "tts/preview-tiny-ava.wav")
            runCatching { WavPcm.write(file, pcm) }
                .onSuccess { TinyAvaLog.info("preview wav=${file.absolutePath}") }
                .onFailure { TinyAvaLog.info("preview wav failed") }
        }
        releaseTrack()
        return TinySpeak.Spoken(chars, samples, synthMs)
    }

    private sealed class Prepare {
        data class Ok(val engine: TinyAvaEngine) : Prepare()
        data class Failed(val reason: String) : Prepare()
    }

    private fun prepareLocked(onPhase: (String) -> Unit): Prepare {
        engine?.let { if (it.loaded) return Prepare.Ok(it) }
        onPhase("loading")
        val started = SystemClock.elapsedRealtime()
        when (val installed = TinyAvaInstaller.install(context)) {
            is TinyAvaInstaller.Result.Failed -> return Prepare.Failed(installed.reason)
            is TinyAvaInstaller.Result.Ready -> {
                val symbols = runCatching {
                    File(installed.dir, TinyAvaModels.SYMBOLS.name).readText()
                }.getOrElse { return Prepare.Failed("symbols") }
                val table = runCatching { TinyAvaSymbols.parse(symbols) }.getOrElse {
                    return Prepare.Failed("symbols")
                }
                if (!TinyAvaSymbols.matchesMapper(table)) return Prepare.Failed("symbols")
                val english = runCatching {
                    EnglishPhonemizer.loadFromFile(File(installed.dir, TinyAvaModels.LEXICON.name))
                }.getOrNull()
                val created = TinyAvaEngine(installed.dir, english)
                try {
                    created.load()
                } catch (error: Throwable) {
                    created.close()
                    return Prepare.Failed(tinyAvaFailureReason(error))
                }
                engine = created
                val ms = SystemClock.elapsedRealtime() - started
                TinyAvaLog.info("load ok ms=$ms")
                snapshot = snapshot.copy(bundled = true, verified = true, loaded = true, failure = null)
                return Prepare.Ok(created)
            }
        }
    }

    private fun rememberFailure(reason: String) {
        synchronized(gate) { snapshot = snapshot.copy(failure = reason, loaded = engine?.loaded == true) }
    }

    private fun writePcm(pcm: ByteArray, cancelled: () -> Boolean) {
        val audio = ensureTrack()
        var offset = 0
        var spins = 0
        while (offset < pcm.size && !cancelled()) {
            val wrote = audio.write(pcm, offset, pcm.size - offset)
            if (wrote > 0) {
                offset += wrote
                spins = 0
                continue
            }
            if (++spins > 40) break
            Thread.sleep(10)
        }
    }

    private fun ensureTrack(): AudioTrack {
        val existing = track
        if (existing != null && existing.state == AudioTrack.STATE_INITIALIZED) {
            if (existing.playState != AudioTrack.PLAYSTATE_PLAYING) existing.play()
            return existing
        }
        val min = AudioTrack.getMinBufferSize(
            TinyAvaModels.SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(TinyAvaModels.SAMPLE_RATE)
        val created = runCatching { buildTrack(AudioAttributes.USAGE_ASSISTANT, min) }.getOrElse {
            buildTrack(AudioAttributes.USAGE_MEDIA, min)
        }
        created.play()
        track = created
        return created
    }

    private fun buildTrack(usage: Int, buffer: Int): AudioTrack {
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(TinyAvaModels.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(buffer)
            .build()
    }

    private fun awaitDrained(samples: Int, cancelled: () -> Boolean): Boolean {
        val audio = track ?: return !cancelled()
        val started = SystemClock.elapsedRealtime()
        val budget = samples * 1000L / TinyAvaModels.SAMPLE_RATE + 2_000L
        while (!cancelled()) {
            val head = runCatching { audio.playbackHeadPosition }.getOrDefault(samples)
            if (head >= samples) return true
            if (SystemClock.elapsedRealtime() - started > budget) return true
            Thread.sleep(20)
        }
        return false
    }

    private fun releaseTrack() {
        val current = track
        track = null
        if (current != null) {
            runCatching { current.pause() }
            runCatching { current.flush() }
            runCatching { current.release() }
        }
    }

    private fun sentencesOf(text: String): List<String> {
        val split = PersianTextNormalizer.splitSentences(text)
        if (split.isNotEmpty()) return split
        val trimmed = text.trim()
        return if (trimmed.isEmpty()) emptyList() else listOf(trimmed)
    }
}
