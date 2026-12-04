package com.kora.mobile.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import kotlinx.coroutines.withTimeoutOrNull

/** What happened to a toast: the person tapped its action, or it went away. */
enum class ZanaToastResult {
    ActionPerformed,
    Dismissed,
}

/**
 * Holds the one toast on screen. Showing a toast replaces the current one, so there is never more than one.
 *
 * A toast lasts 3.2 s, or 6 s when it has an action such as Undo. Place [ZanaSnackbarHost] with this state
 * in the `snackbarHost` slot of the screen's `Scaffold`, which keeps it bottom centre above the navigation bar.
 */
@Stable
class ZanaSnackbarState(
    val hostState: SnackbarHostState = SnackbarHostState(),
) {
    /**
     * Shows [message] with an optional [actionLabel] and suspends until the person acts or it times out.
     * Past tense and specific: "S-0429 moved to Paid."
     */
    suspend fun show(
        message: String,
        actionLabel: String? = null,
    ): ZanaToastResult {
        hostState.currentSnackbarData?.dismiss()
        val millis = if (actionLabel == null) SHORT_MILLIS else UNDO_MILLIS
        val result =
            withTimeoutOrNull(millis) {
                hostState.showSnackbar(
                    message = message,
                    actionLabel = actionLabel,
                    duration = SnackbarDuration.Indefinite,
                )
            }
        return if (result == SnackbarResult.ActionPerformed) {
            ZanaToastResult.ActionPerformed
        } else {
            ZanaToastResult.Dismissed
        }
    }

    companion object {
        /** Lifetime of a toast without an action. */
        const val SHORT_MILLIS = 3_200L

        /** Lifetime of a toast with an action. */
        const val UNDO_MILLIS = 6_000L
    }
}

/** Host for [ZanaSnackbarState]; use it as the `snackbarHost` of a `Scaffold`. */
@Composable
fun ZanaSnackbarHost(
    state: ZanaSnackbarState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(hostState = state.hostState, modifier = modifier) { data -> ZanaSnackbar(data) }
}

/** One toast: ink bar, paper text, and an optional action (Undo) with a 48 dp touch target. */
@Composable
fun ZanaSnackbar(
    data: SnackbarData,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val actionLabel = data.visuals.actionLabel
    Snackbar(
        modifier = modifier.padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m),
        action =
            actionLabel?.let {
                {
                    Box(
                        modifier =
                            Modifier
                                .defaultMinSize(minWidth = ZanaSize.touch, minHeight = ZanaSize.touch)
                                .clickable(role = Role.Button, onClick = data::performAction),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .height(ZanaSize.toastAction)
                                    .background(colors.paper35, RoundedCornerShape(ZanaRadius.sm))
                                    .padding(horizontal = ZanaSpace.compact),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = it, style = ZanaTheme.type.smallBold, color = colors.paper)
                        }
                    }
                }
            },
        shape = RoundedCornerShape(ZanaRadius.snug),
        containerColor = colors.ink,
        contentColor = colors.paper,
    ) {
        Text(text = data.visuals.message, style = ZanaTheme.type.compact)
    }
}
