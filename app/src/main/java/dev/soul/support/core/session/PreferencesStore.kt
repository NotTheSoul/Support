package dev.soul.support.core.session

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.soul.support.core.network.BackendEnvironment
import dev.soul.support.ui.theme.AppearanceMode
import dev.soul.support.ui.theme.CustomThemeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.supportPrefsDataStore by preferencesDataStore(name = "polyfrost_support_prefs")

/**
 * Stores strictly non-sensitive UI preferences (theme config, appearance & selected environment).
 * Never stores bearer tokens, PKCE verifiers, drafts, or staff/player data.
 */
class PreferencesStore(private val context: Context) {
    private val keyAppearance = stringPreferencesKey("appearance_mode")
    private val keyCustomTheme = stringPreferencesKey("custom_theme_config")
    private val keyEnvironment = stringPreferencesKey("environment_id")
    private val keyLastQueueView = stringPreferencesKey("last_queue_view")
    private val keyLogWordWrap = booleanPreferencesKey("log_word_wrap")

    val appearanceMode: Flow<AppearanceMode> = context.supportPrefsDataStore.data.map { prefs ->
        val raw = prefs[keyAppearance]
        AppearanceMode.entries.firstOrNull { it.name == raw } ?: AppearanceMode.SYSTEM
    }

    val themeConfig: Flow<CustomThemeConfig> = context.supportPrefsDataStore.data.map { prefs ->
        val rawJson = prefs[keyCustomTheme]
        if (!rawJson.isNullOrBlank()) {
            CustomThemeConfig.fromJson(rawJson)
        } else {
            val mode = AppearanceMode.entries.firstOrNull { it.name == prefs[keyAppearance] } ?: AppearanceMode.SYSTEM
            CustomThemeConfig(appearanceMode = mode)
        }
    }

    val environment: Flow<BackendEnvironment> = context.supportPrefsDataStore.data.map { prefs ->
        BackendEnvironment.fromId(prefs[keyEnvironment])
    }

    val lastQueueView: Flow<dev.soul.support.core.model.QueueView?> = context.supportPrefsDataStore.data.map { prefs ->
        val raw = prefs[keyLastQueueView]
        dev.soul.support.core.model.QueueView.entries.firstOrNull { it.name == raw }
    }

    val logWordWrap: Flow<Boolean> = context.supportPrefsDataStore.data.map { prefs ->
        prefs[keyLogWordWrap] ?: false
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        context.supportPrefsDataStore.edit { prefs ->
            prefs[keyAppearance] = mode.name
            val current = CustomThemeConfig.fromJson(prefs[keyCustomTheme])
            prefs[keyCustomTheme] = current.copy(appearanceMode = mode).toJson()
        }
    }

    suspend fun setThemeConfig(config: CustomThemeConfig) {
        context.supportPrefsDataStore.edit { prefs ->
            prefs[keyCustomTheme] = config.toJson()
            prefs[keyAppearance] = config.appearanceMode.name
        }
    }

    suspend fun setEnvironment(env: BackendEnvironment) {
        context.supportPrefsDataStore.edit { it[keyEnvironment] = env.id }
    }

    suspend fun setLastQueueView(view: dev.soul.support.core.model.QueueView) {
        context.supportPrefsDataStore.edit { it[keyLastQueueView] = view.name }
    }

    suspend fun setLogWordWrap(enabled: Boolean) {
        context.supportPrefsDataStore.edit { it[keyLogWordWrap] = enabled }
    }
}
