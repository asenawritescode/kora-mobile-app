@file:Suppress("MatchingDeclarationName")

package com.kora.mobile.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAvatar
import com.kora.mobile.design.components.ZanaAvatarSize
import com.kora.mobile.design.components.ZanaBadge
import com.kora.mobile.design.components.ZanaBadgeTone
import com.kora.mobile.design.components.ZanaSegmented
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaRow
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaThemeMode
import com.kora.mobile.design.theme.row
import com.kora.mobile.design.theme.zanaKeyFocus

/** Who is signed in and which theme they chose. [role] is empty when the Engine names no role. */
data class ProfileUiState(
    val name: String,
    val email: String,
    val role: String,
    val themeMode: ZanaThemeMode,
)

/** The theme choices in the order of the segmented control. */
internal val ProfileThemeOrder: List<ZanaThemeMode> =
    listOf(ZanaThemeMode.System, ZanaThemeMode.Light, ZanaThemeMode.Dark)

/**
 * Profile and device preferences: who is signed in, the theme, help, and sign out (last, red).
 * Nothing here that does not work yet: language and biometric unlock join when they exist.
 */
@Composable
fun ProfilePage(
    state: ProfileUiState,
    onThemeSelect: (ZanaThemeMode) -> Unit,
    onHelp: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    Column(modifier = modifier.fillMaxWidth().background(colors.paper)) {
        ProfileHeader(state)
        HorizontalDivider(color = colors.line)
        ThemeRow(state.themeMode, onThemeSelect)
        HorizontalDivider(color = colors.line)
        ProfileRow(
            icon = Icons.AutoMirrored.Outlined.HelpOutline,
            label = stringResource(R.string.profile_help),
            ink = colors.ink,
            onClick = onHelp,
        )
        HorizontalDivider(color = colors.line)
        ProfileRow(
            icon = Icons.AutoMirrored.Outlined.Logout,
            label = stringResource(R.string.profile_sign_out),
            ink = colors.red,
            onClick = onSignOut,
        )
    }
}

@Composable
private fun ProfileHeader(state: ProfileUiState) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    Row(
        modifier = Modifier.fillMaxWidth().padding(ZanaSpace.l),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        ZanaAvatar(name = state.name, size = ZanaAvatarSize.XLarge)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.name,
                style = type.subheading,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = state.email,
                style = type.small,
                color = colors.ink3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.role.isNotBlank()) {
            ZanaBadge(text = state.role, tone = ZanaBadgeTone.Info)
        }
    }
}

@Composable
private fun ThemeRow(
    selected: ZanaThemeMode,
    onSelect: (ZanaThemeMode) -> Unit,
) {
    val labels =
        listOf(
            stringResource(R.string.profile_theme_system),
            stringResource(R.string.profile_theme_light),
            stringResource(R.string.profile_theme_dark),
        )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.l),
    ) {
        Text(text = stringResource(R.string.profile_theme), style = ZanaTheme.type.row, color = ZanaTheme.colors.ink2)
        ZanaSegmented(
            options = labels,
            selectedIndex = ProfileThemeOrder.indexOf(selected),
            onSelect = { onSelect(ProfileThemeOrder[it]) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ProfileRow(
    icon: ImageVector,
    label: String,
    ink: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .zanaKeyFocus(ZanaRadius.md)
                .heightIn(min = ZanaSize.touch)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = ZanaSpace.l),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaRow.gap),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = ink, modifier = Modifier.size(ZanaRow.icon))
        Text(text = label, style = ZanaTheme.type.row, color = ink)
    }
}

private val PreviewState =
    ProfileUiState(
        name = "Amina Wanjiru",
        email = "amXX@njeritraders.co.ke",
        role = "Owner",
        themeMode = ZanaThemeMode.System,
    )

@Preview(name = "light")
@Composable
private fun ProfilePageLightPreview() {
    ZanaTheme(dark = false) { ProfilePage(PreviewState, onThemeSelect = {}, onHelp = {}, onSignOut = {}) }
}

@Preview(name = "dark")
@Composable
private fun ProfilePageDarkPreview() {
    ZanaTheme(dark = true) { ProfilePage(PreviewState, onThemeSelect = {}, onHelp = {}, onSignOut = {}) }
}
