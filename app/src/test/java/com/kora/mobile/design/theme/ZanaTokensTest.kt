package com.kora.mobile.design.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class ZanaTokensTest {
    private fun Color.argb(): Long = toArgb().toLong() and 0xFFFFFFFFL

    @Test
    fun lightColorsMatchTheWebTokens() {
        val c = ZanaLightColors
        val cases =
            listOf(
                "surface" to (c.surface to 0xFFFFFFFF),
                "paper" to (c.paper to 0xFFFFFFFF),
                "surface2" to (c.surface2 to 0xFFF7F8FA),
                "canvas" to (c.canvas to 0xFFF4F5F7),
                "ink" to (c.ink to 0xFF0F0F12),
                "ink2" to (c.ink2 to 0xFF3A3A42),
                "ink3" to (c.ink3 to 0xFF5C5C66),
                "line" to (c.line to 0xFFE7E9ED),
                "lineFaint" to (c.lineFaint to 0xFFF1F2F5),
                "line2" to (c.line2 to 0xFFDADDE3),
                "lineStrong" to (c.lineStrong to 0xFFB9BDC6),
                "lineControl" to (c.lineControl to 0xFF84848C),
                "lineFrame" to (c.lineFrame to 0xFFD5D8DE),
                "skeleton" to (c.skeleton to 0xFFF2F4F7),
                "skeletonHi" to (c.skeletonHi to 0xFFFFFFFF),
                "accent" to (c.accent to 0xFF6495ED),
                "onAccent" to (c.onAccent to 0xFF0F0F12),
                "sel" to (c.sel to 0xFFEEF3FD),
                "focusRow" to (c.focusRow to 0xFFF3F6FD),
                "action" to (c.action to 0xFF0F0F12),
                "actionBusy" to (c.actionBusy to 0xFF4A4A52),
                "successInk" to (c.successInk to 0xFF1E6B3A),
                "successTint" to (c.successTint to 0xFFE3F3E8),
                "amberInk" to (c.amberInk to 0xFF7A4A00),
                "amberTint" to (c.amberTint to 0xFFFDEFD3),
                "infoInk" to (c.infoInk to 0xFF2A4A8C),
                "infoTint" to (c.infoTint to 0xFFE6EDFC),
                "red" to (c.red to 0xFFB42318),
                "redInk" to (c.redInk to 0xFF8A1C12),
                "redTint" to (c.redTint to 0xFFFDE7E4),
                "redWash" to (c.redWash to 0xFFFFF4F2),
                "slate" to (c.slate to 0xFF45454F),
                "slateTint" to (c.slateTint to 0xFFF0F1F4),
                "paper35" to (c.paper35 to 0x59FFFFFF),
                "shade1" to (c.shade1 to 0x0F0F0F12),
                "shade2" to (c.shade2 to 0x140F0F12),
                "shade3" to (c.shade3 to 0x1F0F0F12),
            )
        assertAll(cases)
    }

    @Test
    fun darkColorsMatchTheWebTokens() {
        val c = ZanaDarkColors
        val cases =
            listOf(
                "surface" to (c.surface to 0xFF0F0F12),
                "paper" to (c.paper to 0xFF18181D),
                "surface2" to (c.surface2 to 0xFF141418),
                "canvas" to (c.canvas to 0xFF0B0B0D),
                "ink" to (c.ink to 0xFFF4F4F0),
                "ink2" to (c.ink2 to 0xFFCFCFC8),
                "ink3" to (c.ink3 to 0xFFA4A49D),
                "line" to (c.line to 0xFF2C2C33),
                "lineFaint" to (c.lineFaint to 0xFF232329),
                "line2" to (c.line2 to 0xFF34343C),
                "lineStrong" to (c.lineStrong to 0xFF4A4A53),
                "lineControl" to (c.lineControl to 0xFF7A7A84),
                "lineFrame" to (c.lineFrame to 0xFF3A3A42),
                "skeleton" to (c.skeleton to 0xFF24242B),
                "skeletonHi" to (c.skeletonHi to 0xFF2E2E36),
                "accent" to (c.accent to 0xFF6495ED),
                "onAccent" to (c.onAccent to 0xFF0F0F12),
                "sel" to (c.sel to 0xFF1C2538),
                "focusRow" to (c.focusRow to 0xFF1A2030),
                "action" to (c.action to 0xFFF4F4F0),
                "actionBusy" to (c.actionBusy to 0xFFA4A49D),
                "successInk" to (c.successInk to 0xFF8FD5A6),
                "successTint" to (c.successTint to 0xFF17301F),
                "amberInk" to (c.amberInk to 0xFFF1C46E),
                "amberTint" to (c.amberTint to 0xFF3B2C12),
                "infoInk" to (c.infoInk to 0xFFA8C2F7),
                "infoTint" to (c.infoTint to 0xFF1F2B45),
                "red" to (c.red to 0xFFFF8B7E),
                "redInk" to (c.redInk to 0xFFFFB4AB),
                "redTint" to (c.redTint to 0xFF45201C),
                "redWash" to (c.redWash to 0xFF3A1B18),
                "slate" to (c.slate to 0xFFCFCFD6),
                "slateTint" to (c.slateTint to 0xFF26262D),
                "paper35" to (c.paper35 to 0x4D0F0F12),
                "shade1" to (c.shade1 to 0x59000000),
                "shade2" to (c.shade2 to 0x66000000),
                "shade3" to (c.shade3 to 0x80000000),
            )
        assertAll(cases)
    }

    @Test
    fun spacingRadiusSizeAndMotionMatchTheDesignScale() {
        assertEquals(
            listOf(4f, 8f, 12f, 16f, 24f, 32f),
            listOf(
                ZanaSpace.xs,
                ZanaSpace.s,
                ZanaSpace.m,
                ZanaSpace.l,
                ZanaSpace.xl,
                ZanaSpace.xxl,
            ).map { it.value },
        )
        assertEquals(
            listOf(4f, 6f, 8f, 12f, 16f, 28f),
            listOf(
                ZanaRadius.xs,
                ZanaRadius.sm,
                ZanaRadius.md,
                ZanaRadius.lg,
                ZanaRadius.xl,
                ZanaRadius.sheet,
            ).map { it.value },
        )
        assertEquals(48.dp, ZanaSize.touch)
        assertEquals(48.dp, ZanaSize.mainAction)
        assertEquals(64.dp, ZanaSize.navigationBar)
        assertEquals(32.dp, ZanaSize.chip)
        assertEquals(22.dp, ZanaSize.badge)
        assertEquals(24.dp, ZanaSize.avatarSmall)
        assertEquals(32.dp, ZanaSize.avatarMedium)
        assertEquals(40.dp, ZanaSize.avatarLarge)
        assertEquals(56.dp, ZanaSize.avatarXLarge)
        assertEquals(
            listOf(100, 120, 140, 160, 200, 280, 1200),
            listOf(
                ZanaMotion.PRESS_MILLIS,
                ZanaMotion.QUICK_MILLIS,
                ZanaMotion.IN_MILLIS,
                ZanaMotion.UP_MILLIS,
                ZanaMotion.DRAWER_MILLIS,
                ZanaMotion.PANEL_MILLIS,
                ZanaMotion.SHIMMER_MILLIS,
            ),
        )
    }

    private fun assertAll(cases: List<Pair<String, Pair<Color, Number>>>) {
        for ((name, pair) in cases) {
            val (color, expected) = pair
            assertEquals(name, expected.toLong() and 0xFFFFFFFFL, color.argb())
        }
    }
}
