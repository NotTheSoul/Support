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
import org.json.JSONObject

private val Context.supportPrefsDataStore by preferencesDataStore(name = "polyfrost_support_prefs")

/**
 * Stores strictly non-sensitive UI preferences (theme config, appearance, selected environment,
 * and local ticket read timestamps keyed by "envId|ticketId").
 * Never stores bearer tokens, PKCE verifiers, drafts, or staff/player data.
 */
class PreferencesStore(private val context: Context) {
    private val keyAppearance = stringPreferencesKey("appearance_mode")
    private val keyCustomTheme = stringPreferencesKey("custom_theme_config")
    private val keyEnvironment = stringPreferencesKey("environment_id")
    private val keyLastQueueView = stringPreferencesKey("last_queue_view")
    private val keyLogWordWrap = booleanPreferencesKey("log_word_wrap")
    private val keyLocalReadTimestamps = stringPreferencesKey("local_read_timestamps")
    private val keyDebugModeEnabled = booleanPreferencesKey("debug_mode_enabled")
    private val keyDebugOverlayEnabled = booleanPreferencesKey("debug_overlay_enabled")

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

    val debugModeEnabled: Flow<Boolean> = context.supportPrefsDataStore.data.map { prefs ->
        prefs[keyDebugModeEnabled] ?: false
    }

    val debugOverlayEnabled: Flow<Boolean> = context.supportPrefsDataStore.data.map { prefs ->
        prefs[keyDebugOverlayEnabled] ?: false
    }

    val localReadTimestamps: Flow<Map<String, Long>> = context.supportPrefsDataStore.data.map { prefs ->
        decodeReadMap(prefs[keyLocalReadTimestamps])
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

    suspend fun setDebugModeEnabled(enabled: Boolean) {
        context.supportPrefsDataStore.edit {
            it[keyDebugModeEnabled] = enabled
            if (!enabled) it[keyDebugOverlayEnabled] = false
        }
    }

    suspend fun setDebugOverlayEnabled(enabled: Boolean) {
        context.supportPrefsDataStore.edit {
            it[keyDebugOverlayEnabled] = enabled
            if (enabled) it[keyDebugModeEnabled] = true
        }
    }

    suspend fun markTicketRead(scopeKey: String, readThroughMs: Long) {
        if (scopeKey.isBlank() || readThroughMs <= 0L) return
        context.supportPrefsDataStore.edit { prefs ->
            val current = decodeReadMap(prefs[keyLocalReadTimestamps])
            val merged = mergeReadTimestamp(current, scopeKey, readThroughMs)
            if (merged !== current) {
                prefs[keyLocalReadTimestamps] = encodeReadMap(merged)
            }
        }
    }

    companion object {
        const val MAX_LOCAL_READ_ENTRIES = 500

        fun decodeReadMap(raw: String?): Map<String, Long> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val obj = JSONObject(raw)
                val out = HashMap<String, Long>(obj.length())
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optLong(k, -1L)
                    if (k.isNotBlank() && v >= 0L) {
                        out[k] = v
                    }
                }
                out
            }.getOrDefault(emptyMap())
        }

        fun mergeReadTimestamp(
            current: Map<String, Long>,
            scopeKey: String,
            readThroughMs: Long,
            maxEntries: Int = MAX_LOCAL_READ_ENTRIES,
        ): Map<String, Long> {
            val prev = current[scopeKey]
            if (prev != null && prev >= readThroughMs) return current
            val next = HashMap<String, Long>(current.size + 1)
            next.putAll(current)
            next[scopeKey] = readThroughMs
            return if (next.size <= maxEntries) {
                next
            } else {
                next.entries
                    .sortedByDescending { it.value }
                    .take(maxEntries)
                    .associateTo(HashMap(maxEntries)) { it.key to it.value }
            }
        }

        fun encodeReadMap(map: Map<String, Long>, maxEntries: Int = MAX_LOCAL_READ_ENTRIES): String {
            val trimmed = if (map.size <= maxEntries) {
                map.entries
            } else {
                map.entries.sortedByDescending { it.value }.take(maxEntries)
            }
            val obj = JSONObject()
            for ((k, v) in trimmed) {
                obj.put(k, v)
            }
            return obj.toString()
        }
    }
}
