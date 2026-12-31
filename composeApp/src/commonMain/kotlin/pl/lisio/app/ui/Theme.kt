package pl.lisio.app.ui

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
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
    val ground: Color,
    val surface: Color,
    val soft: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    /** Always-dark background for white text (badges, the achievement screen). */
    val ink: Color,
    val primary: Color,
    val primaryDark: Color,
    val primaryLight: Color,
    val primarySoft: Color,
    val primaryText: Color,
    val primaryDeep: Color,
    val ok: Color,
    val okDark: Color,
    val okLight: Color,
    val okText: Color,
    val okDeep: Color,
    val bad: Color,
    val badDark: Color,
    val badLight: Color,
    val badText: Color,
    val badDeep: Color,
    val blue: Color,
    val blueDark: Color,
    val blueLight: Color,
    val blueLine: Color,
    val blueText: Color,
    val blueDeep: Color,
    val gold: Color,
    val goldDark: Color,
    val goldLight: Color,
    val goldDeep: Color,
    val orange: Color,
    val teal: Color,
    val pink: Color,
    val funBg: Color,
    val funBorder: Color,
)

/** The colours come from the pictures: warm sand, terracotta, sage, dusty teal and denim (#144). */
val LightColors = LisColors(
    dark = false,
    ground = Color(0xFFF7F0E4), surface = Color(0xFFFFFDF8), soft = Color(0xFFF3EADB), line = Color(0xFFE8DDCB),
    text = Color(0xFF26233A), muted = Color(0xFF625C70), ink = Color(0xFF26233A),
    primary = Color(0xFFC4501A), primaryDark = Color(0xFF8F3A12), primaryLight = Color(0xFFFBE7D8), primarySoft = Color(0xFFF1CDB4),
    primaryText = Color(0xFFA23F10), primaryDeep = Color(0xFF8F3A12),
    ok = Color(0xFF0F7A6C), okDark = Color(0xFF0A564C), okLight = Color(0xFFDCEEE7), okText = Color(0xFF0F7A6C), okDeep = Color(0xFF0A564C),
    bad = Color(0xFFB83A48), badDark = Color(0xFF842431), badLight = Color(0xFFF9E1DF), badText = Color(0xFFA83040),
    badDeep = Color(0xFF842431),
    blue = Color(0xFF3D6A9E), blueDark = Color(0xFF294A70), blueLight = Color(0xFFE3EBF3), blueLine = Color(0xFFC8D7E6),
    blueText = Color(0xFF335C8C), blueDeep = Color(0xFF24446A),
    gold = Color(0xFFF2B43A), goldDark = Color(0xFFB9851F), goldLight = Color(0xFFFCEFCB), goldDeep = Color(0xFF75500A),
    orange = Color(0xFFF2B43A), teal = Color(0xFF7FB7A4), pink = Color(0xFFC9607A),
    funBg = Color(0xFFFCEFCB), funBorder = Color(0xFFEFD58E),
)

val DarkColors = LisColors(
    dark = true,
    ground = Color(0xFF1A1728), surface = Color(0xFF2A2540), soft = Color(0xFF221E34), line = Color(0xFF433C5C),
    text = Color(0xFFF3EFF8), muted = Color(0xFFBDB7CE), ink = Color(0xFF38324E),
    primary = Color(0xFFC4501A), primaryDark = Color(0xFF7A3010), primaryLight = Color(0xFF4A2B1E), primarySoft = Color(0xFF5A3220),
    primaryText = Color(0xFFF2905E), primaryDeep = Color(0xFFF7B08C),
    ok = Color(0xFF0F7A6C), okDark = Color(0xFF07463E), okLight = Color(0xFF183B38), okText = Color(0xFF4FD1BA), okDeep = Color(0xFF86E3D2),
    bad = Color(0xFFB83A48), badDark = Color(0xFF7A1C2B), badLight = Color(0xFF45222F), badText = Color(0xFFF78C9C),
    badDeep = Color(0xFFF8A9B5),
    blue = Color(0xFF3D6A9E), blueDark = Color(0xFF25446A), blueLight = Color(0xFF263350), blueLine = Color(0xFF3A4A6C),
    blueText = Color(0xFF93B8E4), blueDeep = Color(0xFFB0CBEC),
    gold = Color(0xFFF2B43A), goldDark = Color(0xFF9A6E14), goldLight = Color(0xFF40351C), goldDeep = Color(0xFFF2C76E),
    orange = Color(0xFFF2B43A), teal = Color(0xFF7FB7A4), pink = Color(0xFFD9748C),
    funBg = Color(0xFF40351C), funBorder = Color(0xFF6B5420),
)

val LocalLisColors = staticCompositionLocalOf { LightColors }

/**
 * Short access to the current theme's tokens: `C.Primary` reads [LocalLisColors], so screens follow the theme.
 * Outside composition (lists built at top level) keep the token name and resolve it inside a composable.
 */
object C {
    val Ground: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.ground
    val Surface: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.surface
    val Soft: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.soft
    val Line: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.line
    val Text: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.text
    val Muted: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.muted
    val Ink: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.ink
    val Primary: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.primary
    val PrimaryDark: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.primaryDark
    val PrimaryLight: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.primaryLight
    val PrimarySoft: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.primarySoft
    val PrimaryText: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.primaryText
    val PrimaryDeep: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.primaryDeep
    val Ok: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.ok
    val OkDark: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.okDark
    val OkLight: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.okLight
    val OkText: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.okText
    val OkDeep: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.okDeep
    val Bad: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.bad
    val BadDark: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.badDark
    val BadLight: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.badLight
    val BadText: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.badText
    val BadDeep: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.badDeep
    val Blue: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.blue
    val BlueDark: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.blueDark
    val BlueLight: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.blueLight
    val BlueLine: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.blueLine
    val BlueText: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.blueText
    val BlueDeep: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.blueDeep
    val Gold: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.gold
    val GoldDark: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.goldDark
    val GoldLight: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.goldLight
    val GoldDeep: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.goldDeep
    val Orange: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.orange
    val Teal: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.teal
    val Pink: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.pink
    val FunBg: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.funBg
    val FunBorder: Color
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.funBorder
    val IsDark: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalLisColors.current.dark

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
        displayLarge = base.displayLarge.copy(fontFamily = family, letterSpacing = 0.sp),
        displayMedium = base.displayMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        displaySmall = base.displaySmall.copy(fontFamily = family, letterSpacing = 0.sp),
        headlineLarge = base.headlineLarge.copy(fontFamily = family, letterSpacing = 0.sp),
        headlineMedium = base.headlineMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = family, letterSpacing = 0.sp),
        titleLarge = base.titleLarge.copy(fontFamily = family, letterSpacing = 0.sp),
        titleMedium = base.titleMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        // plain Text uses this one: the line height follows the size the text sets
        titleSmall = base.titleSmall.copy(fontFamily = family, letterSpacing = 0.sp),
        bodyLarge = base.bodyLarge.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.36.em),
        bodyMedium = base.bodyMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        // the label of a field grows between this and bodyLarge, so both need the same unit
        bodySmall = base.bodySmall.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.36.em),
        labelLarge = base.labelLarge.copy(fontFamily = family, letterSpacing = 0.sp),
        labelMedium = base.labelMedium.copy(fontFamily = family, letterSpacing = 0.sp),
        labelSmall = base.labelSmall.copy(fontFamily = family, letterSpacing = 0.sp),
    )
}

/** Theme setting values saved in `AppState.theme`. */
object ThemeMode {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LisTheme(mode: String = ThemeMode.SYSTEM, content: @Composable () -> kotlin.Unit) {
    val dark = when (mode) {
        ThemeMode.DARK -> true;
        ThemeMode.LIGHT -> false;
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.primary, onPrimary = Color.White, secondary = colors.ok, background = colors.ground,
            surface = colors.surface, onBackground = colors.text, onSurface = colors.text, onSurfaceVariant = colors.muted,
            outline = colors.line,
            surfaceContainerHigh = colors.surface, // dialogs; Material would make them violet
        )
    } else {
        lightColorScheme(
            primary = colors.primary, onPrimary = Color.White, secondary = colors.ok, background = colors.ground,
            surface = colors.surface, onBackground = colors.text, onSurface = colors.text, onSurfaceVariant = colors.muted,
            outline = colors.line,
            surfaceContainerHigh = colors.surface, // dialogs; Material would make them violet
        )
    }
    pl.lisio.app.platform.PlatformSystemBars(dark)
    // LocalContentColor: Text and Icon without an explicit colour follow the theme (#104)
    CompositionLocalProvider(LocalLisColors provides colors, androidx.compose.material3.LocalContentColor provides colors.text) {
        MaterialTheme(typography = lisTypography(), colorScheme = scheme) {
            val press = LocalIndication.current as? IndicationNodeFactory
            // buttons of Material (dialogs) have no ring, so their focus is at least clearly darker (#238)
            val focus = RippleConfiguration(
                rippleAlpha = RippleAlpha(pressedAlpha = .1f, focusedAlpha = .3f, draggedAlpha = .16f, hoveredAlpha = .08f),
            )
            CompositionLocalProvider(
                LocalIndication provides remember(press) { TapIndication(press) },
                LocalRippleConfiguration provides focus,
                content = content,
            )
        }
    }
}
