package com.example

import android.content.Context
import coil.ImageLoader
import com.example.core.network.BackendEnvironment
import com.example.core.network.NetworkClients
import com.example.core.network.PolyfrostApiService
import com.example.core.network.SupportSseClient
import com.example.core.session.AuthStateMachine
import com.example.core.session.KeystoreVault
import com.example.core.session.PreferencesStore
import com.example.data.support.SupportRepository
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

    lateinit var auth: AuthStateMachine
        private set

    val networkClients: NetworkClients = NetworkClients(
        activeEnvironment = { if (::auth.isInitialized) auth.currentEnvironment() else BackendEnvironment.PRODUCTION },
        bearerTokenProvider = { if (::auth.isInitialized) auth.currentCredentials() else (null to com.example.core.model.SessionEpoch(0L)) },
    )

    lateinit var repository: SupportRepository
        private set

    val imageLoader: ImageLoader = networkClients.createAuthorizedImageLoader(appContext)

    val sseClient: SupportSseClient = SupportSseClient(
        sseClient = networkClients.sseClient,
        urlProvider = { "${auth.currentEnvironment().baseUrl}v1/admin/support/events" },
    )

    val microsoftAuth: com.example.core.session.MicrosoftAuthClient =
        com.example.core.session.MicrosoftAuthClient(networkClients.publicClient)

    init {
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
