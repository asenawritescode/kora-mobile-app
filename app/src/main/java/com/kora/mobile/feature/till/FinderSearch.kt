package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaBadge
import com.kora.mobile.design.components.ZanaBadgeTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaChip
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.note

@Composable
internal fun SearchBody(
    state: FinderState,
    actions: FinderActions,
    padding: PaddingValues,
) {
    val results = state.results
    Column {
        SummaryRow(state, actions)
        if (results.items.isEmpty()) {
            NoResults(state.query.trim(), results.suggestion, actions, Modifier.padding(padding))
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = bodyPadding(padding),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs / 2),
        ) {
            itemsIndexed(results.items, key = { _, row -> row.key }) { index, item ->
                val look =
                    RowLook(
                        active = index == results.activeIndex,
                        quantity = state.addQuantity,
                        highlight = results.highlight,
                    )
                ItemRow(item, state.currency, look, onAdd = { actions.onAdd(item, state.addQuantity) })
            }
            if (results.more > 0) {
                item {
                    ZanaButton(
                        label = stringResource(R.string.finder_show_more, results.more, results.total),
                        onClick = actions.onShowMore,
                        variant = ZanaButtonVariant.Secondary,
                        fullWidth = true,
                        modifier = Modifier.padding(top = ZanaSpace.s),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(
    state: FinderState,
    actions: FinderActions,
) {
    val results = state.results
    val found = results.items.isNotEmpty()
    val summary =
        when {
            !found -> ""
            results.byCode -> pluralStringResource(R.plurals.finder_matches_code, results.total, results.total)
            else -> pluralStringResource(R.plurals.finder_matches, results.total, results.total)
        }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ZanaSpace.m),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = summary,
            style = ZanaTheme.type.note(),
            color = ZanaTheme.colors.ink3,
            modifier = Modifier.weight(1f),
        )
        if (found && state.addQuantity > 1) {
            ZanaBadge(text = stringResource(R.string.finder_adds, state.addQuantity), tone = ZanaBadgeTone.Info)
        }
        ZanaChip(
            label = stringResource(R.string.finder_in_stock_only),
            selected = state.inStockOnly,
            onClick = actions.onToggleInStock,
        )
    }
}

@Composable
private fun NoResults(
    query: String,
    suggestion: String?,
    actions: FinderActions,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = ZanaSpace.m, vertical = ZanaSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.compact),
    ) {
        Text(
            text = stringResource(R.string.finder_none_title, query),
            style = ZanaTheme.type.subheading,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Text(
            text =
                if (suggestion != null) {
                    stringResource(R.string.finder_none_suggestion, suggestion)
                } else {
                    stringResource(R.string.finder_none_check)
                },
            style = ZanaTheme.type.small,
            color = colors.ink3,
            textAlign = TextAlign.Center,
        )
        if (suggestion != null) {
            ZanaButton(
                label = stringResource(R.string.finder_none_search_suggestion, suggestion),
                onClick = { actions.onUseSuggestion(suggestion) },
            )
        }
    }
}
