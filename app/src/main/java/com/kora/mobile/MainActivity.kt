package com.kora.mobile

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kora.mobile.data.SessionState
import com.kora.mobile.design.theme.ZanaDarkColors
import com.kora.mobile.design.theme.ZanaLightColors
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.di.AppContainer
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.frame.AppFrame
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as KoraApplication
        val container = app.container
        // The signed-in person comes back before the first frame, so the start page is picked once.
        container.session.restore()
        // The chosen theme is read once up front so a dark phone does not flash light on launch.
        val firstTheme = runBlocking { container.preferences.themeMode.first() }
        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                val mode by container.preferences.themeMode.collectAsStateWithLifecycle(firstTheme)
                val dark = mode.isDark()
                SystemBarsEffect(dark)
                ActiveScopeEffect(app, container)
                ZanaTheme(dark = dark) { AppFrame() }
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

    /** Tells the application which workspace is open, so background sync only runs for it. */
    @Composable
    private fun ActiveScopeEffect(
        app: KoraApplication,
        container: AppContainer,
    ) {
        val session by container.session.state.collectAsStateWithLifecycle()
        LaunchedEffect(session) { (session as? SessionState.SignedIn)?.let { app.activateScope(it.scope) } }
    }
}
