// The file is named for the composable it holds; the state enum is its only other type.
@file:Suppress("MatchingDeclarationName")

package com.kora.mobile.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** Sync state of one queued record: still on this phone, sent to the server, or refused by it. */
enum class ZanaSyncState {
    Waiting,
    Sent,
    Failed,
}

/** Small status mark on a queued item: a coloured dot and a caption ("Waiting" amber, "Sent" green, "Failed" red). */
@Composable
fun ZanaSyncMarker(
    state: ZanaSyncState,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val ink: Color =
        when (state) {
            ZanaSyncState.Waiting -> colors.amberInk
            ZanaSyncState.Sent -> colors.successInk
            ZanaSyncState.Failed -> colors.redInk
        }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Box(modifier = Modifier.size(ZanaSize.statusDot).background(ink, CircleShape))
        Text(text = label, style = ZanaTheme.type.caption, color = ink)
    }
}
