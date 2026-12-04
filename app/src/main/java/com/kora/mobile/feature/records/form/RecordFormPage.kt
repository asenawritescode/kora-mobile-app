package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kora.mobile.data.SessionState
import com.kora.mobile.design.components.ZanaSnackbarHost
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.domain.Currency

/**
 * The create ([name] null) or edit page of record type [type] for the signed-in workspace, with the app's link,
 * table and image controls wired. [onSaved] gets the saved record's name; [onClose] leaves. Draws nothing while
 * no one is signed in.
 */
@Composable
fun RecordFormPage(
    type: String,
    name: String?,
    onSaved: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val scope = (session as? SessionState.SignedIn)?.scope ?: return
    val online by container.connectivity.online.collectAsStateWithLifecycle(true)
    var currency by remember { mutableStateOf(Currency.PLAIN) }
    LaunchedEffect(scope) { currency = container.currency.currency(scope) ?: Currency.PLAIN }
    val services =
        remember(scope, container) {
            val links = RepositoryLinkSource(container.records, container.userDirectory, scope)
            FormServices(container.records, links, container.connectivity.online)
        }
    val toasts = remember { ZanaSnackbarState() }
    val slots =
        FieldSlots(
            table = { args -> TableSlot(args, toasts, currency) },
            image = { args -> ImageSlot(args, scope, container.uploads, online) },
        )
    Box(modifier.fillMaxSize()) {
        RecordFormRoute(
            target = FormTarget(scope, type, name),
            services = services,
            onSaved = onSaved,
            onClose = onClose,
            slots = slots,
            currency = currency,
        )
        ZanaSnackbarHost(
            state = toasts,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = ZanaSize.touch + ZanaSpace.xl),
        )
    }
}

/** The form's slot for a Table field: the child rows editor, or the "finish on a computer" row without a child type. */
@Composable
private fun TableSlot(
    args: FieldSlotArgs,
    toasts: ZanaSnackbarState,
    currency: Currency,
) {
    val child = args.extras.childType
    val editor = args.extras.rowEditor
    if (child == null || editor == null) {
        FinishOnComputerRow(args.field.label)
        return
    }
    @Suppress("UNCHECKED_CAST")
    val rows = (args.value as? List<ChildRow>).orEmpty()
    ChildRows(
        tableField = args.field,
        childType = child,
        rows = rows,
        onRowsChange = { args.onChange(it) },
        editor = editor,
        toasts = toasts,
        problem = args.look.problem,
        enabled = args.look.enabled,
        currency = currency,
    )
}
