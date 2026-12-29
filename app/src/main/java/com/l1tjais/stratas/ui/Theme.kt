package com.l1tjais.stratas.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.l1tjais.stratas.R

/**
 * Stratas colors. Two modes of one design, both taken from a sunrise:
 * Dusk (soft warm dark, never black) and Daybreak (cream, peach and gold).
 * Everything is matte: no glows, no neon.
 */
@Immutable
data class StratasColors(
    val isDark: Boolean,
    val background: Color,
    val card: Color,
    val line: Color,
    val chip: Color,
    val text: Color,
    val subtext: Color,
    val accent: Color,
    val onAccent: Color,
    val gold: Color,
    val rose: Color,
    val blue: Color,
    val error: Color,
)

val Dusk = StratasColors(
    isDark = true,
    background = Color(0xFF35303F),
    card = Color(0xFF423C4D),
    line = Color(0x0FFFFFFF),
    chip = Color(0xFF4D4659),
    text = Color(0xFFF4ECE4),
    subtext = Color(0xFFC6BCC6),
    accent = Color(0xFFEDB872),
    onAccent = Color(0xFF3A2A14),
    gold = Color(0xFFEDB872),
    rose = Color(0xFFE39A86),
    blue = Color(0xFF9DB3CF),
    error = Color(0xFFF2A79A),
)

val Daybreak = StratasColors(
    isDark = false,
    background = Color(0xFFFAF4ED),
    card = Color(0xFFFFFFFF),
    line = Color(0x143C281E),
    chip = Color(0xFFF1E8DE),
    text = Color(0xFF33292B),
    subtext = Color(0xFF6F6266),
    accent = Color(0xFFC9644F),
    onAccent = Color(0xFFFFFFFF),
    gold = Color(0xFFD98A3D),
    rose = Color(0xFFC9644F),
    blue = Color(0xFF6F8FB0),
    error = Color(0xFFB3412F),
)

val LocalStratasColors = staticCompositionLocalOf { Dusk }

/** Shortcut: `Stratas.colors.accent` anywhere inside [StratasTheme]. */
object Stratas {
    val colors: StratasColors
        @Composable get() = LocalStratasColors.current
}

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold),
)

private val StratasType = Typography().let { base ->
    fun TextStyle.inter() = copy(fontFamily = Inter)
    Typography(
        displaySmall = base.displaySmall.inter().copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.03).em),
        headlineMedium = base.headlineMedium.inter().copy(fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, letterSpacing = (-0.02).em),
        headlineSmall = base.headlineSmall.inter().copy(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.02).em),
        titleLarge = base.titleLarge.inter().copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.inter().copy(fontWeight = FontWeight.Bold),
        titleSmall = base.titleSmall.inter().copy(fontWeight = FontWeight.Bold),
        bodyLarge = base.bodyLarge.inter(),
        bodyMedium = base.bodyMedium.inter().copy(lineHeight = 21.sp),
        bodySmall = base.bodySmall.inter(),
        labelLarge = base.labelLarge.inter().copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
        labelMedium = base.labelMedium.inter(),
        labelSmall = base.labelSmall.inter().copy(fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.14.em),
    )
}

@Composable
fun StratasTheme(dark: Boolean = isSystemInDarkTheme(), accent: Color? = null, content: @Composable () -> Unit) {
    val base = if (dark) Dusk else Daybreak
    // A chosen accent color replaces the default one; text on it stays readable.
    val c = if (accent == null) base else base.copy(
        accent = accent,
        onAccent = if (accent.luminance() > 0.45f) Color(0xFF3A2A14) else Color(0xFFFFFFFF),
    )
    // Material parts (dialogs, progress bars) get the same colors.
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent, secondary = c.rose, background = c.background,
            onBackground = c.text, surface = c.background, onSurface = c.text, surfaceContainer = c.card,
            surfaceContainerHigh = c.card, surfaceContainerHighest = c.chip, onSurfaceVariant = c.subtext,
            outline = c.chip, error = c.error,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent, secondary = c.rose, background = c.background,
            onBackground = c.text, surface = c.background, onSurface = c.text, surfaceContainer = c.card,
            surfaceContainerHigh = c.card, surfaceContainerHighest = c.chip, onSurfaceVariant = c.subtext,
            outline = c.chip, error = c.error,
        )
    }
    CompositionLocalProvider(LocalStratasColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = StratasType, content = content)
    }
}
