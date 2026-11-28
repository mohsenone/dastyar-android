package app.dastyar.agent.voice.tinyava

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

object WavPcm {
    fun floatToPcm16(samples: FloatArray): ByteArray {
        val buf = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in samples) {
            val clamped = sample.coerceIn(-1f, 1f)
            buf.putShort((clamped * 32767f).toInt().toShort())
        }
        return buf.array()
    }

    fun limitPeak(wave: FloatArray, peak: Float = TinyAvaModels.PEAK): FloatArray {
        var maxAbs = 0f
        for (x in wave) {
            val a = abs(x)
            if (a > maxAbs) maxAbs = a
        }
        if (maxAbs <= peak || maxAbs == 0f) return wave
        val scale = peak / maxAbs
        return FloatArray(wave.size) { wave[it] * scale }
    }

    fun header(pcmBytes: Int, sampleRate: Int = TinyAvaModels.SAMPLE_RATE): ByteArray {
        val channels = 1
        val bits = 16
        val byteRate = sampleRate * channels * bits / 8
        val bytes = ByteArray(44)
        bytes[0] = 'R'.code.toByte()
        bytes[1] = 'I'.code.toByte()
        bytes[2] = 'F'.code.toByte()
        bytes[3] = 'F'.code.toByte()
        writeInt(bytes, 4, 36 + pcmBytes)
        bytes[8] = 'W'.code.toByte()
        bytes[9] = 'A'.code.toByte()
        bytes[10] = 'V'.code.toByte()
        bytes[11] = 'E'.code.toByte()
        bytes[12] = 'f'.code.toByte()
        bytes[13] = 'm'.code.toByte()
        bytes[14] = 't'.code.toByte()
        bytes[15] = ' '.code.toByte()
        writeInt(bytes, 16, 16)
        bytes[20] = 1
        bytes[21] = 0
        bytes[22] = channels.toByte()
        bytes[23] = 0
        writeInt(bytes, 24, sampleRate)
        writeInt(bytes, 28, byteRate)
        bytes[32] = (channels * bits / 8).toByte()
        bytes[33] = 0
        bytes[34] = bits.toByte()
        bytes[35] = 0
        bytes[36] = 'd'.code.toByte()
        bytes[37] = 'a'.code.toByte()
        bytes[38] = 't'.code.toByte()
        bytes[39] = 'a'.code.toByte()
        writeInt(bytes, 40, pcmBytes)
        return bytes
    }

    fun wrap(pcm: ByteArray, sampleRate: Int = TinyAvaModels.SAMPLE_RATE): ByteArray {
        val head = header(pcm.size, sampleRate)
        return head + pcm
    }

    fun write(file: File, pcm: ByteArray, sampleRate: Int = TinyAvaModels.SAMPLE_RATE) {
        file.parentFile?.mkdirs()
        file.writeBytes(wrap(pcm, sampleRate))
    }

    private fun writeInt(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xff).toByte()
        target[offset + 1] = (value shr 8 and 0xff).toByte()
        target[offset + 2] = (value shr 16 and 0xff).toByte()
        target[offset + 3] = (value shr 24 and 0xff).toByte()
    }
}
