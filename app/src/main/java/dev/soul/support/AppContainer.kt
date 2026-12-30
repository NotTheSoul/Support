package dev.soul.support

import android.content.Context
import coil.ImageLoader
import dev.soul.support.core.network.BackendEnvironment
import dev.soul.support.core.network.NetworkClients
import dev.soul.support.core.network.PolyfrostApiService
import dev.soul.support.core.network.SupportSseClient
import dev.soul.support.core.debug.AppLogcatManager
import dev.soul.support.core.debug.DebugTelemetry
import dev.soul.support.core.debug.LogLevel
import dev.soul.support.core.session.AuthStateMachine
import dev.soul.support.core.session.KeystoreVault
import dev.soul.support.core.session.PreferencesStore
import dev.soul.support.data.support.SupportRepository
import java.util.concurrent.ConcurrentHashMap

/**
 * Manual application-scoped dependency container (zero Hilt/reflection overhead).
 * Wires strictly real backend transport with isolated HTTP clients and encrypted Keystore storage.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val preferencesStore = PreferencesStore(appContext)
    val vault = KeystoreVault(appContext)

    private val apiCache = ConcurrentHashMap<String, PolyfrostApiService>()

    val debugTelemetry = DebugTelemetry(appContext)

    lateinit var auth: AuthStateMachine
        private set

    val networkClients: NetworkClients = NetworkClients(
        activeEnvironment = { if (::auth.isInitialized) auth.currentEnvironment() else BackendEnvironment.PRODUCTION },
        bearerTokenProvider = { if (::auth.isInitialized) auth.currentCredentials() else (null to dev.soul.support.core.model.SessionEpoch(0L)) },
        onNetworkTelemetry = { method, path, durationMs, statusCode, isError ->
            debugTelemetry.recordNetworkCall(method, path, durationMs, isError)
            if (::logcatManager.isInitialized && (isError || statusCode >= 400)) {
                logcatManager.appendInternal(
                    if (statusCode >= 500 || statusCode < 0) LogLevel.ERROR else LogLevel.WARN,
                    "NetAPI",
                    "$method $path -> $statusCode (${durationMs}ms)",
                )
            }
        },
    )

    lateinit var logcatManager: AppLogcatManager
        private set

    lateinit var repository: SupportRepository
        private set

    val imageLoader: ImageLoader = networkClients.createAuthorizedImageLoader(appContext)
    val publicImageLoader: ImageLoader = networkClients.createPublicImageLoader(appContext)

    val sseClient: SupportSseClient = SupportSseClient(
        sseClient = networkClients.sseClient,
        urlProvider = { "${auth.currentEnvironment().baseUrl}v1/admin/support/events" },
    )

    val microsoftAuth: dev.soul.support.core.session.MicrosoftAuthClient =
        dev.soul.support.core.session.MicrosoftAuthClient(networkClients.publicClient)

    init {
        logcatManager = AppLogcatManager(appContext, networkClients.publicClient)
        auth = AuthStateMachine(
            vault = vault,
            microsoftAuth = microsoftAuth,
            apiProvider = ::apiFor,
            onSessionCleared = {
                if (::repository.isInitialized) {
                    repository.clearSessionCaches()
                }
            },
        )
        repository = SupportRepository(
            clients = networkClients,
            auth = auth,
            apiProvider = ::apiFor,
        )
    }

    fun apiFor(env: BackendEnvironment): PolyfrostApiService =
        apiCache.getOrPut(env.id) {
            networkClients.createRetrofit(env).create(PolyfrostApiService::class.java)
        }
}
