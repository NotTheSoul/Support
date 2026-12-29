package dev.soul.support

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.soul.support.ui.AppViewModel
import dev.soul.support.ui.navigation.PolyfrostSupportRoot
import dev.soul.support.ui.theme.PolyfrostSupportTheme

class MainActivity : ComponentActivity() {
    private val container by lazy { AppContainer(applicationContext) }
    private val viewModel: AppViewModel by viewModels { AppViewModel.factory(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleAppLinkIntent(intent)

        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> viewModel.onAppForeground()
                    Lifecycle.Event.ON_STOP -> viewModel.onAppBackground()
                    else -> Unit
                }
            },
        )

        setContent {
            val themeConfig by viewModel.themeConfig.collectAsStateWithLifecycle()
            PolyfrostSupportTheme(themeConfig = themeConfig) {
                PolyfrostSupportRoot(
                    viewModel = viewModel,
                    container = container,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAppLinkIntent(intent)
    }

    private fun handleAppLinkIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri -> viewModel.handleIncomingUri(uri) }
        }
    }
}
