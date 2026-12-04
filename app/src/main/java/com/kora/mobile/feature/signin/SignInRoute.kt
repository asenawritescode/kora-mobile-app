package com.kora.mobile.feature.signin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.BuildConfig
import com.kora.mobile.data.SessionState
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.di.factoryOf
import kotlinx.coroutines.flow.StateFlow

/** Sign-in destination: wires the view model to the session and the links to the browser. */
@Composable
fun SignInRoute(modifier: Modifier = Modifier) {
    val session = LocalAppContainer.current.session
    val viewModel: SignInViewModel =
        viewModel(
            factory =
                factoryOf {
                    SignInViewModel(
                        object : SigningIn {
                            override val state: StateFlow<SessionState> = session.state

                            override suspend fun signIn(
                                email: String,
                                password: String,
                            ) = session.signIn(email, password)

                            override suspend fun requestCode(email: String) = session.requestCode(email)

                            override suspend fun signInWithCode(
                                email: String,
                                code: String,
                            ) = session.signInWithCode(email, code)
                        },
                    )
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val links = remember { SignInLinks.of(BuildConfig.CLOUD_BASE_URL) }
    val actions =
        remember(viewModel, uri, links) {
            SignInActions(
                onEmailChange = viewModel::onEmailChange,
                onPasswordChange = viewModel::onPasswordChange,
                onTogglePassword = viewModel::onTogglePassword,
                onContinue = viewModel::onContinue,
                onChangeEmail = viewModel::onChangeEmail,
                onCodeChange = viewModel::onCodeChange,
                onSendCode = viewModel::onSendCode,
                onUsePassword = viewModel::onUsePassword,
                onForgotPassword = { uri.openUri(links.reset) },
                onCreateWorkspace = links.create?.let { url -> { uri.openUri(url) } },
                onPrivacy = links.privacy?.let { url -> { uri.openUri(url) } },
                onHelp = { uri.openUri(links.help) },
            )
        }
    SignInScreen(state = state, actions = actions, modifier = modifier)
}
