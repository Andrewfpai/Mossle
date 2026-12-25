package com.personal.finance.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.personal.finance.resources.Res
import com.personal.finance.resources.hanken_grotesk_bold
import com.personal.finance.resources.hanken_grotesk_medium
import com.personal.finance.resources.hanken_grotesk_regular
import com.personal.finance.resources.hanken_grotesk_semibold
import com.personal.finance.resources.spectral_medium
import com.personal.finance.resources.spectral_regular
import org.jetbrains.compose.resources.Font

/** Lining, tabular figures so amounts line up in columns (CSS: lining-nums tabular-nums). */
private const val FIGURES = "lnum, tnum"

/** Text styles from the design. Money figures use Spectral; everything else Hanken Grotesk. */
@Immutable
class FinanceTypography(ui: FontFamily, figure: FontFamily) {
    val body = TextStyle(fontFamily = ui, fontSize = 15.sp, lineHeight = 21.sp, fontFeatureSettings = FIGURES)
    val bodyMedium = body.copy(fontWeight = FontWeight.Medium)
    val title = TextStyle(fontFamily = ui, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp)
    val header = TextStyle(fontFamily = ui, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.19).sp)
    val section = TextStyle(fontFamily = ui, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    val label = TextStyle(fontFamily = ui, fontSize = 13.sp, fontFeatureSettings = FIGURES)
    val labelStrong = label.copy(fontWeight = FontWeight.SemiBold)
    val caption = TextStyle(fontFamily = ui, fontSize = 12.5.sp, fontFeatureSettings = FIGURES)
    val small = TextStyle(fontFamily = ui, fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = FIGURES)
    val tabLabel = TextStyle(fontFamily = ui, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    val button = TextStyle(fontFamily = ui, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    val segment = TextStyle(fontFamily = ui, fontSize = 14.sp, fontWeight = FontWeight.Medium)

    val figureHero = TextStyle(fontFamily = figure, fontSize = 54.sp, lineHeight = 57.sp, letterSpacing = (-0.8).sp, fontFeatureSettings = FIGURES)
    val figureLarge = TextStyle(fontFamily = figure, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.66).sp, fontFeatureSettings = FIGURES)
    val figure = TextStyle(fontFamily = figure, fontSize = 17.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = FIGURES)
    val figureSmall = TextStyle(fontFamily = figure, fontSize = 15.sp, lineHeight = 17.sp, fontFeatureSettings = FIGURES)
    val figureKey = TextStyle(fontFamily = figure, fontSize = 24.sp, fontFeatureSettings = FIGURES)
}

val LocalFinanceTypography = staticCompositionLocalOf { FinanceTypography(FontFamily.SansSerif, FontFamily.Serif) }

/** Shorthand: FinanceType.body etc., read from the current theme. */
object FinanceType {
    val body: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.body
    val bodyMedium: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.bodyMedium
    val title: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.title
    val header: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.header
    val section: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.section
    val label: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.label
    val labelStrong: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.labelStrong
    val caption: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.caption
    val small: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.small
    val tabLabel: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.tabLabel
    val button: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.button
    val segment: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.segment
    val figureHero: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.figureHero
    val figureLarge: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.figureLarge
    val figure: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.figure
    val figureSmall: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.figureSmall
    val figureKey: TextStyle @Composable @ReadOnlyComposable get() = LocalFinanceTypography.current.figureKey
}

@Composable
private fun uiFontFamily() = FontFamily(
    Font(Res.font.hanken_grotesk_regular, FontWeight.Normal),
    Font(Res.font.hanken_grotesk_medium, FontWeight.Medium),
    Font(Res.font.hanken_grotesk_semibold, FontWeight.SemiBold),
    Font(Res.font.hanken_grotesk_bold, FontWeight.Bold),
)

@Composable
private fun figureFontFamily() = FontFamily(
    Font(Res.font.spectral_regular, FontWeight.Normal),
    Font(Res.font.spectral_medium, FontWeight.Medium),
)

/** Material components (date picker, menus) use Hanken Grotesk too. */
private fun materialTypography(ui: FontFamily): Typography {
    val b = Typography()
    return Typography(
        displayLarge = b.displayLarge.copy(fontFamily = ui),
        displayMedium = b.displayMedium.copy(fontFamily = ui),
        displaySmall = b.displaySmall.copy(fontFamily = ui),
        headlineLarge = b.headlineLarge.copy(fontFamily = ui),
        headlineMedium = b.headlineMedium.copy(fontFamily = ui),
        headlineSmall = b.headlineSmall.copy(fontFamily = ui),
        titleLarge = b.titleLarge.copy(fontFamily = ui),
        titleMedium = b.titleMedium.copy(fontFamily = ui),
        titleSmall = b.titleSmall.copy(fontFamily = ui),
        bodyLarge = b.bodyLarge.copy(fontFamily = ui),
        bodyMedium = b.bodyMedium.copy(fontFamily = ui),
        bodySmall = b.bodySmall.copy(fontFamily = ui),
        labelLarge = b.labelLarge.copy(fontFamily = ui),
        labelMedium = b.labelMedium.copy(fontFamily = ui),
        labelSmall = b.labelSmall.copy(fontFamily = ui),
    )
}

@Composable
fun FinanceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val ui = uiFontFamily()
    val figure = figureFontFamily()
    val typography = remember(ui, figure) { FinanceTypography(ui, figure) }
    val material = remember(ui) { materialTypography(ui) }
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.icon, onPrimary = colors.onFab,
            primaryContainer = colors.iconTint, onPrimaryContainer = colors.text,
            secondaryContainer = colors.iconTint, onSecondaryContainer = colors.text,
            background = colors.background, onBackground = colors.text,
            surface = colors.surface, onSurface = colors.text,
            surfaceVariant = colors.iconTint, onSurfaceVariant = colors.text2,
            surfaceContainerHigh = colors.surface, surfaceContainer = colors.surface,
            outline = colors.line, outlineVariant = colors.line, error = colors.warn,
        )
    } else {
        lightColorScheme(
            primary = colors.icon, onPrimary = colors.onFab,
            primaryContainer = colors.iconTint, onPrimaryContainer = colors.text,
            secondaryContainer = colors.iconTint, onSecondaryContainer = colors.text,
            background = colors.background, onBackground = colors.text,
            surface = colors.surface, onSurface = colors.text,
            surfaceVariant = colors.iconTint, onSurfaceVariant = colors.text2,
            surfaceContainerHigh = colors.surface, surfaceContainer = colors.surface,
            outline = colors.line, outlineVariant = colors.line, error = colors.warn,
        )
    }
    CompositionLocalProvider(
        LocalFinanceColors provides colors,
        LocalFinanceTypography provides typography,
    ) {
        MaterialTheme(colorScheme = scheme, typography = material, content = content)
    }
}
