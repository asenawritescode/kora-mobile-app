package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaListTexts
import com.kora.mobile.design.components.ZanaMoneyField
import com.kora.mobile.design.components.ZanaOption
import com.kora.mobile.design.components.ZanaSelect
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency

/** When the last close happened, as the info box words it. */
sealed interface ClosedWhen {
    data class LastNight(
        val time: String,
    ) : ClosedWhen

    data class On(
        val date: String,
    ) : ClosedWhen

    data object Unknown : ClosedWhen
}

/**
 * The previous close of the counter: who ([cashierName] is null on Engines that send no name), when, and the
 * cash [left].
 */
data class LastClose(
    val cashierName: String?,
    val closedWhen: ClosedWhen,
    val left: String,
)

/** One counter the cashier may open, with the operation inputs its row fills. */
data class CounterOption(
    val id: String,
    val label: String,
    val input: Map<String, String>,
)

enum class OpenTillProblem { CannotOpen, Waiting }

/** Everything the open-till step shows. [clock] is the local date and time, already written out. */
data class OpenTillUiState(
    val currency: Currency,
    val clock: String,
    val cashierName: String? = null,
    val counters: List<CounterOption> = emptyList(),
    val counterId: String? = null,
    val lastClose: LastClose? = null,
    val amount: String = "",
    val busy: Boolean = false,
    val problem: OpenTillProblem? = null,
) {
    val counter: CounterOption? get() = counters.firstOrNull { it.id == counterId }

    /** A counter must be picked first when the cashier has some to pick from. */
    val canOpen: Boolean get() = counters.isEmpty() || counter != null
}

class OpenTillActions(
    val onCounter: (String) -> Unit,
    val onAmount: (String) -> Unit,
    val onOpen: () -> Unit,
    val onLeave: () -> Unit,
)

/** The one step shown while no till session is open: opening cash and one button. */
@Composable
fun OpenTill(
    state: OpenTillUiState,
    actions: OpenTillActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
    ) {
        Heading(state)
        state.lastClose?.let { LastCloseBox(it) }
        if (state.counters.size > 1) CounterSelect(state, actions.onCounter)
        FloatCard(state, actions.onAmount)
        Text(stringResource(R.string.till_open_cash_only), style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3)
        state.problem?.let { Problem(it) }
        ZanaButton(
            label = stringResource(R.string.till_open_button),
            onClick = actions.onOpen,
            fullWidth = true,
            busy = state.busy,
            busyLabel = stringResource(R.string.till_open_button_busy),
            enabled = state.canOpen,
        )
        ZanaButton(
            label = stringResource(R.string.till_open_back),
            onClick = actions.onLeave,
            variant = ZanaButtonVariant.Quiet,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun Heading(state: OpenTillUiState) {
    val separator = stringResource(R.string.till_open_subtitle_separator)
    val subtitle = listOfNotNull(state.counter?.label, state.cashierName, state.clock).joinToString(separator)
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        Text(
            text = stringResource(R.string.till_open_title),
            style = ZanaTheme.type.pageTitle,
            color = ZanaTheme.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        Text(subtitle, style = ZanaTheme.type.compact, color = ZanaTheme.colors.ink2)
    }
}

@Composable
private fun LastCloseBox(close: LastClose) {
    val colors = ZanaTheme.colors
    val who = close.cashierName ?: stringResource(R.string.till_open_last_cashier)
    val start =
        when (val whenClosed = close.closedWhen) {
            is ClosedWhen.LastNight -> stringResource(R.string.till_open_closed_night, who, whenClosed.time)
            is ClosedWhen.On -> stringResource(R.string.till_open_closed_on, who, whenClosed.date)
            ClosedWhen.Unknown -> stringResource(R.string.till_open_closed_unknown, who)
        }
    val suffix = stringResource(R.string.till_open_left_suffix)
    val text =
        buildAnnotatedString {
            append(start)
            withStyle(SpanStyle(fontWeight = ZanaTheme.type.compactStrong.fontWeight)) { append(close.left) }
            append(suffix)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.infoTint, RoundedCornerShape(ZanaRadius.lg))
                .padding(horizontal = ZanaSpace.comfy, vertical = ZanaSpace.m),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.compact),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = colors.infoInk,
            modifier = Modifier.size(ZanaSize.icon),
        )
        Text(text, style = ZanaTheme.type.compact, color = colors.infoInk)
    }
}

@Composable
private fun CounterSelect(
    state: OpenTillUiState,
    onPick: (String) -> Unit,
) {
    ZanaSelect(
        options = state.counters.map { ZanaOption(it.id, it.label) },
        selectedId = state.counterId,
        onSelect = onPick,
        label = stringResource(R.string.till_open_counter_label),
        listTexts =
            ZanaListTexts(
                closeLabel = stringResource(R.string.till_open_counter_close),
                searchLabel = stringResource(R.string.till_open_counter_search),
                noMatch = stringResource(R.string.till_open_counter_none),
            ),
    )
}

@Composable
private fun FloatCard(
    state: OpenTillUiState,
    onAmount: (String) -> Unit,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.card)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.paper, shape)
                .border(ZanaBorder.hairline, colors.line, shape)
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Text(stringResource(R.string.till_open_card_title), style = ZanaTheme.type.subheading, color = colors.ink)
        ZanaMoneyField(
            value = state.amount,
            onValueChange = onAmount,
            label = stringResource(R.string.till_open_amount_label),
            currency = state.currency,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Problem(problem: OpenTillProblem) {
    val waiting = problem == OpenTillProblem.Waiting
    ZanaAlert(
        title = stringResource(if (waiting) R.string.till_open_waiting_title else R.string.till_open_error_title),
        message = stringResource(if (waiting) R.string.till_open_waiting_text else R.string.till_open_error_text),
        tone = if (waiting) ZanaAlertTone.Warning else ZanaAlertTone.Danger,
        announce = true,
    )
}
