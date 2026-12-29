package dev.soul.support.core.session

import dev.soul.support.core.network.BackendEnvironment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Direct Microsoft -> Xbox Live -> XSTS -> POST /v1/dashboard/login flow mirrored
 * from plus-admin-dashboard/src/lib/microsoft.ts and plus-backend/src/api/v1/dashboard.rs.
 *
 * Uses OneClient's public Azure client ID (no client secret, no backend modifications required).
 * All intermediate tokens remain strictly in memory and are never logged.
 */
data class DeviceCodePrompt(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSeconds: Long,
    val intervalSeconds: Long,
)

data class XboxXstsToken(
    val userHash: String,
    val xstsToken: String,
)

data class DashboardSessionResult(
    val pasetoToken: String,
    val maxAgeSeconds: Long?,
)

sealed interface MicrosoftAuthOutcome<out T> {
    data class Ok<T>(val value: T) : MicrosoftAuthOutcome<T>
    data class Error(
        val message: String,
        val isAccessDenied: Boolean = false,
        val suggestDeviceCode: Boolean = false,
    ) : MicrosoftAuthOutcome<Nothing>
}

class MicrosoftAuthClient(
    httpClient: OkHttpClient,
) {
    private val authClient: OkHttpClient = httpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    @Volatile
    private var activeServerSocket: ServerSocket? = null

    fun cancelActiveLoopback() {
        runCatching { activeServerSocket?.close() }
        activeServerSocket = null
    }

    /**
     * Opens a temporary loopback listener on 127.0.0.1 and returns (authorizeUrl, port, state, verifier).
     * Call [awaitLoopbackCallback] immediately on IO dispatcher while opening [authorizeUrl] in a Custom Tab.
     */
    fun prepareBrowserPkce(): BrowserPkceAttempt {
        cancelActiveLoopback()
        val socket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).apply {
            soTimeout = LOOPBACK_TIMEOUT_MS
        }
        activeServerSocket = socket
        val port = socket.localPort
        val redirectUri = "http://localhost:$port/"
        val state = PkceHelpers.generateRandomBase64Url(24)
        val verifier = PkceHelpers.generateRandomBase64Url(32)
        val challenge = PkceHelpers.s256Challenge(verifier)
        val authUrl = buildAuthorizeUrl(
            redirectUri = redirectUri,
            state = state,
            codeChallenge = challenge,
        )
        return BrowserPkceAttempt(
            socket = socket,
            redirectUri = redirectUri,
            state = state,
            verifier = verifier,
            authorizeUrl = authUrl,
        )
    }

    suspend fun awaitLoopbackCallback(attempt: BrowserPkceAttempt): MicrosoftAuthOutcome<String> =
        withContext(Dispatchers.IO) {
            try {
                attempt.socket.use { server ->
                    while (currentCoroutineContext().isActive) {
                        val client = try {
                            server.accept()
                        } catch (_: SocketTimeoutException) {
                            return@withContext MicrosoftAuthOutcome.Error(
                                message = "Microsoft sign-in timed out. Try again or use a sign-in code.",
                                suggestDeviceCode = true,
                            )
                        }
                        client.use { conn ->
                            conn.soTimeout = 5_000
                            val reader = BufferedReader(InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))
                            val requestLine = reader.readLine().orEmpty()
                            // Ignore browser favicon/preflight requests and keep waiting for the OAuth redirect.
                            val parts = requestLine.split(' ')
                            if (parts.size < 2 || parts[0] != "GET") {
                                writeHttpResponse(conn, 405, "Method Not Allowed", "Invalid request.")
                                continue
                            }
                            val target = parts[1]
                            if (target.startsWith("/favicon")) {
                                writeHttpResponse(conn, 404, "Not Found", "")
                                continue
                            }
                            val params = parseLoopbackQuery(target)
                            val stateList = params["state"].orEmpty()
                            val codeList = params["code"].orEmpty()
                            val errorList = params["error"].orEmpty()
                            val errorDesc = params["error_description"]?.firstOrNull()

                            if (stateList.size != 1 || stateList.first() != attempt.state) {
                                writeHttpResponse(
                                    conn,
                                    400,
                                    "Bad Request",
                                    "Sign-in state did not match. Return to Polyfrost Support and try again.",
                                )
                                return@withContext MicrosoftAuthOutcome.Error(
                                    message = "Sign-in state did not match; try again.",
                                )
                            }
                            if (codeList.size > 1 || errorList.size > 1) {
                                writeHttpResponse(
                                    conn,
                                    400,
                                    "Bad Request",
                                    "Duplicate callback parameters received.",
                                )
                                return@withContext MicrosoftAuthOutcome.Error("Duplicate sign-in parameters received.")
                            }
                            if (errorList.isNotEmpty()) {
                                val err = errorList.first()
                                val msg = errorDesc?.takeIf { it.isNotBlank() } ?: "Microsoft sign-in was cancelled ($err)."
                                writeHttpResponse(
                                    conn,
                                    200,
                                    "OK",
                                    "Sign-in was not completed. You can close this tab and return to Polyfrost Support.",
                                )
                                return@withContext MicrosoftAuthOutcome.Error(
                                    message = msg,
                                    suggestDeviceCode = err == "invalid_request" || err == "unauthorized_client",
                                )
                            }
                            val code = codeList.firstOrNull()?.takeIf { it.isNotBlank() }
                            if (code == null) {
                                writeHttpResponse(conn, 400, "Bad Request", "Missing authorization code.")
                                return@withContext MicrosoftAuthOutcome.Error("Missing authorization code.")
                            }
                            writeHttpResponse(
                                conn,
                                200,
                                "OK",
                                "Microsoft sign-in received. You can close this tab and return to Polyfrost Support.",
                            )
                            return@withContext MicrosoftAuthOutcome.Ok(code)
                        }
                    }
                    MicrosoftAuthOutcome.Error("Sign-in cancelled.")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                MicrosoftAuthOutcome.Error(
                    message = "Sign-in cancelled or interrupted.",
                    suggestDeviceCode = true,
                )
            } finally {
                if (activeServerSocket === attempt.socket) {
                    activeServerSocket = null
                }
            }
        }

    suspend fun exchangeAuthCode(
        code: String,
        redirectUri: String,
        codeVerifier: String,
    ): MicrosoftAuthOutcome<String> = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("client_id", CLIENT_ID)
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", redirectUri)
            .add("code_verifier", codeVerifier)
            .build()
        val request = Request.Builder()
            .url(MS_TOKEN_URL)
            .header("Accept", "application/json")
            .post(form)
            .build()
        runCatching {
            authClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                if (!response.isSuccessful) {
                    val desc = json.optString("error_description").ifBlank { "Microsoft sign-in failed." }
                    val err = json.optString("error")
                    MicrosoftAuthOutcome.Error(
                        message = desc,
                        suggestDeviceCode = err == "invalid_client" || err == "unauthorized_client" || desc.contains("AADSTS"),
                    )
                } else {
                    val token = json.optString("access_token")
                    if (token.isBlank()) {
                        MicrosoftAuthOutcome.Error("Microsoft response did not include an access token.")
                    } else {
                        MicrosoftAuthOutcome.Ok(token)
                    }
                }
            }
        }.getOrElse {
            MicrosoftAuthOutcome.Error("Could not reach Microsoft sign-in. Check your connection.")
        }
    }

    suspend fun requestDeviceCode(): MicrosoftAuthOutcome<DeviceCodePrompt> = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("client_id", CLIENT_ID)
            .add("scope", SCOPE)
            .build()
        val request = Request.Builder()
            .url(MS_DEVICE_CODE_URL)
            .header("Accept", "application/json")
            .post(form)
            .build()
        runCatching {
            authClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                if (!response.isSuccessful) {
                    val desc = json.optString("error_description")
                        .ifBlank { "Microsoft device code sign-in is unavailable right now." }
                    MicrosoftAuthOutcome.Error(desc)
                } else {
                    val deviceCode = json.optString("device_code")
                    val userCode = json.optString("user_code")
                    val rawUri = json.optString("verification_uri")
                    val verificationUri = if (rawUri.startsWith("https://", ignoreCase = true)) {
                        rawUri
                    } else {
                        "https://microsoft.com/devicelogin"
                    }
                    val expiresIn = json.optLong("expires_in", 900L)
                    val interval = json.optLong("interval", 5L).coerceAtLeast(3L)
                    if (deviceCode.isBlank() || userCode.isBlank()) {
                        MicrosoftAuthOutcome.Error("Microsoft returned an incomplete device code response.")
                    } else {
                        MicrosoftAuthOutcome.Ok(
                            DeviceCodePrompt(
                                deviceCode = deviceCode,
                                userCode = userCode,
                                verificationUri = verificationUri,
                                expiresInSeconds = expiresIn,
                                intervalSeconds = interval,
                            ),
                        )
                    }
                }
            }
        }.getOrElse {
            MicrosoftAuthOutcome.Error("Could not reach Microsoft sign-in. Check your connection.")
        }
    }

    suspend fun pollDeviceCodeToken(prompt: DeviceCodePrompt): MicrosoftAuthOutcome<String> = withContext(Dispatchers.IO) {
        val deadlineMs = System.currentTimeMillis() + (prompt.expiresInSeconds * 1000L)
        var intervalMs = prompt.intervalSeconds * 1000L

        while (currentCoroutineContext().isActive && System.currentTimeMillis() < deadlineMs) {
            delay(intervalMs)
            val form = FormBody.Builder()
                .add("client_id", CLIENT_ID)
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .add("device_code", prompt.deviceCode)
                .build()
            val request = Request.Builder()
                .url(MS_TOKEN_URL)
                .header("Accept", "application/json")
                .post(form)
                .build()
            val outcome = runCatching {
                authClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                    if (response.isSuccessful) {
                        val token = json.optString("access_token")
                        if (token.isNotBlank()) return@use PollStep.Done(MicrosoftAuthOutcome.Ok(token))
                        return@use PollStep.Done(MicrosoftAuthOutcome.Error("Microsoft token response was empty."))
                    }
                    when (json.optString("error")) {
                        "authorization_pending" -> PollStep.Pending
                        "slow_down" -> {
                            intervalMs = (intervalMs + 5_000L).coerceAtMost(20_000L)
                            PollStep.Pending
                        }
                        "authorization_declined" -> PollStep.Done(
                            MicrosoftAuthOutcome.Error("Microsoft sign-in was declined.", isAccessDenied = false),
                        )
                        "expired_token" -> PollStep.Done(
                            MicrosoftAuthOutcome.Error("That sign-in code expired. Request a new code."),
                        )
                        else -> PollStep.Done(
                            MicrosoftAuthOutcome.Error(
                                json.optString("error_description").ifBlank { "Microsoft sign-in failed." },
                            ),
                        )
                    }
                }
            }.getOrElse {
                PollStep.Done(MicrosoftAuthOutcome.Error("Connection lost while waiting for Microsoft sign-in."))
            }
            if (outcome is PollStep.Done) return@withContext outcome.result
        }
        MicrosoftAuthOutcome.Error("That sign-in code expired. Request a new code.")
    }

    /**
     * Exact Xbox Live -> XSTS exchange from plus-admin-dashboard/src/lib/microsoft.ts.
     */
    suspend fun exchangeXboxAndXsts(microsoftAccessToken: String): MicrosoftAuthOutcome<XboxXstsToken> =
        withContext(Dispatchers.IO) {
            val xblBody = JSONObject().apply {
                put(
                    "Properties",
                    JSONObject().apply {
                        put("AuthMethod", "RPS")
                        put("SiteName", "user.auth.xboxlive.com")
                        put("RpsTicket", "d=$microsoftAccessToken")
                    },
                )
                put("RelyingParty", "http://auth.xboxlive.com")
                put("TokenType", "JWT")
            }
            val xblToken = when (val r = postXboxJson(XBL_AUTH_URL, xblBody)) {
                is MicrosoftAuthOutcome.Ok -> r.value.token
                is MicrosoftAuthOutcome.Error -> return@withContext r
            }

            val xstsBody = JSONObject().apply {
                put(
                    "Properties",
                    JSONObject().apply {
                        put("SandboxId", "RETAIL")
                        put("UserTokens", JSONArray().put(xblToken))
                    },
                )
                put("RelyingParty", "rp://api.minecraftservices.com/")
                put("TokenType", "JWT")
            }
            when (val r = postXboxJson(XSTS_AUTH_URL, xstsBody)) {
                is MicrosoftAuthOutcome.Ok -> {
                    val uhs = r.value.userHash
                    if (uhs.isNullOrBlank()) {
                        MicrosoftAuthOutcome.Error("Xbox Live did not return a user hash.")
                    } else {
                        MicrosoftAuthOutcome.Ok(XboxXstsToken(userHash = uhs, xstsToken = r.value.token))
                    }
                }
                is MicrosoftAuthOutcome.Error -> r
            }
        }

    /**
     * Calls POST /v1/dashboard/login on the active Polyfrost backend with Origin: https://plus-admin.polyfrost.org
     * (matching default_dashboard_origins() in plus-backend/src/commands/mod.rs) and extracts __Host-plus_session.
     */
    suspend fun loginToDashboard(
        env: BackendEnvironment,
        xsts: XboxXstsToken,
    ): MicrosoftAuthOutcome<DashboardSessionResult> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("user_hash", xsts.userHash)
            put("xsts_token", xsts.xstsToken)
        }.toString().toRequestBody(jsonMediaType)

        val request = Request.Builder()
            .url("${env.baseUrl}v1/dashboard/login")
            .header("Accept", "application/json")
            .header("Origin", env.dashboardOrigin)
            .post(body)
            .build()

        runCatching {
            authClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful) {
                    val parsedMsg = runCatching {
                        JSONObject(rawBody).let { obj ->
                            obj.optString("error").ifBlank { obj.optString("message") }
                        }
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: rawBody.ifBlank { null }

                    return@use MicrosoftAuthOutcome.Error(
                        message = parsedMsg ?: when (response.code) {
                            401 -> "Minecraft rejected that Xbox Live token."
                            403 -> "This account does not have permission to sign in to Polyfrost Support."
                            429 -> "Too many sign-in attempts. Try again in a minute."
                            else -> "Sign-in failed (${response.code})."
                        },
                        isAccessDenied = response.code == 403 &&
                            !(parsedMsg?.contains("admin dashboard", ignoreCase = true) == true),
                    )
                }
                val parsed = parseSessionCookie(response.headers("Set-Cookie"))
                if (parsed == null) {
                    MicrosoftAuthOutcome.Error("Polyfrost signed you in, but no session cookie was returned.")
                } else {
                    MicrosoftAuthOutcome.Ok(parsed)
                }
            }
        }.getOrElse {
            MicrosoftAuthOutcome.Error("Could not reach ${env.label} (${env.host}). Check your connection.")
        }
    }

    suspend fun logoutFromDashboard(env: BackendEnvironment, token: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${env.baseUrl}v1/dashboard/logout")
            .header("Origin", env.dashboardOrigin)
            .header("Cookie", "$SESSION_COOKIE_NAME=$token")
            .post(ByteArray(0).toRequestBody(null))
            .build()
        runCatching { authClient.newCall(request).execute().close() }
    }

    private fun postXboxJson(url: String, body: JSONObject): MicrosoftAuthOutcome<XboxRawToken> {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()
        return runCatching {
            authClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                if (!response.isSuccessful) {
                    val xerr = if (json.has("XErr") && !json.isNull("XErr")) json.optLong("XErr") else null
                    return@use MicrosoftAuthOutcome.Error(mapXboxError(xerr))
                }
                val token = json.optString("Token")
                val uhs = json.optJSONObject("DisplayClaims")
                    ?.optJSONArray("xui")
                    ?.optJSONObject(0)
                    ?.optString("uhs")
                if (token.isBlank()) {
                    MicrosoftAuthOutcome.Error("Xbox Live did not return a token.")
                } else {
                    MicrosoftAuthOutcome.Ok(XboxRawToken(token = token, userHash = uhs))
                }
            }
        }.getOrElse {
            MicrosoftAuthOutcome.Error("Could not reach Xbox Live authentication services.")
        }
    }

    private fun writeHttpResponse(conn: java.net.Socket, code: Int, reason: String, message: String) {
        val html = if (message.isBlank()) {
            ""
        } else {
            """
            <!doctype html>
            <html lang="en">
            <head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Polyfrost Support</title>
            <style>body{margin:0;min-height:100vh;display:grid;place-items:center;font:16px/1.5 system-ui,sans-serif;background:#f5f7fb;color:#111827;padding:24px;text-align:center}.card{max-width:380px;background:#fff;padding:28px;border-radius:16px;border:1px solid #e2e8f0}</style>
            </head><body><div class="card"><h2>Polyfrost Support</h2><p>$message</p></div></body></html>
            """.trimIndent()
        }
        val bytes = html.toByteArray(StandardCharsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(StandardCharsets.US_ASCII)
        runCatching {
            conn.getOutputStream().apply {
                write(header)
                write(bytes)
                flush()
            }
        }
    }

    data class BrowserPkceAttempt(
        val socket: ServerSocket,
        val redirectUri: String,
        val state: String,
        val verifier: String,
        val authorizeUrl: String,
    )

    private data class XboxRawToken(val token: String, val userHash: String?)

    private sealed interface PollStep {
        data object Pending : PollStep
        data class Done(val result: MicrosoftAuthOutcome<String>) : PollStep
    }

    companion object {
        /** OneClient's public Azure AD app ID from plus-admin-dashboard/src/lib/microsoft.ts. */
        const val CLIENT_ID = "9419b7ee-1448-4d1b-b52a-550d8f36ab56"
        const val SCOPE = "XboxLive.signin"
        const val SESSION_COOKIE_NAME = "__Host-plus_session"

        private const val MS_AUTHORIZE_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize"
        private const val MS_TOKEN_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token"
        private const val MS_DEVICE_CODE_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode"
        private const val XBL_AUTH_URL = "https://user.auth.xboxlive.com/user/authenticate"
        private const val XSTS_AUTH_URL = "https://xsts.auth.xboxlive.com/xsts/authorize"
        private const val LOOPBACK_TIMEOUT_MS = 180_000

        private val XBOX_ERRORS: Map<Long, String> = mapOf(
            2148916227L to "That Xbox account is banned.",
            2148916233L to "That Microsoft account has no Xbox profile. Sign in at minecraft.net once to create one.",
            2148916235L to "Xbox Live is not available in your country.",
            2148916236L to "That account needs adult verification on the Xbox site.",
            2148916237L to "That account needs adult verification on the Xbox site.",
            2148916238L to "That is a child account; an adult has to add it to a Microsoft family.",
        )

        fun mapXboxError(xerr: Long?): String =
            if (xerr != null) XBOX_ERRORS[xerr] ?: "Xbox Live refused that account."
            else "Xbox Live refused that account."

        fun buildAuthorizeUrl(
            redirectUri: String,
            state: String,
            codeChallenge: String,
        ): String {
            fun enc(v: String): String = URLEncoder.encode(v, StandardCharsets.UTF_8.name())
            return "$MS_AUTHORIZE_URL?" + listOf(
                "client_id" to CLIENT_ID,
                "response_type" to "code",
                "response_mode" to "query",
                "redirect_uri" to redirectUri,
                "scope" to SCOPE,
                "state" to state,
                "code_challenge" to codeChallenge,
                "code_challenge_method" to "S256",
                "prompt" to "select_account",
            ).joinToString("&") { (k, v) -> "${enc(k)}=${enc(v)}" }
        }

        fun parseLoopbackQuery(requestTarget: String): Map<String, List<String>> {
            val rawQuery = runCatching { URI("http://localhost$requestTarget").rawQuery }.getOrNull()
                ?: requestTarget.substringAfter('?', missingDelimiterValue = "")
            if (rawQuery.isBlank()) return emptyMap()
            val map = linkedMapOf<String, MutableList<String>>()
            for (pair in rawQuery.split('&')) {
                if (pair.isBlank()) continue
                val key = URLDecoder.decode(pair.substringBefore('='), StandardCharsets.UTF_8.name())
                val value = if ('=' in pair) {
                    URLDecoder.decode(pair.substringAfter('='), StandardCharsets.UTF_8.name())
                } else {
                    ""
                }
                map.getOrPut(key) { mutableListOf() }.add(value)
            }
            return map
        }

        fun parseSessionCookie(setCookieHeaders: List<String>): DashboardSessionResult? {
            for (header in setCookieHeaders) {
                val parts = header.split(';').map { it.trim() }
                val first = parts.firstOrNull() ?: continue
                if (first.startsWith("$SESSION_COOKIE_NAME=")) {
                    val value = first.removePrefix("$SESSION_COOKIE_NAME=").trim()
                    if (value.isBlank()) continue
                    val maxAge = parts.drop(1)
                        .firstOrNull { it.startsWith("Max-Age=", ignoreCase = true) }
                        ?.substringAfter('=')
                        ?.trim()
                        ?.toLongOrNull()
                    return DashboardSessionResult(pasetoToken = value, maxAgeSeconds = maxAge)
                }
            }
            return null
        }
    }
}
