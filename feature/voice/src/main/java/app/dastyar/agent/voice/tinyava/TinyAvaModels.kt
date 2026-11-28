package app.dastyar.agent.voice.tinyava

/**
 * Pinned tiny-ava v2 files. The Gradle fetch task uses the same size and sha256.
 * ONNX files are not committed. A mismatch fails the build and, on device, the install.
 */
object TinyAvaModels {
    const val MODEL_VERSION = "v2"
    const val SAMPLE_RATE = 24_000
    const val ORT_VERSION = "1.20.0"
    /** First 12 hex chars of the acoustic model sha256. Install directory. */
    const val DIR_PREFIX = "ee49d4f51882"

    const val MODEL_COMMIT = "3640815e1b1b428421b48f4a4b760e678f27dd39"
    const val SPACE_COMMIT = "32c6b37876370eb3bab73c77fbfb81e54b2c4b48"

    data class Spec(
        val name: String,
        val size: Long,
        val sha256: String,
        val url: String,
    )

    val ACOUSTIC = Spec(
        name = "tiny-ava-v2.onnx",
        size = 36_034_045L,
        sha256 = "ee49d4f51882cd7acbcd28ce7ace570e47897018d03db410b6b883bcc818bed2",
        url = "https://huggingface.co/mehdi-hf/tiny-ava/resolve/$MODEL_COMMIT/onnx/tiny-ava-v2.onnx",
    )
    val SYMBOLS = Spec(
        name = "tiny-ava-v2.json",
        size = 1_146L,
        sha256 = "a7dbdd2752ca4052431d2bd4bfb710f0decc8095b435c78893f8a0f64e70ea8c",
        url = "https://huggingface.co/mehdi-hf/tiny-ava/resolve/$MODEL_COMMIT/onnx/tiny-ava-v2.json",
    )
    val G2P_ENCODER = Spec(
        name = "g2p_encoder.onnx",
        size = 3_459_754L,
        sha256 = "aa22db88525e657f1c1d44ba55ebb1e7e08d8693dcc6a5a22a5c053b518a600f",
        url = "https://huggingface.co/spaces/mehdi-hf/tiny-ava-demo/resolve/$SPACE_COMMIT/assets/g2p/g2p_encoder.onnx",
    )
    val G2P_DECODER = Spec(
        name = "g2p_decoder.onnx",
        size = 5_305_604L,
        sha256 = "8d6635098a78d9c3c6af4fb0d01f7b6a5f3d4396fc10b0e61959b384c237a4bc",
        url = "https://huggingface.co/spaces/mehdi-hf/tiny-ava-demo/resolve/$SPACE_COMMIT/assets/g2p/g2p_decoder.onnx",
    )
    val LEXICON = Spec(
        name = "lexicon_en.tsv",
        size = 3_454_357L,
        sha256 = "3fc930345c6b3cabc533981c4b212fa309eec83913fcdbd42919338270d64b06",
        url = "https://huggingface.co/spaces/mehdi-hf/tiny-ava-demo/resolve/$SPACE_COMMIT/assets/lexicon_en.tsv",
    )

    val files: List<Spec> = listOf(ACOUSTIC, SYMBOLS, G2P_ENCODER, G2P_DECODER, LEXICON)

    /** Marker contents. Changes when any pinned digest changes, so a bad copy is redone. */
    val marker: String = files.joinToString("\n") { "${it.name} ${it.size} ${it.sha256}" }

    const val SPEED = 1.0f
    const val MIN_SPEED = 0.75f
    const val MAX_SPEED = 1.30f
    const val PITCH_SHIFT = 0.0f
    const val PITCH_RANGE = 1.05f
    const val PEAK = 0.99f
}
