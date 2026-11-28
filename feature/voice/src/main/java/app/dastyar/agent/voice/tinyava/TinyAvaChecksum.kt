package app.dastyar.agent.voice.tinyava

import java.io.InputStream
import java.security.MessageDigest

object TinyAvaChecksum {
    fun sha256(bytes: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun sha256(input: InputStream): Pair<Long, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(1024 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (n == 0) continue
            digest.update(buf, 0, n)
            total += n
        }
        return total to hex(digest.digest())
    }

    fun matches(size: Long, sha256: String, spec: TinyAvaModels.Spec): Boolean =
        size == spec.size && sha256.equals(spec.sha256, ignoreCase = true)

    fun matches(bytes: ByteArray, spec: TinyAvaModels.Spec): Boolean =
        matches(bytes.size.toLong(), sha256(bytes), spec)

    private fun hex(raw: ByteArray): String {
        val out = CharArray(raw.size * 2)
        val alphabet = "0123456789abcdef"
        for (i in raw.indices) {
            val v = raw[i].toInt() and 0xff
            out[i * 2] = alphabet[v ushr 4]
            out[i * 2 + 1] = alphabet[v and 0x0f]
        }
        return String(out)
    }
}
