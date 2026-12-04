package com.kora.mobile.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.MenuItem

/** The pages a search can open: every Menu row, once, in the Menu's order. Record search arrives with package 7. */
internal fun searchablePages(model: FrameModel): List<MenuItem> =
    model.menu.flatMap { it.items }.distinctBy { it.route }

/** The pages whose label contains [query], ignoring case; all of them for a blank query. */
internal fun matchingPages(
    pages: List<MenuItem>,
    query: String,
): List<MenuItem> {
    val needle = query.trim()
    return if (needle.isEmpty()) pages else pages.filter { it.label.contains(needle, ignoreCase = true) }
}

/**
 * Search over the pages of the workspace: a Material search bar, then the pages whose name matches. [onOpen]
 * receives the page route; [onBack] leaves the search.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchPage(
    model: FrameModel,
    onOpen: (route: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    val results = matchingPages(searchablePages(model), query)
    SearchBar(
        inputField = {
            SearchBarDefaults.InputField(
                query = query,
                onQueryChange = { query = it },
                onSearch = {},
                expanded = true,
                onExpandedChange = {},
                placeholder = { Text(stringResource(R.string.shell_search_placeholder), style = ZanaTheme.type.body) },
                leadingIcon = {
                    ZanaIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.top_bar_back),
                        onClick = onBack,
                    )
                },
                colors =
                    SearchBarDefaults.inputFieldColors(
                        focusedTextColor = colors.ink,
                        unfocusedTextColor = colors.ink,
                        focusedPlaceholderColor = colors.ink3,
                        unfocusedPlaceholderColor = colors.ink3,
                    ),
            )
        },
        expanded = true,
        onExpandedChange = {},
        modifier = modifier,
        colors = SearchBarDefaults.colors(containerColor = colors.paper, dividerColor = colors.line),
    ) {
        if (results.isEmpty()) {
            Text(
                text = stringResource(R.string.shell_search_empty),
                style = ZanaTheme.type.body,
                color = colors.ink3,
                modifier = Modifier.padding(ZanaSpace.l),
            )
        } else {
            LazyColumn(modifier = Modifier.background(colors.paper)) {
                items(results, key = { it.route }) { page -> SearchRow(page, onOpen) }
            }
        }
    }
}

@Composable
private fun SearchRow(
    page: MenuItem,
    onOpen: (String) -> Unit,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ZanaSize.touch)
                .clickable(role = Role.Button, onClick = { onOpen(page.route) })
                .padding(horizontal = ZanaSpace.l),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Icon(
            imageVector = EngineIcons.symbol(page.icon),
            contentDescription = null,
            tint = colors.ink2,
            modifier = Modifier.size(ZanaSize.icon),
        )
        Text(
            text = page.label,
            style = ZanaTheme.type.bodyStrong,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
