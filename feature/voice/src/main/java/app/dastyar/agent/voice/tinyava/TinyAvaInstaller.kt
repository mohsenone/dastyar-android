package app.dastyar.agent.voice.tinyava

import android.content.Context
import java.io.File
import java.io.FileOutputStream

/** Copies bundled assets into filesDir and checks size plus sha256 once. */
object TinyAvaInstaller {
    sealed class Result {
        data class Ready(val dir: File) : Result()
        data class Failed(val reason: String) : Result()
    }

    fun install(context: Context): Result {
        val names = runCatching { context.assets.list("tinyava")?.toList().orEmpty() }.getOrDefault(emptyList())
        val missing = TinyAvaModels.files.filter { it.name !in names }
        if (missing.isNotEmpty()) {
            return Result.Failed("not-bundled:${missing.joinToString(",") { it.name }}")
        }
        val dir = File(context.filesDir, "tiny-ava/${TinyAvaModels.DIR_PREFIX}")
        val marker = File(dir, "verified")
        if (marker.isFile && marker.readText() == TinyAvaModels.marker && filesPresent(dir)) {
            return Result.Ready(dir)
        }
        if (!dir.exists() && !dir.mkdirs()) return Result.Failed("mkdir")
        for (spec in TinyAvaModels.files) {
            val out = File(dir, spec.name)
            val tmp = File(dir, "${spec.name}.part")
            val copied = runCatching {
                context.assets.open("tinyava/${spec.name}").use { input ->
                    FileOutputStream(tmp).use { output ->
                        val digest = java.security.MessageDigest.getInstance("SHA-256")
                        val buf = ByteArray(1024 * 1024)
                        var total = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            if (n == 0) continue
                            output.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            total += n
                        }
                        total to TinyAvaChecksumHex.of(digest)
                    }
                }
            }
            if (copied.isFailure) {
                tmp.delete()
                return Result.Failed("copy:${spec.name}:${copied.exceptionOrNull()?.javaClass?.simpleName}")
            }
            val (size, sha) = copied.getOrThrow()
            if (!TinyAvaChecksum.matches(size, sha, spec)) {
                tmp.delete()
                out.delete()
                marker.delete()
                return Result.Failed("checksum:${spec.name}")
            }
            if (out.exists() && !out.delete()) {
                tmp.delete()
                return Result.Failed("replace:${spec.name}")
            }
            if (!tmp.renameTo(out)) {
                tmp.copyTo(out, overwrite = true)
                tmp.delete()
            }
        }
        if (!filesPresent(dir)) return Result.Failed("missing-after-copy")
        marker.writeText(TinyAvaModels.marker)
        return Result.Ready(dir)
    }

    private fun filesPresent(dir: File): Boolean =
        TinyAvaModels.files.all { spec ->
            val file = File(dir, spec.name)
            file.isFile && file.length() == spec.size
        }
}

/** Hex of a digest that was already updated. Kept next to the installer so the copy loop stays one pass. */
internal object TinyAvaChecksumHex {
    fun of(digest: java.security.MessageDigest): String {
        val raw = digest.digest()
        val alphabet = "0123456789abcdef"
        val out = CharArray(raw.size * 2)
        for (i in raw.indices) {
            val v = raw[i].toInt() and 0xff
            out[i * 2] = alphabet[v ushr 4]
            out[i * 2 + 1] = alphabet[v and 0x0f]
        }
        return String(out)
    }
}
