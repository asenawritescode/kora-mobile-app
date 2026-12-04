// Zana type scale: IBM Plex Sans for text and IBM Plex Mono for codes, every size in sp so the
// system font scale applies. Source: DS-Native "Type", DS-Tokens "Type" in the design export and the
// type rules of the Studio stylesheet. Weights are IBM Plex's static files in res/font.
package com.kora.mobile.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kora.mobile.R

/** Named text styles of the Zana theme. */
@Immutable
data class ZanaType(
    val pageTitle: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val subheading: TextStyle,
    val body: TextStyle,
    val lead: TextStyle,
    val bodyStrong: TextStyle,
    val input: TextStyle,
    val button: TextStyle,
    val small: TextStyle,
    val smallStrong: TextStyle,
    val caption: TextStyle,
    val tabLabel: TextStyle,
    val mono: TextStyle,
)

val PlexSans =
    FontFamily(
        Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
        Font(R.font.ibm_plex_sans_medium, FontWeight.Medium),
        Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold),
        Font(R.font.ibm_plex_sans_bold, FontWeight.Bold),
    )

val PlexMono =
    FontFamily(
        Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
        Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
    )

val DefaultZanaType =
    ZanaType(
        pageTitle = sansStyle(size = 20, weight = FontWeight.Bold, letterSpacing = (-0.01).em),
        title = sansStyle(size = 22, weight = FontWeight.Bold),
        heading = sansStyle(size = 18, weight = FontWeight.Bold),
        subheading = sansStyle(size = 16, weight = FontWeight.Bold),
        body = sansStyle(size = 15, weight = FontWeight.Normal, lineHeight = 22.5.sp),
        lead = sansStyle(size = 14, weight = FontWeight.Normal),
        bodyStrong = sansStyle(size = 15, weight = FontWeight.SemiBold),
        input = sansStyle(size = 16, weight = FontWeight.Normal),
        button = sansStyle(size = 14, weight = FontWeight.SemiBold),
        small = sansStyle(size = 13, weight = FontWeight.Normal),
        smallStrong = sansStyle(size = 13, weight = FontWeight.SemiBold),
        caption = sansStyle(size = 12, weight = FontWeight.SemiBold),
        tabLabel = sansStyle(size = 11, weight = FontWeight.SemiBold),
        mono = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    )

/** Current type styles. Provided by the theme; defaults to [DefaultZanaType]. */
val LocalZanaType = staticCompositionLocalOf { DefaultZanaType }

/** Turns on tabular figures, so amounts line up in columns. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

private fun sansStyle(
    size: Int,
    weight: FontWeight,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified,
): TextStyle =
    TextStyle(
        fontFamily = PlexSans,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing,
    )
