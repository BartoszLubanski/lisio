package pl.lisio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi
import pl.lisio.app.model.Course
import pl.lisio.app.platform.PlatformServices
import pl.lisio.app.resources.Res

private val courseJson = Json { ignoreUnknownKeys = true }

/** Temporary entry point: loads the A1 course and shows how many units it has, using the platform services. */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun App(platform: PlatformServices) {
    var course by remember { mutableStateOf<Course?>(null) }
    LaunchedEffect(Unit) {
        course = courseJson.decodeFromString(Course.serializer(), Res.readBytes("files/a1.json").decodeToString())
    }
    MaterialTheme {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val c = course
            val text = if (c == null) "🦊" else "🦊\n${c.level}: ${c.units.size} units\n${platform.name}"
            Text(text, fontSize = 32.sp, textAlign = TextAlign.Center)
        }
    }
}
