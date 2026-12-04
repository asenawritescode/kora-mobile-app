package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money

/**
 * Done screen after a cash sale: "Paid. Give <change> change." as the board words it, the paid total, the sale
 * number and the one next step, "New sale".
 */
@Composable
fun SaleDone(
    saleNumber: String,
    total: Money,
    change: Money,
    currency: Currency,
    onNewSale: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(ZanaSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Text(stringResource(R.string.till_done_title, change.format(currency)), style = ZanaTheme.type.title)
        Text(total.format(currency), style = ZanaTheme.type.title.tabular())
        Text(stringResource(R.string.till_done_sale_number, saleNumber), style = ZanaTheme.type.body)
        ZanaButton(
            label = stringResource(R.string.till_done_new_sale),
            onClick = onNewSale,
            fullWidth = true,
        )
    }
}
