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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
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
import com.kora.mobile.design.components.ZanaChip
import com.kora.mobile.design.components.ZanaFieldInput
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.zanaInputFocus

private const val TILE_COLUMNS = 3

/**
 * The item finder of the till: a search field with a camera button, a row of filter chips (All, Favourites,
 * Recent, then one per category) and the items under them. Typing replaces the grid with results, found
 * within the chosen chip. All state comes in as [state]; nothing is loaded here. [contentPadding] leaves room
 * for whatever sits over the bottom of the list.
 */
@Composable
fun Finder(
    state: FinderState,
    actions: FinderActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    Column(modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = ZanaSpace.m, vertical = ZanaSpace.s)) {
            SearchRow(state, actions)
        }
        FilterRow(state, actions)
        if (state.searching) {
            SearchBody(state, actions, contentPadding)
        } else {
            ShelfBody(state, actions, contentPadding)
        }
    }
}

@Composable
private fun FilterRow(
    state: FinderState,
    actions: FinderActions,
) {
    @Composable
    fun Chip(
        filter: FinderFilter,
        label: String,
    ) = ZanaChip(label, selected = state.filter == filter, onClick = { actions.onFilterChange(filter) })
    LazyRow(
        contentPadding = PaddingValues(horizontal = ZanaSpace.m),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
    ) {
        item(key = FinderFilter.All.key) { Chip(FinderFilter.All, stringResource(R.string.finder_filter_all)) }
        if (state.favourites.isNotEmpty()) {
            item(key = FinderFilter.Favourites.key) {
                Chip(FinderFilter.Favourites, stringResource(R.string.finder_filter_favourites))
            }
        }
        if (state.recent.isNotEmpty()) {
            item(key = FinderFilter.Recent.key) {
                Chip(FinderFilter.Recent, stringResource(R.string.finder_filter_recent))
            }
        }
        items(state.categories, key = { FinderFilter.Category(it.id).key }) { category ->
            Chip(FinderFilter.Category(category.id), category.name)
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
private fun ShelfBody(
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
        items(state.shelf, key = { it.key }) { item ->
            ItemTile(item, state.currency, onAdd = { actions.onAdd(item, 1) })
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
