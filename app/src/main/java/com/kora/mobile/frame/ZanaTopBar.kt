package com.kora.mobile.frame

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaTheme

/**
 * Opens Ask Zana. The frame provides it when the Engine offers the assistant to this person; every [ZanaTopBar]
 * under it then shows the Ask Zana button first among its actions. Null (the default) shows none.
 */
val LocalAskZana = compositionLocalOf<(() -> Unit)?> { null }

/**
 * The top app bar of a signed-in page: [title] at page-title size on the paper colour, with a 1 dp line below.
 * [onBack] adds the Up button on a pushed page; [actions] are icon buttons from the design components.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZanaTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = ZanaTheme.colors
    Column(modifier = modifier) {
        TopAppBar(
            title = {
                Text(
                    text = title,
                    style = ZanaTheme.type.pageTitle,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            },
            navigationIcon = {
                if (onBack != null) {
                    ZanaIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.top_bar_back),
                        onClick = onBack,
                    )
                }
            },
            actions = {
                LocalAskZana.current?.let { open ->
                    ZanaIconButton(
                        icon = Icons.Outlined.AutoAwesome,
                        contentDescription = stringResource(R.string.ask_zana_open),
                        onClick = open,
                    )
                }
                actions()
            },
            colors =
                TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.paper,
                    titleContentColor = colors.ink,
                    navigationIconContentColor = colors.ink,
                    actionIconContentColor = colors.ink,
                ),
        )
        HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.line)
    }
}
