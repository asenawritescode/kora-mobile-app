package com.kora.mobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.app.AppStage
import com.kora.mobile.app.AppState
import com.kora.mobile.app.AppViewModel
import com.kora.mobile.design.theme.ZanaDarkColors
import com.kora.mobile.design.theme.ZanaLightColors
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaThemeMode
import com.kora.mobile.ui.screens.LoginScreen
import com.kora.mobile.ui.screens.ServerSetup
import com.kora.mobile.ui.screens.WorkspaceShell
import com.kora.mobile.ui.theme.KoraTheme

class MainActivity : ComponentActivity() {
    @Suppress("UNCHECKED_CAST")
    private val factory =
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(application) as T
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: AppViewModel = viewModel(factory = factory)
            LaunchedEffect(intent?.dataString) { vm.acceptMagicLink(intent?.data) }
            val state by vm.state.collectAsState()
            val dark = ZanaThemeMode.parse(state.themeMode).isDark()
            SystemBarsEffect(dark)
            ZanaTheme(dark = dark) {
                // Old screens still read the Kora palette until each is rebuilt on ZanaTheme.
                KoraTheme(
                    primaryColor = state.tenantBranding?.primaryColor ?: state.navigation?.branding?.primaryColor,
                    accentColor = state.tenantBranding?.accentColor,
                    mode = state.themeMode,
                ) {
                    KoraApp(state, vm)
                }
            }
        }
    }

    /** Draws behind the system bars and keeps their icons readable on the Zana surface colour. */
    @Composable
    private fun SystemBarsEffect(dark: Boolean) {
        DisposableEffect(dark) {
            val surface = (if (dark) ZanaDarkColors else ZanaLightColors).surface.toArgb()
            val style = if (dark) SystemBarStyle.dark(surface) else SystemBarStyle.light(surface, surface)
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            onDispose {}
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ViewModelProvider(this, factory)[AppViewModel::class.java].acceptMagicLink(intent.data)
    }
}

@Composable
internal fun KoraApp(
    state: AppState,
    vm: AppViewModel,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (state.stage) {
            AppStage.SERVER -> ServerSetup(state, onNext = vm::goToLogin, onConnect = vm::connect)
            AppStage.LOGIN ->
                LoginScreen(
                    state,
                    onBack = { vm.logout() },
                    onMagicLink = vm::requestMagicLink,
                    onChangeServer = { vm.logout() },
                )
            AppStage.WORKSPACE -> WorkspaceShell(state, vm)
        }
    }
}
