// Zana design tokens for Android.
//
// Source: Studio src/styles/index.css, the --ws-* custom properties (light block lines 77-115,
// dark block lines 153-189), which match DS-Tokens in the design export. DS-Native says this file
// is generated from tokens.json; that file is not in the export yet, so the values are written by
// hand here in the generated shape. Replace this file with generator output without changing names.
package com.kora.mobile.design.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Colour roles of the Zana theme. One field per `--ws-*` colour: `--ws-line-control` is `lineControl`.
 * The constructor mirrors the design token list, so it is long on purpose.
 */
@Suppress("LongParameterList")
@Immutable
class ZanaColors(
    val surface: Color,
    val paper: Color,
    val paper35: Color,
    val surface2: Color,
    val canvas: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val line: Color,
    val lineFaint: Color,
    val line2: Color,
    val lineStrong: Color,
    val lineControl: Color,
    val lineFrame: Color,
    val skeleton: Color,
    val skeletonHi: Color,
    val accent: Color,
    val onAccent: Color,
    val sel: Color,
    val focusRow: Color,
    val action: Color,
    val actionBusy: Color,
    val successInk: Color,
    val successTint: Color,
    val amberInk: Color,
    val amberTint: Color,
    val infoInk: Color,
    val infoTint: Color,
    val red: Color,
    val redInk: Color,
    val redTint: Color,
    val redWash: Color,
    val slate: Color,
    val slateTint: Color,
    val shade1: Color,
    val shade2: Color,
    val shade3: Color,
)

val ZanaLightColors =
    ZanaColors(
        surface = Color(0xFFFFFFFF),
        paper = Color(0xFFFFFFFF),
        paper35 = Color(0x59FFFFFF),
        surface2 = Color(0xFFF7F8FA),
        canvas = Color(0xFFF4F5F7),
        ink = Color(0xFF0F0F12),
        ink2 = Color(0xFF3A3A42),
        ink3 = Color(0xFF5C5C66),
        line = Color(0xFFE7E9ED),
        lineFaint = Color(0xFFF1F2F5),
        line2 = Color(0xFFDADDE3),
        lineStrong = Color(0xFFB9BDC6),
        lineControl = Color(0xFF84848C),
        lineFrame = Color(0xFFD5D8DE),
        skeleton = Color(0xFFF2F4F7),
        skeletonHi = Color(0xFFFFFFFF),
        accent = Color(0xFF6495ED),
        onAccent = Color(0xFF0F0F12),
        sel = Color(0xFFEEF3FD),
        focusRow = Color(0xFFF3F6FD),
        action = Color(0xFF0F0F12),
        actionBusy = Color(0xFF4A4A52),
        successInk = Color(0xFF1E6B3A),
        successTint = Color(0xFFE3F3E8),
        amberInk = Color(0xFF7A4A00),
        amberTint = Color(0xFFFDEFD3),
        infoInk = Color(0xFF2A4A8C),
        infoTint = Color(0xFFE6EDFC),
        red = Color(0xFFB42318),
        redInk = Color(0xFF8A1C12),
        redTint = Color(0xFFFDE7E4),
        redWash = Color(0xFFFFF4F2),
        slate = Color(0xFF45454F),
        slateTint = Color(0xFFF0F1F4),
        shade1 = Color(15, 15, 18, 15),
        shade2 = Color(15, 15, 18, 20),
        shade3 = Color(15, 15, 18, 31),
    )

val ZanaDarkColors =
    ZanaColors(
        surface = Color(0xFF0F0F12),
        paper = Color(0xFF18181D),
        paper35 = Color(0x4D0F0F12),
        surface2 = Color(0xFF141418),
        canvas = Color(0xFF0B0B0D),
        ink = Color(0xFFF4F4F0),
        ink2 = Color(0xFFCFCFC8),
        ink3 = Color(0xFFA4A49D),
        line = Color(0xFF2C2C33),
        lineFaint = Color(0xFF232329),
        line2 = Color(0xFF34343C),
        lineStrong = Color(0xFF4A4A53),
        lineControl = Color(0xFF7A7A84),
        lineFrame = Color(0xFF3A3A42),
        skeleton = Color(0xFF24242B),
        skeletonHi = Color(0xFF2E2E36),
        accent = Color(0xFF6495ED),
        onAccent = Color(0xFF0F0F12),
        sel = Color(0xFF1C2538),
        focusRow = Color(0xFF1A2030),
        action = Color(0xFFF4F4F0),
        actionBusy = Color(0xFFA4A49D),
        successInk = Color(0xFF8FD5A6),
        successTint = Color(0xFF17301F),
        amberInk = Color(0xFFF1C46E),
        amberTint = Color(0xFF3B2C12),
        infoInk = Color(0xFFA8C2F7),
        infoTint = Color(0xFF1F2B45),
        red = Color(0xFFFF8B7E),
        redInk = Color(0xFFFFB4AB),
        redTint = Color(0xFF45201C),
        redWash = Color(0xFF3A1B18),
        slate = Color(0xFFCFCFD6),
        slateTint = Color(0xFF26262D),
        shade1 = Color(0, 0, 0, 89),
        shade2 = Color(0, 0, 0, 102),
        shade3 = Color(0, 0, 0, 128),
    )

/** Current colour roles. Defaults to light; the theme provides the dark set when it is dark. */
val LocalZanaColors = staticCompositionLocalOf { ZanaLightColors }

/** Spacing scale in dp. */
object ZanaSpace {
    val xs: Dp = 4.dp
    val s: Dp = 8.dp
    val m: Dp = 12.dp
    val l: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp

    /** Board padding of banners and toasts (10 px vertical, 8 px around the undo pill). */
    val compact: Dp = 10.dp

    /** Board padding of banners and toasts (14 px horizontal). */
    val comfy: Dp = 14.dp
}

/** Corner radii in dp. `pill` is a radius larger than any control, so it reads as a full capsule. */
object ZanaRadius {
    val xs: Dp = 4.dp
    val sm: Dp = 6.dp
    val md: Dp = 8.dp
    val lg: Dp = 12.dp
    val xl: Dp = 16.dp

    /** Toast corner (board: 10 px). */
    val snug: Dp = 10.dp

    /** Card corner of the till boards (14 px). */
    val card: Dp = 14.dp
    val sheet: Dp = 28.dp
    val pill: Dp = 999.dp
}

/** Fixed control sizes in dp. Touch targets are never below 48 dp. */
object ZanaSize {
    val touch: Dp = 48.dp
    val mainAction: Dp = 48.dp
    val navigationBar: Dp = 64.dp

    /** Navigation bar tab icon (board: 22 px). */
    val navIcon: Dp = 22.dp

    /** Icon above the signed-out and session-ended text (board: 28 px). */
    val statusIcon: Dp = 28.dp

    /** Widest text column on the signed-out and session-ended pages (board: 380 px). */
    val textColumn: Dp = 380.dp

    /** Filter chip pill height (board: 32 px). */
    val chip: Dp = 32.dp

    /** Status badge height (board: 22 px). */
    val badge: Dp = 22.dp

    /** Coloured dot of a sync marker (board: 6 px). */
    val statusDot: Dp = 6.dp

    /** Leading icon of a button (board: 20 px). */
    val iconButton: Dp = 20.dp

    /** Undo pill inside a toast (board: 30 px high). */
    val toastAction: Dp = 30.dp

    /** Avatar diameters (board: 24, 32, 40 and 56 px). */
    val avatarSmall: Dp = 24.dp
    val avatarMedium: Dp = 32.dp
    val avatarLarge: Dp = 40.dp
    val avatarXLarge: Dp = 56.dp

    /** Standard icon of an alert, banner, or menu and profile row (board: 18 px). */
    val icon: Dp = 18.dp

    /** Header dropdown arrow in the Menu (board: 16 px). */
    val iconSmall: Dp = 16.dp
}

/** Border widths. The selected choice card uses a 1.5 dp ink border (board value, no snapping). */
object ZanaBorder {
    val hairline: Dp = 1.dp
    val selected: Dp = 1.5.dp
}

/** Motion durations in milliseconds and the shared easing curve. */
object ZanaMotion {
    const val PRESS_MILLIS = 100
    const val QUICK_MILLIS = 120
    const val IN_MILLIS = 140
    const val UP_MILLIS = 160
    const val DRAWER_MILLIS = 200
    const val PANEL_MILLIS = 280
    const val SHIMMER_MILLIS = 1200
    val easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
}
