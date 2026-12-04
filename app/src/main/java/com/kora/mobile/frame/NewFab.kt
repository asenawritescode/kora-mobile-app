package com.kora.mobile.frame

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.theme.ZanaTheme

/**
 * The New button: a floating action button with a paper plus. It is drawn only when [canCreate] is true,
 * which the page decides (a page that cannot create a record shows no button).
 */
@Composable
fun NewFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    canCreate: Boolean = true,
) {
    if (!canCreate) return
    val colors = ZanaTheme.colors
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = colors.action,
        contentColor = colors.paper,
    ) {
        Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.frame_new))
    }
}
