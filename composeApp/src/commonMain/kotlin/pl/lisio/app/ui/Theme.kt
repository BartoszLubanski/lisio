package pl.lisio.app.ui

import androidx.compose.material3.MaterialTheme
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

@Composable
fun LisTheme(content: @Composable () -> kotlin.Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.Primary,
            onPrimary = Color.White,
            secondary = C.Ok,
            background = Color.White,
            surface = Color.White,
            onBackground = C.Text,
            onSurface = C.Text,
        ),
        content = content,
    )
}
