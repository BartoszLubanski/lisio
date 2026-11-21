package pl.lisio.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object C {
    val Primary = Color(0xFF7B61FF)
    val PrimaryDark = Color(0xFF5A43D6)
    val PrimaryLight = Color(0xFFF0EDFF)
    val Ok = Color(0xFF2BB673)
    val OkDark = Color(0xFF1E9358)
    val OkLight = Color(0xFFD9FBE6)
    val Bad = Color(0xFFFF5A5F)
    val BadDark = Color(0xFFD63F44)
    val BadLight = Color(0xFFFFE3E3)
    val Text = Color(0xFF33334A)
    val Muted = Color(0xFF8A8AA3)
    val Line = Color(0xFFE6E6EE)
    val Gold = Color(0xFFFFC63A)
    val GoldDark = Color(0xFFE0A315)
    val Orange = Color(0xFFFFB020)
    val Teal = Color(0xFF1CB0A0)
    val Blue = Color(0xFF2F9BFF)
    val Pink = Color(0xFFE84A8A)
    val FunBg = Color(0xFFFFF6DB)
    val FunBorder = Color(0xFFFFE08A)
    val Soft = Color(0xFFF7F6FF)
    val UnitColors = listOf(
        Color(0xFF1CB0A0), Color(0xFF7B61FF), Color(0xFFFF8C42), Color(0xFFE84A8A),
        Color(0xFF2F9BFF), Color(0xFF22B455), Color(0xFFF5A623), Color(0xFFA05CE0),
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
