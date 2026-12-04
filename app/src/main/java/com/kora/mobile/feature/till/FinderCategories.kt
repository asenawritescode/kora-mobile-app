package com.kora.mobile.feature.till

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.kora.mobile.R
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaItemSize
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.note

private const val CATEGORY_COLUMNS = 2

@Composable
internal fun CategoriesBody(
    state: FinderState,
    actions: FinderActions,
    padding: PaddingValues,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(CATEGORY_COLUMNS),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = bodyPadding(padding),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { Breadcrumb(null, actions) }
        items(state.categories, key = { it.id }) { category ->
            CategoryCard(category, onClick = { actions.onOpenCategory(category) })
        }
    }
}

@Composable
private fun CategoryCard(
    category: FinderCategory,
    onClick: () -> Unit,
) {
    val colors = ZanaTheme.colors
    val count = stringResource(R.string.finder_category_count, category.count)
    val line = category.alias?.let { stringResource(R.string.finder_join, count, it) } ?: count
    Surface(
        onClick = onClick,
        modifier = Modifier.defaultMinSize(minHeight = ZanaItemSize.categoryMin),
        shape = RoundedCornerShape(ZanaRadius.lg),
        color = colors.paper,
        border = BorderStroke(ZanaBorder.hairline, colors.line),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ZanaSpace.m, vertical = ZanaSpace.compact),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs / 2),
        ) {
            Text(
                text = category.name,
                style = ZanaTheme.type.bodyStrong.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
            )
            Text(text = line, style = ZanaTheme.type.note(), color = colors.ink3)
        }
    }
}

@Composable
internal fun CategoryItemsBody(
    state: FinderState,
    actions: FinderActions,
    padding: PaddingValues,
) {
    val open = state.openCategory ?: return
    RowsBody(
        rows = state.categoryItems,
        state = state,
        actions = actions,
        look = RowLook(stock = StockPlacement.InDetail),
        padding = padding,
        header = { Breadcrumb(open, actions) },
    )
}

/** "All", then the open category and how many it holds. "All" goes back to the list of categories. */
@Composable
private fun Breadcrumb(
    open: FinderCategory?,
    actions: FinderActions,
) {
    val colors = ZanaTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        Box(
            modifier =
                Modifier
                    .defaultMinSize(minHeight = ZanaSize.touch, minWidth = ZanaSize.touch)
                    .clickable(role = Role.Button, onClick = actions.onAllCategories)
                    .padding(horizontal = ZanaSpace.xs),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = stringResource(R.string.finder_all),
                style = ZanaTheme.type.small,
                color = colors.ink2,
                textDecoration = TextDecoration.Underline,
            )
        }
        if (open != null) {
            Text(
                text = stringResource(R.string.finder_all_separator),
                style = ZanaTheme.type.small,
                color = colors.ink3,
            )
            Text(text = open.name, style = ZanaTheme.type.smallBold, color = colors.ink)
            Text(
                text = stringResource(R.string.finder_category_summary, open.count),
                style = ZanaTheme.type.small,
                color = colors.ink3,
            )
        }
    }
}
