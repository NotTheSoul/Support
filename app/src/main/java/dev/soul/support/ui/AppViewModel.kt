package dev.soul.support.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.soul.support.AppContainer
import dev.soul.support.core.debug.LogLevel
import dev.soul.support.core.model.DiscordText
import dev.soul.support.core.model.QueueView
import dev.soul.support.core.model.TicketFilter
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.network.BackendEnvironment
import dev.soul.support.core.network.SseStreamState
import dev.soul.support.core.session.AuthState
import dev.soul.support.core.session.PreferencesStore
import dev.soul.support.data.support.InvalidationSignal
import dev.soul.support.ui.theme.AppearanceMode
import dev.soul.support.ui.theme.CustomThemeConfig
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

    val debugModeEnabled: StateFlow<Boolean> = container.preferencesStore.debugModeEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val debugOverlayEnabled: StateFlow<Boolean> = container.preferencesStore.debugOverlayEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _localReadTimestamps = MutableStateFlow<Map<String, Long>>(emptyMap())
    val localReadTimestamps: StateFlow<Map<String, Long>> = _localReadTimestamps.asStateFlow()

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
            container.preferencesStore.localReadTimestamps.collect { stored ->
                if (stored.isNotEmpty()) {
                    var merged = _localReadTimestamps.value
                    for ((k, v) in stored) {
                        merged = PreferencesStore.mergeReadTimestamp(merged, k, v)
                    }
                    if (merged !== _localReadTimestamps.value) {
                        _localReadTimestamps.value = merged
                    }
                }
            }
        }
        viewModelScope.launch {
            debugModeEnabled.collect { enabled ->
                if (enabled) container.logcatManager.startCapture()
                else container.logcatManager.stopCapture()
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

    fun setDebugModeEnabled(enabled: Boolean) {
        container.logcatManager.appendInternal(LogLevel.INFO, "PolyfrostDebug", "Debug tools ${if (enabled) "enabled" else "disabled"}")
        viewModelScope.launch { container.preferencesStore.setDebugModeEnabled(enabled) }
    }

    fun setDebugOverlayEnabled(enabled: Boolean) {
        container.logcatManager.appendInternal(LogLevel.INFO, "PolyfrostDebug", "F3 overlay ${if (enabled) "enabled" else "disabled"}")
        viewModelScope.launch { container.preferencesStore.setDebugOverlayEnabled(enabled) }
    }

    fun markTicketRead(ticketId: TicketId, readThroughMs: Long) {
        if (readThroughMs <= 0L) return
        val scopeKey = "${selectedEnvironment.value.id}|${ticketId.value}"
        val next = PreferencesStore.mergeReadTimestamp(_localReadTimestamps.value, scopeKey, readThroughMs)
        if (next === _localReadTimestamps.value) return
        _localReadTimestamps.value = next
        viewModelScope.launch { container.preferencesStore.markTicketRead(scopeKey, readThroughMs) }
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
                        if (debugModeEnabled.value) {
                            container.logcatManager.appendInternal(LogLevel.INFO, "SSE", "Stream connected")
                        }
                        if (wasDisconnected) {
                            wasDisconnected = false
                            container.repository.emitInvalidation(InvalidationSignal.Resync)
                        }
                    }
                    is SseStreamState.Reconnecting -> {
                        wasDisconnected = true
                        _streamState.value = StreamBannerState.Reconnecting(evt.retryInSeconds, evt.reason)
                        if (debugModeEnabled.value) {
                            container.logcatManager.appendInternal(LogLevel.WARN, "SSE", "Reconnecting in ${evt.retryInSeconds}s: ${evt.reason}")
                        }
                    }
                    is SseStreamState.Unauthorized -> {
                        _streamState.value = StreamBannerState.Idle
                        if (debugModeEnabled.value) {
                            container.logcatManager.appendInternal(LogLevel.ERROR, "SSE", "Unauthorized (${evt.status})")
                        }
                        if (evt.status == 401) container.auth.handleUnauthorized()
                    }
                    is SseStreamState.Unavailable -> {
                        _streamState.value = StreamBannerState.Unavailable(evt.message)
                        if (debugModeEnabled.value) {
                            container.logcatManager.appendInternal(LogLevel.ERROR, "SSE", "Unavailable: ${evt.message}")
                        }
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

    private fun JSONObject.cleanStr(key: String): String? =
        optString(key).takeIf { it.isNotBlank() && it != "null" }

    private fun dispatchSseEvent(eventName: String, rawData: String) {
        val root = runCatching { JSONObject(rawData) }.getOrNull()
        val payload = root?.optJSONObject("data") ?: root?.optJSONObject("payload") ?: root
        val resolvedEvent = (
            eventName.takeIf { it.isNotBlank() && it != "message" }
                ?: root?.cleanStr("type")
                ?: root?.cleanStr("event")
                ?: root?.cleanStr("kind")
                ?: payload?.cleanStr("type")
                ?: eventName
            ).trim().lowercase()

        val ticketId = (
            payload?.cleanStr("ticket_id")
                ?: root?.cleanStr("ticket_id")
                ?: payload?.optJSONObject("ticket")?.cleanStr("id")
                ?: root?.optJSONObject("ticket")?.cleanStr("id")
                ?: if (resolvedEvent.startsWith("ticket") || resolvedEvent.startsWith("message")) {
                    payload?.cleanStr("id") ?: root?.cleanStr("id")
                } else null
            )?.let(::TicketId)

        when (resolvedEvent) {
            "ticket_removed", "ticket_deleted", "access_revoked" -> {
                if (ticketId != null) {
                    container.repository.emitInvalidation(InvalidationSignal.TicketRemoved(ticketId))
                } else {
                    scheduleCoalescedQueueInvalidation()
                }
            }
            "agent_step", "agent_progress", "agent_status", "agent_run" -> {
                val step = payload?.cleanStr("step")
                    ?: payload?.cleanStr("label")
                    ?: payload?.cleanStr("status")
                    ?: payload?.cleanStr("message")
                    ?: payload?.cleanStr("detail")
                    ?: payload?.cleanStr("text")
                    ?: "Working…"
                val stopped = payload?.optBoolean("done", false) == true ||
                    step.equals("done", ignoreCase = true) ||
                    step.equals("idle", ignoreCase = true)
                if (ticketId != null) {
                    if (stopped) {
                        container.repository.emitInvalidation(
                            InvalidationSignal.TypingSignal(ticketId = ticketId, actorName = "Frost", isAgent = true, typing = false),
                        )
                    } else {
                        container.repository.emitInvalidation(InvalidationSignal.AgentProgress(ticketId, step))
                    }
                }
            }
            "agent_typing" -> {
                if (ticketId != null) {
                    val stateStr = payload?.cleanStr("state")?.lowercase() ?: payload?.cleanStr("action")?.lowercase()
                    val typing = when {
                        stateStr == "stop" || stateStr == "stopped" || stateStr == "done" || stateStr == "idle" -> false
                        payload?.has("typing") == true -> payload.optBoolean("typing", true)
                        payload?.has("is_typing") == true -> payload.optBoolean("is_typing", true)
                        payload?.has("active") == true -> payload.optBoolean("active", true)
                        payload?.has("running") == true -> payload.optBoolean("running", true)
                        else -> true
                    }
                    val step = payload?.cleanStr("step") ?: payload?.cleanStr("status") ?: payload?.cleanStr("label")
                    val name = payload?.cleanStr("name") ?: payload?.cleanStr("actor_name") ?: "Frost"
                    container.repository.emitInvalidation(
                        InvalidationSignal.TypingSignal(ticketId = ticketId, actorName = name, isAgent = true, typing = typing, stepText = step),
                    )
                }
            }
            "staff_typing", "typing", "contact_typing", "user_typing", "ticket_typing", "presence" -> {
                if (ticketId != null && (resolvedEvent != "presence" || payload?.has("typing") == true || payload?.has("is_typing") == true)) {
                    val stateStr = payload?.cleanStr("state")?.lowercase() ?: payload?.cleanStr("action")?.lowercase()
                    val typing = when {
                        stateStr == "stop" || stateStr == "stopped" || stateStr == "done" || stateStr == "idle" -> false
                        payload?.has("typing") == true -> payload.optBoolean("typing", true)
                        payload?.has("is_typing") == true -> payload.optBoolean("is_typing", true)
                        payload?.has("active") == true -> payload.optBoolean("active", true)
                        else -> true
                    }
                    val isAgent = resolvedEvent == "agent_typing" ||
                        payload?.cleanStr("actor_kind").equals("agent", ignoreCase = true) ||
                        payload?.cleanStr("kind").equals("agent", ignoreCase = true)
                    val actor = payload?.cleanStr("actor_name")
                        ?: payload?.cleanStr("staff_name")
                        ?: payload?.cleanStr("display_name")
                        ?: payload?.cleanStr("name")
                        ?: payload?.cleanStr("username")
                        ?: payload?.cleanStr("user")
                        ?: payload?.cleanStr("actor")
                        ?: if (isAgent) "Frost" else if (resolvedEvent == "contact_typing" || resolvedEvent == "user_typing") "Player" else "Staff"
                    container.repository.emitInvalidation(
                        InvalidationSignal.TypingSignal(
                            ticketId = ticketId,
                            actorName = actor,
                            isAgent = isAgent,
                            typing = typing,
                            stepText = payload?.cleanStr("step"),
                        ),
                    )
                }
            }
            "link_approval" -> container.repository.emitInvalidation(InvalidationSignal.LinkApprovals)
            "test_build" -> container.repository.emitInvalidation(InvalidationSignal.Builds)
            else -> {
                val isMessageEvent = resolvedEvent.contains("message") || resolvedEvent == "reply"
                if (ticketId != null) {
                    container.repository.emitInvalidation(InvalidationSignal.TicketChanged(ticketId, clearTyping = isMessageEvent))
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
