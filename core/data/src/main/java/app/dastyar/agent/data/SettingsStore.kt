package app.dastyar.agent.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class SettingsSnapshot(
    val onboardingDone: Boolean = false,
    val language: String = AppLanguage.DEFAULT,
    val toolsPaused: Boolean = false,
    val biometricGate: Boolean = false,
    val safTreeUri: String? = null,
    val webAllowlist: String = "",
    val activeConversationId: String? = null,
    val a11yDisclosed: Boolean = false,
    /** always, sensitive, or auto. Default is sensitive. */
    val confirmMode: String = "sensitive",
    val disabledCategories: String = "",
    val disabledTools: String = "",
    /** system, light, or dark. */
    val themeMode: String = Appearance.SYSTEM,
    /** brand or dynamic. */
    val colorMode: String = Appearance.BRAND,
    /** auto, fa, or en. Auto follows the app language. */
    val voiceLanguage: String = VoicePreference.AUTO,
    /** tinyava or system. Missing and unknown values are tiny-ava, including upgraded installs. */
    val persianEngine: String = PersianEnginePreference.TINY_AVA,
    /** parisa or mana. Voice id 1 is not a choice. */
    val persianVoice: String = PersianVoicePreference.PARISA,
)

@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val store = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("dastyar_settings") },
    )

    val data: Flow<SettingsSnapshot> = store.data.map { it.toSettingsSnapshot() }

    suspend fun current(): SettingsSnapshot = data.first()

    suspend fun setOnboardingDone(done: Boolean) = edit { it[ONBOARDING] = done }

    suspend fun setLanguage(language: String) = edit { it[LANGUAGE] = AppLanguage.normalize(language) }

    suspend fun setToolsPaused(paused: Boolean) = edit { it[PAUSED] = paused }

    suspend fun setBiometricGate(enabled: Boolean) = edit { it[BIOMETRIC] = enabled }

    suspend fun setSafTree(uri: String?) = edit {
        if (uri == null) it.remove(SAF) else it[SAF] = uri
    }

    suspend fun setWebAllowlist(value: String) = edit { it[ALLOWLIST] = value }

    suspend fun setActiveConversation(id: String?) = edit {
        if (id == null) it.remove(ACTIVE) else it[ACTIVE] = id
    }

    suspend fun setA11yDisclosed(done: Boolean) = edit { it[A11Y] = done }

    suspend fun setConfirmMode(mode: String) = edit { it[CONFIRM] = mode }

    suspend fun setDisabledCategories(value: String) = edit { it[CATEGORIES] = value }

    suspend fun setDisabledTools(value: String) = edit { it[TOOLS] = value }

    suspend fun setThemeMode(mode: String) = edit { it[THEME] = Appearance.theme(mode) }

    suspend fun setColorMode(mode: String) = edit { it[COLOR] = Appearance.color(mode) }

    suspend fun setVoiceLanguage(language: String) = edit { it[VOICE] = VoicePreference.normalize(language) }

    suspend fun setPersianEngine(engine: String) = edit { it[PERSIAN_ENGINE] = PersianEnginePreference.normalize(engine) }

    suspend fun setPersianVoice(voice: String) = edit { it[PERSIAN_VOICE] = PersianVoicePreference.normalize(voice) }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        store.edit(block)
    }

    private companion object {
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val LANGUAGE = stringPreferencesKey("language")
        val PAUSED = booleanPreferencesKey("tools_paused")
        val BIOMETRIC = booleanPreferencesKey("biometric_gate")
        val SAF = stringPreferencesKey("saf_tree")
        val ALLOWLIST = stringPreferencesKey("web_allowlist")
        val ACTIVE = stringPreferencesKey("active_conversation")
        val A11Y = booleanPreferencesKey("a11y_disclosed")
        val CONFIRM = stringPreferencesKey("confirm_mode")
        val CATEGORIES = stringPreferencesKey("disabled_categories")
        val TOOLS = stringPreferencesKey("disabled_tools")
        val THEME = stringPreferencesKey("theme_mode")
        val COLOR = stringPreferencesKey("color_mode")
        val VOICE = stringPreferencesKey("voice_language")
        val PERSIAN_ENGINE = stringPreferencesKey("persian_engine")
        val PERSIAN_VOICE = stringPreferencesKey("persian_voice")
    }
}

/** Offline Persian speech. A missing key stays tiny-ava on new and upgraded installs. */
object PersianEnginePreference {
    const val TINY_AVA = "tinyava"
    const val SYSTEM = "system"

    fun normalize(raw: String?): String =
        if (raw.equals(SYSTEM, ignoreCase = true)) SYSTEM else TINY_AVA
}

/** Parisa is voice id 0. Mana is voice id 2. Id 1 (voa_man) is never stored or returned. */
object PersianVoicePreference {
    const val PARISA = "parisa"
    const val MANA = "mana"
    const val ENGLISH_SPAN_ID = 3L

    fun normalize(raw: String?): String = if (raw.equals(MANA, ignoreCase = true)) MANA else PARISA

    fun onnxId(raw: String?): Long = if (normalize(raw) == MANA) 2L else 0L

    fun label(raw: String?): String = if (normalize(raw) == MANA) "Mana" else "Parisa"
}

object VoicePreference {
    const val AUTO = "auto"
    const val FA = "fa"
    const val EN = "en"

    fun normalize(raw: String?): String = when {
        raw.isNullOrBlank() || raw.equals(AUTO, ignoreCase = true) -> AUTO
        raw.startsWith(FA, ignoreCase = true) -> FA
        raw.startsWith(EN, ignoreCase = true) -> EN
        else -> AUTO
    }
}

internal fun Preferences.toSettingsSnapshot() = SettingsSnapshot(
    onboardingDone = this[booleanPreferencesKey("onboarding_done")] ?: false,
    language = AppLanguage.normalize(this[stringPreferencesKey("language")]),
    toolsPaused = this[booleanPreferencesKey("tools_paused")] ?: false,
    biometricGate = this[booleanPreferencesKey("biometric_gate")] ?: false,
    safTreeUri = this[stringPreferencesKey("saf_tree")],
    webAllowlist = this[stringPreferencesKey("web_allowlist")] ?: "",
    activeConversationId = this[stringPreferencesKey("active_conversation")],
    a11yDisclosed = this[booleanPreferencesKey("a11y_disclosed")] ?: false,
    confirmMode = this[stringPreferencesKey("confirm_mode")] ?: "sensitive",
    disabledCategories = this[stringPreferencesKey("disabled_categories")] ?: "",
    disabledTools = this[stringPreferencesKey("disabled_tools")] ?: "",
    themeMode = Appearance.theme(this[stringPreferencesKey("theme_mode")]),
    colorMode = Appearance.color(this[stringPreferencesKey("color_mode")]),
    voiceLanguage = VoicePreference.normalize(this[stringPreferencesKey("voice_language")]),
    persianEngine = PersianEnginePreference.normalize(this[stringPreferencesKey("persian_engine")]),
    persianVoice = PersianVoicePreference.normalize(this[stringPreferencesKey("persian_voice")]),
)
