package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.model.DiscordText
import com.example.core.model.QueueView
import com.example.core.model.TicketFilter
import com.example.core.model.TicketId
import com.example.core.network.BackendEnvironment
import com.example.core.network.SseStreamState
import com.example.core.session.AuthState
import com.example.data.support.InvalidationSignal
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.CustomThemeConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface StreamBannerState {
    data object Idle : StreamBannerState
    data object Connected : StreamBannerState
    data class Reconnecting(val retryInSeconds: Int, val reason: String) : StreamBannerState
    data class Unavailable(val message: String) : StreamBannerState
}

class AppViewModel(private val container: AppContainer) : ViewModel() {
    val authState: StateFlow<AuthState> = container.auth.state

    val appearanceMode: StateFlow<AppearanceMode> = container.preferencesStore.appearanceMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppearanceMode.SYSTEM)

    val themeConfig: StateFlow<CustomThemeConfig> = container.preferencesStore.themeConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, CustomThemeConfig())

    val selectedEnvironment: StateFlow<BackendEnvironment> = container.preferencesStore.environment
        .stateIn(viewModelScope, SharingStarted.Eagerly, BackendEnvironment.PRODUCTION)

    val logWordWrap: StateFlow<Boolean> = container.preferencesStore.logWordWrap
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _streamState = MutableStateFlow<StreamBannerState>(StreamBannerState.Idle)
    val streamState: StateFlow<StreamBannerState> = _streamState.asStateFlow()

    private val _queueFilter = MutableStateFlow(TicketFilter())
    val queueFilter: StateFlow<TicketFilter> = _queueFilter.asStateFlow()

    private val _pendingDeepLinkTicket = MutableStateFlow<TicketId?>(null)
    val pendingDeepLinkTicket: StateFlow<TicketId?> = _pendingDeepLinkTicket.asStateFlow()

    private val _launchBrowserUrl = MutableStateFlow<String?>(null)
    val launchBrowserUrl: StateFlow<String?> = _launchBrowserUrl.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var authJob: Job? = null
    private var sseJob: Job? = null
    private var coalesceJob: Job? = null
    private var isForeground: Boolean = false
    private var wasDisconnected: Boolean = false

    init {
        viewModelScope.launch {
            val savedView = container.preferencesStore.lastQueueView.first()
            if (savedView != null) {
                _queueFilter.value = _queueFilter.value.copy(view = savedView)
            }
            val savedEnv = container.preferencesStore.environment.first()
            container.auth.restoreExistingSession(savedEnv)
            if (container.auth.state.value is AuthState.VerifyingAccess) {
                container.auth.verifyAccess(savedEnv)
            }
        }
        viewModelScope.launch {
            authState.collect { st ->
                if (st is AuthState.Authorized && st.capabilities.canOpenEventStream && isForeground) {
                    startSseIfNeeded()
                } else {
                    stopSse()
                }
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeBrowserUrl() {
        _launchBrowserUrl.value = null
    }

    fun consumeDeepLinkTicket(): TicketId? {
        val current = _pendingDeepLinkTicket.value
        _pendingDeepLinkTicket.value = null
        return current
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        viewModelScope.launch { container.preferencesStore.setAppearanceMode(mode) }
    }

    fun updateThemeConfig(config: CustomThemeConfig) {
        viewModelScope.launch { container.preferencesStore.setThemeConfig(config) }
    }

    fun resetThemeConfig() {
        viewModelScope.launch { container.preferencesStore.setThemeConfig(CustomThemeConfig()) }
    }

    fun setLogWordWrap(enabled: Boolean) {
        viewModelScope.launch { container.preferencesStore.setLogWordWrap(enabled) }
    }

    fun updateQueueFilter(next: TicketFilter) {
        val viewChanged = next.view != _queueFilter.value.view
        _queueFilter.value = next
        if (viewChanged) {
            viewModelScope.launch { container.preferencesStore.setLastQueueView(next.view) }
        }
    }

    fun setQueueView(view: QueueView) {
        updateQueueFilter(_queueFilter.value.copy(view = view, ownershipOverride = null))
    }

    fun selectEnvironment(env: BackendEnvironment) {
        viewModelScope.launch {
            stopSse()
            container.preferencesStore.setEnvironment(env)
            container.auth.selectEnvironment(env)
            if (container.auth.state.value is AuthState.VerifyingAccess) {
                container.auth.verifyAccess(env)
            }
        }
    }

    fun startSignIn() {
        authJob?.cancel()
        authJob = viewModelScope.launch {
            val env = selectedEnvironment.value
            container.auth.signInWithMicrosoftBrowser(
                env = env,
                onOpenUrl = { url -> _launchBrowserUrl.value = url },
            )
        }
    }

    fun startDeviceCodeSignIn() {
        authJob?.cancel()
        authJob = viewModelScope.launch {
            val env = selectedEnvironment.value
            container.auth.signInWithDeviceCode(env)
        }
    }

    fun openExternalUrl(url: String) {
        _launchBrowserUrl.value = url
    }

    fun cancelAuth() {
        authJob?.cancel()
        authJob = null
        container.auth.cancelPendingAttempt()
    }

    fun recheckAccess() {
        viewModelScope.launch {
            container.auth.verifyAccess(selectedEnvironment.value)
        }
    }

    fun switchAccount() {
        authJob?.cancel()
        authJob = null
        viewModelScope.launch {
            stopSse()
            container.auth.signOutRemoteAndLocal()
        }
    }

    fun signOut() {
        authJob?.cancel()
        authJob = null
        viewModelScope.launch {
            stopSse()
            container.auth.signOutRemoteAndLocal()
        }
    }

    fun handleIncomingUri(uri: Uri) {
        val host = uri.host ?: return
        val path = uri.path.orEmpty()
        val env = selectedEnvironment.value
        if (!uri.scheme.equals("https", ignoreCase = true) || !host.equals(env.host, ignoreCase = true)) {
            return
        }
        if (path.startsWith("/support/tickets/")) {
            val idSegment = path.removePrefix("/support/tickets/").substringBefore('/').trim()
            if (idSegment.isNotEmpty() && idSegment.length <= 128) {
                _pendingDeepLinkTicket.value = TicketId(idSegment)
            }
        }
    }

    fun onAppForeground() {
        val wasBg = !isForeground
        isForeground = true
        val st = authState.value
        if (st is AuthState.Authorized) {
            if (st.capabilities.canOpenEventStream) {
                startSseIfNeeded()
            }
            if (wasBg) {
                container.repository.emitInvalidation(InvalidationSignal.Resync)
            }
        }
    }

    fun onAppBackground() {
        isForeground = false
        stopSse()
    }

    fun reconnectSseNow() {
        stopSse()
        val st = authState.value
        if (st is AuthState.Authorized && st.capabilities.canOpenEventStream && isForeground) {
            startSseIfNeeded()
        }
    }

    private fun startSseIfNeeded() {
        if (sseJob?.isActive == true) return
        sseJob = viewModelScope.launch {
            container.sseClient.stream().collect { evt ->
                when (evt) {
                    SseStreamState.Connected -> {
                        _streamState.value = StreamBannerState.Connected
                        if (wasDisconnected) {
                            wasDisconnected = false
                            container.repository.emitInvalidation(InvalidationSignal.Resync)
                        }
                    }
                    is SseStreamState.Reconnecting -> {
                        wasDisconnected = true
                        _streamState.value = StreamBannerState.Reconnecting(evt.retryInSeconds, evt.reason)
                    }
                    is SseStreamState.Unauthorized -> {
                        _streamState.value = StreamBannerState.Idle
                        if (evt.status == 401) container.auth.handleUnauthorized()
                    }
                    is SseStreamState.Unavailable -> {
                        _streamState.value = StreamBannerState.Unavailable(evt.message)
                    }
                    is SseStreamState.Event -> dispatchSseEvent(evt.sse.event, evt.sse.data)
                }
            }
        }
    }

    private fun stopSse() {
        sseJob?.cancel()
        sseJob = null
        coalesceJob?.cancel()
        coalesceJob = null
        _streamState.value = StreamBannerState.Idle
    }

    private fun dispatchSseEvent(eventName: String, rawData: String) {
        val json = runCatching { JSONObject(rawData) }.getOrNull()
        val ticketId = (
            json?.optString("ticket_id")?.takeIf { it.isNotBlank() && it != "null" }
                ?: json?.optJSONObject("ticket")?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
                ?: json?.optJSONObject("data")?.optString("ticket_id")?.takeIf { it.isNotBlank() && it != "null" }
                ?: if (eventName.startsWith("ticket") || eventName.startsWith("message")) {
                    json?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
                } else null
            )?.let(::TicketId)
        when (eventName) {
            "ticket_removed", "ticket_deleted", "access_revoked" -> {
                if (ticketId != null) {
                    container.repository.emitInvalidation(InvalidationSignal.TicketRemoved(ticketId))
                } else {
                    scheduleCoalescedQueueInvalidation()
                }
            }
            "agent_step", "agent_progress" -> {
                val step = json?.optString("step").orEmpty().ifBlank { "Working…" }
                if (ticketId != null) {
                    container.repository.emitInvalidation(InvalidationSignal.AgentProgress(ticketId, step))
                }
            }
            "agent_typing" -> {
                if (ticketId != null) {
                    val typing = json?.optBoolean("typing", true) ?: true
                    val step = json?.optString("step")?.takeIf { it.isNotBlank() && it != "null" }
                    val name = json?.optString("name")?.takeIf { it.isNotBlank() && it != "null" } ?: "Frost"
                    container.repository.emitInvalidation(
                        InvalidationSignal.TypingSignal(ticketId = ticketId, actorName = name, isAgent = true, typing = typing, stepText = step),
                    )
                }
            }
            "staff_typing", "typing" -> {
                if (ticketId != null) {
                    val actor = json?.optString("actor_name")?.takeIf { it.isNotBlank() && it != "null" }
                        ?: json?.optString("name")?.takeIf { it.isNotBlank() && it != "null" }
                    val typing = json?.optBoolean("typing", true) ?: true
                    val isAgent = json?.optString("actor_kind").equals("agent", ignoreCase = true)
                    if (actor != null) {
                        container.repository.emitInvalidation(
                            InvalidationSignal.TypingSignal(ticketId = ticketId, actorName = actor, isAgent = isAgent, typing = typing),
                        )
                    }
                }
            }
            "link_approval" -> container.repository.emitInvalidation(InvalidationSignal.LinkApprovals)
            "test_build" -> container.repository.emitInvalidation(InvalidationSignal.Builds)
            else -> {
                if (ticketId != null) {
                    container.repository.emitInvalidation(InvalidationSignal.TicketChanged(ticketId))
                }
                scheduleCoalescedQueueInvalidation()
            }
        }
    }

    private fun scheduleCoalescedQueueInvalidation() {
        if (coalesceJob?.isActive == true) return
        coalesceJob = viewModelScope.launch {
            delay(400L)
            container.repository.emitInvalidation(InvalidationSignal.QueuesAndFeed)
        }
    }

    override fun onCleared() {
        stopSse()
        super.onCleared()
    }

    companion object {
        fun openCustomTab(context: Context, url: String) {
            if (!DiscordText.isSafeExternalUrl(url)) return
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                putExtras(
                    android.os.Bundle().apply {
                        putBinder("androidx.browser.customtabs.extra.SESSION", null)
                    },
                )
                addCategory(Intent.CATEGORY_BROWSABLE)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(intent) }
        }

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(container) as T
            }
    }
}
