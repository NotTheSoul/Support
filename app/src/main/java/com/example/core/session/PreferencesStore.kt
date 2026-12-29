package com.example.core.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.network.BackendEnvironment
import com.example.ui.theme.AppearanceMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.supportPrefsDataStore by preferencesDataStore(name = "polyfrost_support_prefs")

/**
 * Stores strictly non-sensitive UI preferences (theme appearance & selected environment).
 * Never stores bearer tokens, PKCE verifiers, drafts, or staff/player data.
 */
class PreferencesStore(private val context: Context) {
    private val keyAppearance = stringPreferencesKey("appearance_mode")
    private val keyEnvironment = stringPreferencesKey("environment_id")
    private val keyLastQueueView = stringPreferencesKey("last_queue_view")

    val appearanceMode: Flow<AppearanceMode> = context.supportPrefsDataStore.data.map { prefs ->
        val raw = prefs[keyAppearance]
        AppearanceMode.entries.firstOrNull { it.name == raw } ?: AppearanceMode.SYSTEM
    }

    val environment: Flow<BackendEnvironment> = context.supportPrefsDataStore.data.map { prefs ->
        BackendEnvironment.fromId(prefs[keyEnvironment])
    }

    val lastQueueView: Flow<com.example.core.model.QueueView?> = context.supportPrefsDataStore.data.map { prefs ->
        val raw = prefs[keyLastQueueView]
        com.example.core.model.QueueView.entries.firstOrNull { it.name == raw }
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        context.supportPrefsDataStore.edit { it[keyAppearance] = mode.name }
    }

    suspend fun setEnvironment(env: BackendEnvironment) {
        context.supportPrefsDataStore.edit { it[keyEnvironment] = env.id }
    }

    suspend fun setLastQueueView(view: com.example.core.model.QueueView) {
        context.supportPrefsDataStore.edit { it[keyLastQueueView] = view.name }
    }
}
