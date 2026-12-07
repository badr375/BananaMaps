package app.bananamaps.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.bananamaps.R

/**
 * Typography: Inter (SIL OFL 1.1) is the BM-02 comparison candidate for Apple's system face.
 * Sizes follow Apple's public HIG type ramp at the default Dynamic Type size (Body 17 pt,
 * Headline 17 pt semibold, Subheadline 15 pt, Footnote 13 pt, Caption 12 pt, Title 3 20 pt,
 * Title 2 22 pt). 1 pt is treated as 1 sp. Tracking is reduced slightly because Inter is
 * wider than SF Pro at the same size (measurements pending BM-01).
 */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

@Immutable
data class BmType(
    val title2: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.02).em),
    val title3: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, letterSpacing = (-0.02).em),
    val headline: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, letterSpacing = (-0.025).em),
    val body: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 17.sp, letterSpacing = (-0.025).em),
    val callout: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 16.sp, letterSpacing = (-0.02).em),
    val subhead: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, letterSpacing = (-0.015).em),
    val footnote: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 13.sp, letterSpacing = (-0.005).em),
    val footnoteBold: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = (-0.005).em),
    val caption: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    val caption2: TextStyle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.01.em),
)

/** iOS semantic colours (publicly documented system colours, light/dark variants). */
@Immutable
data class BmColors(
    val dark: Boolean,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val separator: Color,
    val fill: Color,
    val tertiaryFill: Color,
    val tint: Color,
    val red: Color,
    val controlGlyph: Color,
    val groupedBackground: Color,
    val cell: Color,
) {
    companion object {
        val Light = BmColors(
            dark = false,
            label = Color(0xFF000000),
            secondaryLabel = Color(0x993C3C43),
            tertiaryLabel = Color(0x4D3C3C43),
            separator = Color(0x4A3C3C43),
            fill = Color(0x33787880),
            tertiaryFill = Color(0x1F767680),
            tint = Color(0xFF007AFF),
            red = Color(0xFFFF3B30),
            controlGlyph = Color(0xFF1C1C1E),
            groupedBackground = Color(0xFFF2F2F7),
            cell = Color(0xB3FFFFFF),
        )
        val Dark = BmColors(
            dark = true,
            label = Color(0xFFFFFFFF),
            secondaryLabel = Color(0x99EBEBF5),
            tertiaryLabel = Color(0x4DEBEBF5),
            separator = Color(0x99545458),
            fill = Color(0x5C787880),
            tertiaryFill = Color(0x3D767680),
            tint = Color(0xFF0A84FF),
            red = Color(0xFFFF453A),
            controlGlyph = Color(0xFFF2F2F7),
            groupedBackground = Color(0xFF000000),
            cell = Color(0x662C2C2E),
        )
    }
}

val LocalBmColors = staticCompositionLocalOf { BmColors.Light }
val LocalBmType = staticCompositionLocalOf { BmType() }

@Composable
fun BananaTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalBmColors provides if (dark) BmColors.Dark else BmColors.Light,
        LocalBmType provides BmType(),
        content = content,
    )
}
