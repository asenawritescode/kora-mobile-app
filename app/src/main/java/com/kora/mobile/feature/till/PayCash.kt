package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaMoneyField
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.CashBalance
import com.kora.mobile.domain.till.cashBalance

/**
 * Cash payment panel that replaces the cart lines inside the sale sheet. The total, the cash given
 * (typed by the cashier) and the change or the shortfall. "Take cash" is enabled only when the cash
 * covers the total. Stateless: the caller holds [cashGiven] and records the sale on [onTakeCash].
 */
@Composable
fun PayCash(
    total: Money,
    currency: Currency,
    cashGiven: String,
    onCashGivenChange: (String) -> Unit,
    onTakeCash: () -> Unit,
    modifier: Modifier = Modifier,
    problem: SaleProblem? = null,
) {
    val balance = currency.minorUnits(cashGiven)?.let { cashBalance(total, it) }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.till_pay_total), style = ZanaTheme.type.bodyStrong)
            Text(total.format(currency), style = ZanaTheme.type.bodyStrong.tabular())
        }
        ZanaMoneyField(
            value = cashGiven,
            onValueChange = onCashGivenChange,
            label = stringResource(R.string.till_pay_cash_given),
            currency = currency,
            marker = ZanaFieldMarker.Required,
        )
        when (balance) {
            null -> Unit
            is CashBalance.Change ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.till_pay_change), style = ZanaTheme.type.title)
                    Text(
                        balance.amount.format(currency),
                        style = ZanaTheme.type.title.tabular(),
                    )
                }
            is CashBalance.Short ->
                ZanaAlert(
                    title = stringResource(R.string.till_pay_short_title),
                    message = stringResource(R.string.till_pay_short_message, balance.amount.format(currency)),
                    tone = ZanaAlertTone.Warning,
                )
        }
        // Right above the button, so the cashier sees why the sale was not saved without scrolling.
        problem?.let { ProblemAlert(it) }
        ZanaButton(
            label = stringResource(R.string.till_pay_take_cash),
            onClick = onTakeCash,
            fullWidth = true,
            enabled = balance is CashBalance.Change,
        )
    }
}

/**
 * The amount typed in a money field as minor units, or null when it is empty or not a number. Digits
 * after the point are padded to [Currency.decimals]; more digits than that are refused.
 */
internal fun Currency.minorUnits(amount: String): Money? {
    val point = amount.indexOf('.')
    val whole = if (point < 0) amount else amount.substring(0, point)
    val fraction = if (point < 0) "" else amount.substring(point + 1)
    val digits = whole + fraction.padEnd(decimals, '0')
    val valid = (whole + fraction).isNotEmpty() && fraction.length <= decimals && digits.all { it in '0'..'9' }
    return if (valid) digits.toLongOrNull()?.let { Money(it) } else null
}
