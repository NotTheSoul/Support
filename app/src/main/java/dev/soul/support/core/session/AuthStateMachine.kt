package dev.soul.support.core.session

import dev.soul.support.core.model.AccountId
import dev.soul.support.core.model.Perm
import dev.soul.support.core.model.SessionEpoch
import dev.soul.support.core.model.StaffId
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.network.ApiErrorKind
import dev.soul.support.core.network.ApiResult
import dev.soul.support.core.network.BackendEnvironment
import dev.soul.support.core.network.PolyfrostApiService
import dev.soul.support.core.network.safeApiCall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicLong

sealed interface AuthState {
    data object SignedOut : AuthState
    data class Authorizing(val env: BackendEnvironment, val statusNote: String? = null) : AuthState
    data class DeviceCodeReady(
        val env: BackendEnvironment,
        val userCode: String,
        val verificationUri: String,
        val expiresInSeconds: Long,
    ) : AuthState
    data class VerifyingIdentity(val env: BackendEnvironment) : AuthState
    data class VerifyingAccess(val env: BackendEnvironment) : AuthState
    data class Authorized(
        val env: BackendEnvironment,
        val capabilities: SupportCapabilities,
        val sessionEpoch: SessionEpoch,
    ) : AuthState
    data object Cancelled : AuthState
    data class Denied(val reason: String) : AuthState
    data class LockedNeedsVerification(val reason: String) : AuthState
    data class ServiceUnavailable(
        val message: String,
        val suggestDeviceCode: Boolean = false,
    ) : AuthState
    data class Expired(val message: String) : AuthState
}

/**
 * Pure PKCE helpers (easy to unit test without Android framework).
 */
object PkceHelpers {
    private val rng = SecureRandom()

    fun generateRandomBase64Url(bytes: Int = 32): String {
        val buf = ByteArray(bytes)
        rng.nextBytes(buf)
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(buf)
    }

    fun s256Challenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
}

class AuthStateMachine(
    private val vault: KeystoreVault,
    private val microsoftAuth: MicrosoftAuthClient,
    private val apiProvider: (BackendEnvironment) -> PolyfrostApiService,
    private val onSessionCleared: (SessionEpoch) -> Unit,
) {
    private val epochCounter = AtomicLong(1L)
    private val _state = MutableStateFlow<AuthState>(AuthState.SignedOut)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    @Volatile
    private var activeToken: String? = null

    @Volatile
    private var activeEpoch: SessionEpoch = SessionEpoch(epochCounter.get())

    @Volatile
    private var activeEnvironment: BackendEnvironment = BackendEnvironment.PRODUCTION

    fun currentCredentials(): Pair<String?, SessionEpoch> = activeToken to activeEpoch
    fun currentEnvironment(): BackendEnvironment = activeEnvironment
    fun currentEpoch(): SessionEpoch = activeEpoch

    fun isEpochCurrent(epoch: SessionEpoch): Boolean = epoch == activeEpoch

    fun selectEnvironment(env: BackendEnvironment) {
        if (env != activeEnvironment) {
            signOutLocal()
            activeEnvironment = env
            restoreExistingSession(env)
        }
    }

    fun restoreExistingSession(env: BackendEnvironment) {
        activeEnvironment = env
        val stored = vault.getString(tokenKey(env))
        if (stored.isNullOrBlank()) {
            activeToken = null
            _state.value = AuthState.SignedOut
            return
        }
        activeToken = stored
        activeEpoch = SessionEpoch(epochCounter.incrementAndGet())
        _state.value = AuthState.VerifyingAccess(env)
    }

    /**
     * Exact plus-admin-dashboard browser sign-in flow:
     * 1. Microsoft OAuth v2 PKCE (consumers tenant, OneClient public client ID, XboxLive.signin)
     * 2. Temporary 127.0.0.1 loopback listener captures the authorization code
     * 3. Xbox Live -> XSTS -> POST /v1/dashboard/login -> __Host-plus_session PASETO token
     * 4. GET /v1/me loads live permissions and roles
     */
    suspend fun signInWithMicrosoftBrowser(
        env: BackendEnvironment,
        onOpenUrl: (String) -> Unit,
    ) {
        activeEnvironment = env
        microsoftAuth.cancelActiveLoopback()
        _state.value = AuthState.Authorizing(env, "Waiting for Microsoft sign-in in your browser…")

        val attempt = try {
            microsoftAuth.prepareBrowserPkce()
        } catch (_: Exception) {
            _state.value = AuthState.ServiceUnavailable(
                message = "Could not start local sign-in listener. Try signing in with a code instead.",
                suggestDeviceCode = true,
            )
            return
        }

        onOpenUrl(attempt.authorizeUrl)

        val code = when (val cb = microsoftAuth.awaitLoopbackCallback(attempt)) {
            is MicrosoftAuthOutcome.Ok -> cb.value
            is MicrosoftAuthOutcome.Error -> {
                _state.value = AuthState.ServiceUnavailable(
                    message = cb.message,
                    suggestDeviceCode = cb.suggestDeviceCode,
                )
                return
            }
        }

        _state.value = AuthState.VerifyingIdentity(env)
        val msToken = when (val tok = microsoftAuth.exchangeAuthCode(code, attempt.redirectUri, attempt.verifier)) {
            is MicrosoftAuthOutcome.Ok -> tok.value
            is MicrosoftAuthOutcome.Error -> {
                _state.value = AuthState.ServiceUnavailable(
                    message = tok.message,
                    suggestDeviceCode = tok.suggestDeviceCode,
                )
                return
            }
        }

        completeXboxAndDashboardLogin(env, msToken)
    }

    /**
     * Fallback/alternative Microsoft OAuth Device Code flow using the exact same
     * public client ID (9419b7ee-1448-4d1b-b52a-550d8f36ab56) and XboxLive.signin scope.
     * Requires no redirect URI registration on Entra ID.
     */
    suspend fun signInWithDeviceCode(env: BackendEnvironment) {
        activeEnvironment = env
        microsoftAuth.cancelActiveLoopback()
        _state.value = AuthState.Authorizing(env, "Requesting a Microsoft sign-in code…")

        val prompt = when (val dc = microsoftAuth.requestDeviceCode()) {
            is MicrosoftAuthOutcome.Ok -> dc.value
            is MicrosoftAuthOutcome.Error -> {
                _state.value = AuthState.ServiceUnavailable(dc.message, suggestDeviceCode = false)
                return
            }
        }

        _state.value = AuthState.DeviceCodeReady(
            env = env,
            userCode = prompt.userCode,
            verificationUri = prompt.verificationUri,
            expiresInSeconds = prompt.expiresInSeconds,
        )

        val msToken = when (val tok = microsoftAuth.pollDeviceCodeToken(prompt)) {
            is MicrosoftAuthOutcome.Ok -> tok.value
            is MicrosoftAuthOutcome.Error -> {
                _state.value = if (tok.isAccessDenied) {
                    AuthState.Denied(tok.message)
                } else {
                    AuthState.ServiceUnavailable(tok.message)
                }
                return
            }
        }

        _state.value = AuthState.VerifyingIdentity(env)
        completeXboxAndDashboardLogin(env, msToken)
    }

    private suspend fun completeXboxAndDashboardLogin(
        env: BackendEnvironment,
        microsoftAccessToken: String,
    ) {
        val xsts = when (val res = microsoftAuth.exchangeXboxAndXsts(microsoftAccessToken)) {
            is MicrosoftAuthOutcome.Ok -> res.value
            is MicrosoftAuthOutcome.Error -> {
                _state.value = AuthState.ServiceUnavailable(res.message)
                return
            }
        }

        val session = when (val res = microsoftAuth.loginToDashboard(env, xsts)) {
            is MicrosoftAuthOutcome.Ok -> res.value
            is MicrosoftAuthOutcome.Error -> {
                _state.value = if (res.isAccessDenied) {
                    AuthState.Denied(res.message)
                } else {
                    AuthState.ServiceUnavailable(res.message)
                }
                return
            }
        }

        vault.putString(tokenKey(env), session.pasetoToken)
        activeToken = session.pasetoToken
        activeEpoch = SessionEpoch(epochCounter.incrementAndGet())
        verifyAccess(env)
    }

    suspend fun verifyAccess(env: BackendEnvironment = activeEnvironment) {
        val epoch = activeEpoch
        if (activeToken.isNullOrBlank()) {
            _state.value = AuthState.SignedOut
            return
        }
        _state.value = AuthState.VerifyingAccess(env)
        val api = apiProvider(env)
        val meRes = safeApiCall { api.getMe() }
        if (!isEpochCurrent(epoch)) return

        when (meRes) {
            is ApiResult.Err -> {
                when (meRes.kind) {
                    ApiErrorKind.UNAUTHORIZED -> {
                        signOutLocal()
                        _state.value = AuthState.Expired(meRes.message)
                    }
                    ApiErrorKind.FORBIDDEN -> {
                        signOutLocal()
                        _state.value = AuthState.Denied(meRes.message)
                    }
                    else -> {
                        _state.value = AuthState.LockedNeedsVerification(meRes.message)
                    }
                }
                return
            }
            is ApiResult.Ok -> {
                val raw = meRes.value?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (json == null) {
                    _state.value = AuthState.LockedNeedsVerification("Malformed identity response.")
                    return
                }
                val mask = Perm.parseDecimalMask(json.optString("permissions"))
                if (mask == null) {
                    signOutLocal()
                    _state.value = AuthState.Denied("Malformed permission mask. Access denied.")
                    return
                }
                val accountId = json.optString("id").takeIf { it.isNotBlank() } ?: run {
                    signOutLocal()
                    _state.value = AuthState.Denied("Account identity missing.")
                    return
                }
                val username = json.optString("username").ifBlank { "Staff" }
                val roles = json.optJSONArray("roles")?.toStringList().orEmpty()

                var caps = SupportCapabilities(
                    mask = mask,
                    accountId = AccountId(accountId),
                    username = username,
                    roles = roles,
                )
                if (!caps.canEnterSupportApp) {
                    signOutLocal()
                    _state.value = AuthState.Denied("This account doesn’t hold a Support role.")
                    return
                }

                // Only fetch /me/status when caller satisfies MeGate (never for rules-only accounts!)
                if (caps.canAccessMeStatusAndFeed) {
                    val statusRes = safeApiCall { api.getMyStatus() }
                    if (!isEpochCurrent(epoch)) return
                    if (statusRes is ApiResult.Ok) {
                        val sJson = runCatching { JSONObject(statusRes.value?.string().orEmpty()) }.getOrNull()
                        val staffId = sJson?.optInt("user_id", -1)?.takeIf { it >= 0 }
                        if (staffId != null) {
                            caps = caps.copy(staffUserId = StaffId(staffId))
                        }
                    } else if (statusRes is ApiResult.Err && statusRes.kind == ApiErrorKind.UNAUTHORIZED) {
                        signOutLocal()
                        _state.value = AuthState.Expired(statusRes.message)
                        return
                    }
                }

                _state.value = AuthState.Authorized(env, caps, epoch)
            }
        }
    }

    fun cancelPendingAttempt() {
        microsoftAuth.cancelActiveLoopback()
        if (_state.value is AuthState.Authorizing || _state.value is AuthState.DeviceCodeReady) {
            _state.value = AuthState.Cancelled
        }
    }

    fun handleUnauthorized() {
        signOutLocal()
        _state.value = AuthState.Expired("Your session ended. Sign in again.")
    }

    suspend fun signOutRemoteAndLocal() {
        val env = activeEnvironment
        val tok = activeToken
        if (!tok.isNullOrBlank()) {
            microsoftAuth.logoutFromDashboard(env, tok)
        }
        signOutLocal()
        _state.value = AuthState.SignedOut
    }

    fun signOutLocal() {
        microsoftAuth.cancelActiveLoopback()
        activeToken = null
        val newEpoch = SessionEpoch(epochCounter.incrementAndGet())
        activeEpoch = newEpoch
        vault.clearPrefix("token_")
        vault.clearPrefix("pending_")
        onSessionCleared(newEpoch)
    }

    private fun tokenKey(env: BackendEnvironment) = "token_${env.id}"

    private fun JSONArray.toStringList(): List<String> = List(length()) { i -> optString(i) }.filter { it.isNotBlank() }
}
