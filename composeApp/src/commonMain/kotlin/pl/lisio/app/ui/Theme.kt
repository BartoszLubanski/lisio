package pl.lisio.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.Font
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.nunito

/**
 * Colour tokens (#86). Fills (`primary`, `ok`, `bad`, `blue`) carry white text and icons in both themes.
 * Text in an accent colour uses the `*Text` tokens (on the ground or a surface) or the `*Deep` tokens
 * (on the matching `*Light` tint); both reach 4.5:1 in light and dark.
 */
@Immutable
data class LisColors(
    val dark: Boolean,
    val ground: Color, val surface: Color, val soft: Color, val line: Color,
    val text: Color, val muted: Color,
    /** Always-dark background for white text (badges, the achievement screen). */
    val ink: Color,
    val primary: Color, val primaryDark: Color, val primaryLight: Color, val primarySoft: Color, val primaryText: Color, val primaryDeep: Color,
    val ok: Color, val okDark: Color, val okLight: Color, val okText: Color, val okDeep: Color,
    val bad: Color, val badDark: Color, val badLight: Color, val badText: Color, val badDeep: Color,
    val blue: Color, val blueDark: Color, val blueLight: Color, val blueLine: Color, val blueText: Color, val blueDeep: Color,
    val gold: Color, val goldDark: Color, val goldLight: Color, val goldDeep: Color,
    val orange: Color, val teal: Color, val pink: Color,
    val funBg: Color, val funBorder: Color,
)

val LightColors = LisColors(
    dark = false,
    ground = Color(0xFFFBF8F4), surface = Color.White, soft = Color(0xFFF7F3EE), line = Color(0xFFECE6DE),
    text = Color(0xFF1F1B2D), muted = Color(0xFF6B6680), ink = Color(0xFF1F1B2D),
    primary = Color(0xFFC4501A), primaryDark = Color(0xFF8F3A12), primaryLight = Color(0xFFFCEBDD), primarySoft = Color(0xFFF4D3BC),
    primaryText = Color(0xFFB4481A), primaryDeep = Color(0xFF8F3A12),
    ok = Color(0xFF0F7A6C), okDark = Color(0xFF0A564C), okLight = Color(0xFFDDF3EE), okText = Color(0xFF0F7A6C), okDeep = Color(0xFF0A564C),
    bad = Color(0xFFC2364B), badDark = Color(0xFF8C2132), badLight = Color(0xFFFBE3E7), badText = Color(0xFFB02F43), badDeep = Color(0xFF8C2132),
    blue = Color(0xFF2F6FD6), blueDark = Color(0xFF1F4E9E), blueLight = Color(0xFFE8EFFB), blueLine = Color(0xFFD3E0F6),
    blueText = Color(0xFF2B64C2), blueDeep = Color(0xFF1F3A6E),
    gold = Color(0xFFF2B43A), goldDark = Color(0xFFB9851F), goldLight = Color(0xFFFFF4D6), goldDeep = Color(0xFF6B4A00),
    orange = Color(0xFFFFB020), teal = Color(0xFF1CB0A0), pink = Color(0xFFE84A8A),
    funBg = Color(0xFFFFF6DB), funBorder = Color(0xFFFFE08A),
)

val DarkColors = LisColors(
    dark = true,
    ground = Color(0xFF15121C), surface = Color(0xFF211D2B), soft = Color(0xFF1B1824), line = Color(0xFF353046),
    text = Color(0xFFF3EFF8), muted = Color(0xFFABA5BE), ink = Color(0xFF2A2539),
    primary = Color(0xFFC4501A), primaryDark = Color(0xFF7A3010), primaryLight = Color(0xFF3B2419), primarySoft = Color(0xFF5A3220),
    primaryText = Color(0xFFF2905E), primaryDeep = Color(0xFFF7B08C),
    ok = Color(0xFF0F7A6C), okDark = Color(0xFF07463E), okLight = Color(0xFF12302B), okText = Color(0xFF4FD1BA), okDeep = Color(0xFF86E3D2),
    bad = Color(0xFFC2364B), badDark = Color(0xFF7A1C2B), badLight = Color(0xFF3A1B24), badText = Color(0xFFF57D90), badDeep = Color(0xFFF8A9B5),
    blue = Color(0xFF2F6FD6), blueDark = Color(0xFF1B3F80), blueLight = Color(0xFF1A2640), blueLine = Color(0xFF2B3B5E),
    blueText = Color(0xFF86AEF5), blueDeep = Color(0xFFA9C5F8),
    gold = Color(0xFFF2B43A), goldDark = Color(0xFF9A6E14), goldLight = Color(0xFF33290F), goldDeep = Color(0xFFF2C76E),
    orange = Color(0xFFFFB020), teal = Color(0xFF2CC2B1), pink = Color(0xFFE84A8A),
    funBg = Color(0xFF332A12), funBorder = Color(0xFF6B5420),
)

val LocalLisColors = staticCompositionLocalOf { LightColors }

/**
 * Short access to the current theme's tokens: `C.Primary` reads [LocalLisColors], so screens follow the theme.
 * Outside composition (lists built at top level) keep the token name and resolve it inside a composable.
 */
object C {
    val Ground: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.ground
    val Surface: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.surface
    val Soft: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.soft
    val Line: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.line
    val Text: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.text
    val Muted: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.muted
    val Ink: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.ink
    val Primary: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.primary
    val PrimaryDark: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.primaryDark
    val PrimaryLight: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.primaryLight
    val PrimarySoft: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.primarySoft
    val PrimaryText: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.primaryText
    val PrimaryDeep: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.primaryDeep
    val Ok: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.ok
    val OkDark: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.okDark
    val OkLight: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.okLight
    val OkText: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.okText
    val OkDeep: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.okDeep
    val Bad: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.bad
    val BadDark: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.badDark
    val BadLight: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.badLight
    val BadText: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.badText
    val BadDeep: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.badDeep
    val Blue: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.blue
    val BlueDark: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.blueDark
    val BlueLight: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.blueLight
    val BlueLine: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.blueLine
    val BlueText: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.blueText
    val BlueDeep: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.blueDeep
    val Gold: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.gold
    val GoldDark: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.goldDark
    val GoldLight: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.goldLight
    val GoldDeep: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.goldDeep
    val Orange: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.orange
    val Teal: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.teal
    val Pink: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.pink
    val FunBg: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.funBg
    val FunBorder: Color @Composable @ReadOnlyComposable get() = LocalLisColors.current.funBorder
    val IsDark: Boolean @Composable @ReadOnlyComposable get() = LocalLisColors.current.dark

    /** Unit accents (fills with white text); the same in both themes. */
    val UnitColors = listOf(
        Color(0xFF14897C), Color(0xFFC4501A), Color(0xFFB8561C), Color(0xFFC23A73),
        Color(0xFF2F6FD6), Color(0xFF1E8A45), Color(0xFFA86A0C), Color(0xFF8A4CC7),
    )

    /** A fill colour used as text: lightened in the dark theme so it stays readable on dark backgrounds. */
    @Composable @ReadOnlyComposable
    fun readable(color: Color): Color = if (LocalLisColors.current.dark) lerp(color, Color.White, 0.45f) else color
}

/** Nunito (variable font, SIL OFL, license in files/licenses) in the weights the UI uses. */
@Composable
private fun nunito() = FontFamily(
    listOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black)
        .map { Font(Res.font.nunito, it) },
)

/** Material typography with every style set in Nunito, so plain `Text` uses it too. */
@Composable
private fun lisTypography(): Typography {
    val family = nunito()
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family), displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family), headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family), headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family), titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family), bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family), bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family), labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family),
    )
}

/** Theme setting values saved in `AppState.theme`. */
object ThemeMode {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"
}

@Composable
fun LisTheme(mode: String = ThemeMode.SYSTEM, content: @Composable () -> kotlin.Unit) {
    val dark = when (mode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; else -> isSystemInDarkTheme() }
    val colors = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.primary, onPrimary = Color.White, secondary = colors.ok, background = colors.ground,
            surface = colors.surface, onBackground = colors.text, onSurface = colors.text, onSurfaceVariant = colors.muted, outline = colors.line,
        )
    } else {
        lightColorScheme(
            primary = colors.primary, onPrimary = Color.White, secondary = colors.ok, background = colors.ground,
            surface = colors.surface, onBackground = colors.text, onSurface = colors.text, onSurfaceVariant = colors.muted, outline = colors.line,
        )
    }
    pl.lisio.app.platform.PlatformSystemBars(dark)
    // LocalContentColor: Text and Icon without an explicit colour follow the theme (#104)
    CompositionLocalProvider(LocalLisColors provides colors, androidx.compose.material3.LocalContentColor provides colors.text) {
        MaterialTheme(typography = lisTypography(), colorScheme = scheme, content = content)
    }
}
