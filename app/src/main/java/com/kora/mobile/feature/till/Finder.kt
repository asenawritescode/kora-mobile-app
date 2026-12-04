package com.kora.mobile.feature.till

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import com.kora.mobile.R
import com.kora.mobile.design.components.FieldDecoration
import com.kora.mobile.design.components.FieldMode
import com.kora.mobile.design.components.ZanaFieldInput
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.components.ZanaSegmented
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.note
import com.kora.mobile.design.theme.zanaInputFocus

private const val TILE_COLUMNS = 3

/**
 * The item finder of the till: a search field with a camera button, Favourites / Recent / Categories, and the
 * list under them. Typing replaces the tabs' body with results. All state comes in as [state]; nothing is
 * loaded here. [contentPadding] leaves room for whatever sits over the bottom of the list.
 */
@Composable
fun Finder(
    state: FinderState,
    actions: FinderActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    Column(modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = ZanaSpace.m, vertical = ZanaSpace.s),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        ) {
            SearchRow(state, actions)
            if (!state.searching) {
                ZanaSegmented(
                    options =
                        listOf(
                            stringResource(R.string.finder_tab_favourites),
                            stringResource(R.string.finder_tab_recent),
                            stringResource(R.string.finder_tab_categories),
                        ),
                    selectedIndex = state.tab.ordinal,
                    onSelect = { actions.onTabChange(FinderTab.entries[it]) },
                )
            }
        }
        when {
            state.searching -> SearchBody(state, actions, contentPadding)
            state.tab == FinderTab.Favourites -> FavouritesBody(state, actions, contentPadding)
            state.tab == FinderTab.Recent ->
                RowsBody(state.recent, state, actions, RowLook(stock = StockPlacement.None), contentPadding)
            state.openCategory == null -> CategoriesBody(state, actions, contentPadding)
            else -> CategoryItemsBody(state, actions, contentPadding)
        }
    }
}

@Composable
private fun SearchRow(
    state: FinderState,
    actions: FinderActions,
) {
    val colors = ZanaTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val label = stringResource(R.string.finder_search_label)
    Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).zanaInputFocus(focused = focused, radius = ZanaRadius.md)) {
            ZanaFieldInput(
                value = state.query,
                onValueChange = actions.onQueryChange,
                decoration =
                    FieldDecoration(
                        placeholder = stringResource(R.string.finder_search_hint),
                        leadingIcon = { SearchGlyph() },
                        trailingIcon = if (state.searching) ({ ClearButton { actions.onQueryChange("") } }) else null,
                    ),
                mode = FieldMode(singleLine = true, minLines = 1, maxLines = 1, enabled = true, readOnly = false),
                isError = false,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addActive(state, actions) }),
                visualTransformation = VisualTransformation.None,
                textStyle = ZanaTheme.type.input,
                interactionSource = interaction,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = ZanaSize.touch)
                        .semantics { contentDescription = label },
            )
        }
        if (state.scanAvailable) {
            ZanaIconButton(
                icon = Icons.Outlined.CameraAlt,
                contentDescription = stringResource(R.string.finder_scan),
                onClick = actions.onScan,
                modifier = Modifier.border(cameraBorder(colors.line2), RoundedCornerShape(ZanaRadius.md)),
            )
        }
    }
}

private fun cameraBorder(color: Color) = BorderStroke(ZanaBorder.hairline, color)

private fun addActive(
    state: FinderState,
    actions: FinderActions,
) {
    state.results.active?.let { actions.onAdd(it, state.addQuantity) }
}

@Composable
private fun ClearButton(onClick: () -> Unit) {
    ZanaIconButton(
        icon = Icons.Outlined.Close,
        contentDescription = stringResource(R.string.finder_clear),
        onClick = onClick,
    )
}

@Composable
private fun SearchGlyph() =
    Icon(imageVector = Icons.Outlined.Search, contentDescription = null, tint = ZanaTheme.colors.ink2)

@Composable
private fun FavouritesBody(
    state: FinderState,
    actions: FinderActions,
    padding: PaddingValues,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(TILE_COLUMNS),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = bodyPadding(padding),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        items(state.favourites, key = { it.key }) { item ->
            ItemTile(item, state.currency, onAdd = { actions.onAdd(item, 1) })
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = stringResource(R.string.finder_favourites_note, state.favourites.size),
                style = ZanaTheme.type.note(),
                color = ZanaTheme.colors.ink3,
                modifier = Modifier.padding(horizontal = ZanaSpace.xs),
            )
        }
    }
}

@Composable
internal fun RowsBody(
    rows: List<FinderItem>,
    state: FinderState,
    actions: FinderActions,
    look: RowLook,
    padding: PaddingValues,
    header: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = bodyPadding(padding),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs / 2),
    ) {
        header?.let { item { it() } }
        items(rows, key = { it.key }) { item ->
            ItemRow(item, state.currency, look, onAdd = { actions.onAdd(item, 1) })
        }
    }
}

@Composable
internal fun bodyPadding(extra: PaddingValues): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = ZanaSpace.m + extra.calculateLeftPadding(direction),
        top = ZanaSpace.s + extra.calculateTopPadding(),
        end = ZanaSpace.m + extra.calculateRightPadding(direction),
        bottom = ZanaSpace.s + extra.calculateBottomPadding(),
    )
}
