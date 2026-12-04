package com.kora.mobile.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.kora.mobile.design.theme.LocalZanaColors

/**
 * The Zana mark: a rounded ink square with a white Z stroke and a cornflower dot.
 * Drawn on a 32-unit grid, the same geometry as the web LogoMark. Colours flip with the theme.
 */
@Composable
fun ZanaMark(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalZanaColors.current
    Canvas(modifier.size(size)) {
        val unit = this.size.width / GRID
        drawRoundRect(
            color = colors.action,
            cornerRadius = CornerRadius(8f * unit),
        )
        val zPath =
            Path().apply {
                moveTo(9f * unit, 10f * unit)
                lineTo(23f * unit, 10f * unit)
                lineTo(9f * unit, 22f * unit)
                lineTo(23f * unit, 22f * unit)
            }
        drawPath(
            path = zPath,
            color = colors.paper,
            style = Stroke(width = 3f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(color = colors.accent, radius = 2.5f * unit, center = Offset(24f * unit, 9f * unit))
    }
}

private const val GRID = 32f
