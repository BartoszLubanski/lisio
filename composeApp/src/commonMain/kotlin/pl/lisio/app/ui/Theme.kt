package pl.lisio.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.Font
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.nunito
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Palette from the redesign (#67): fox orange primary, warm ground, teal success. */
object C {
    val Ground = Color(0xFFFBF8F4)
    val Primary = Color(0xFFC4501A)
    val PrimaryDark = Color(0xFF8F3A12)
    val PrimaryLight = Color(0xFFFCEBDD)
    val Ok = Color(0xFF0F7A6C)
    val OkDark = Color(0xFF0A564C)
    val OkLight = Color(0xFFDDF3EE)
    val Bad = Color(0xFFC2364B)
    val BadDark = Color(0xFF8C2132)
    val BadLight = Color(0xFFFBE3E7)
    val Text = Color(0xFF1F1B2D)
    val Muted = Color(0xFF6B6680)
    val Line = Color(0xFFECE6DE)
    val Gold = Color(0xFFF2B43A)
    val GoldDark = Color(0xFFB9851F)
    val Orange = Color(0xFFFFB020)
    val Teal = Color(0xFF1CB0A0)
    val Blue = Color(0xFF2F6FD6)
    val Pink = Color(0xFFE84A8A)
    val FunBg = Color(0xFFFFF6DB)
    val FunBorder = Color(0xFFFFE08A)
    val Soft = Color(0xFFF7F3EE)
    val UnitColors = listOf(
        Color(0xFF1CB0A0), Color(0xFFC4501A), Color(0xFFFF8C42), Color(0xFFE84A8A),
        Color(0xFF2F6FD6), Color(0xFF22B455), Color(0xFFF5A623), Color(0xFFA05CE0),
    )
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

@Composable
fun LisTheme(content: @Composable () -> kotlin.Unit) {
    MaterialTheme(
        typography = lisTypography(),
        colorScheme = lightColorScheme(
            primary = C.Primary,
            onPrimary = Color.White,
            secondary = C.Ok,
            background = C.Ground,
            surface = Color.White,
            onBackground = C.Text,
            onSurface = C.Text,
        ),
        content = content,
    )
}
