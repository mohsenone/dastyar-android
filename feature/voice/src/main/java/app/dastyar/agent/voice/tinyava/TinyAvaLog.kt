package app.dastyar.agent.voice.tinyava

import android.util.Log

/**
 * Release builds drop [Log.i] via assumenosideeffects. [Log.println] stays, so QA can read these lines.
 * Never pass the reply text. Lengths only.
 */
object TinyAvaLog {
    const val TAG = "DastyarTinyAva"

    fun info(message: String) {
        Log.println(Log.INFO, TAG, message)
    }
}
