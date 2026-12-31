package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.data.AppState
import pl.lisio.app.platform.VoiceGuide
import pl.lisio.app.platform.VoiceStatus
import pl.lisio.app.resources.*

// Messages about a missing text-to-speech voice (#109).

/** "Brak angielskiego głosu" */
@Composable
private fun missingVoice(app: AppController) = stringResource(Res.string.voice_missing, LanguageNames.genitive(app.courseInfo.language))

/**
 * Whether Home asks for the missing voice (#109): only when it is really missing, the learner wants listening exercises
 * and has not closed the message for this course. The profile and the lessons keep their own hint either way.
 */
fun showVoiceBanner(st: AppState, status: VoiceStatus): Boolean = status.missing && st.audio && st.course !in st.voiceBannerClosed

/** Message on Home; closing it is remembered for the course. */
@Composable
fun VoiceBanner(app: AppController, modifier: Modifier = Modifier) {
    if (!showVoiceBanner(app.st, app.platform.tts.status)) return
    val add = @Composable { text: StringResource, m: Modifier ->
        Btn3D(stringResource(text), m, color = C.Surface, shadow = C.Line, textColor = C.BlueText, compact = true) { app.addVoice() }
    }
    val close = @Composable {
        IconAction(LisIcons.Close, stringResource(Res.string.cd_close)) {
            app.store.update {
                it.copy(voiceBannerClosed = it.voiceBannerClosed + it.course)
            }
        }
    }
    val box = modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.BlueLight)
    // a large font leaves no room for a button next to the text
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(box.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VoiceTexts(app, Modifier.weight(1f), short = true)
                close()
            }
            add(Res.string.voice_add, Modifier.fillMaxWidth())
        }
    } else {
        Row(box.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            VoiceTexts(app, Modifier.weight(1f))
            add(Res.string.voice_add_short, Modifier.padding(start = 8.dp).width(IntrinsicSize.Max))
            close()
        }
    }
}

/** The same message among the settings, where it stays as long as the voice is missing. */
@Composable
fun VoiceRow(app: AppController) {
    if (!app.platform.tts.status.missing) return
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        VoiceTexts(app, Modifier.weight(1f))
        Btn3D(stringResource(Res.string.voice_add_short), Modifier.padding(start = 12.dp).width(IntrinsicSize.Max), compact = true) {
            app
                .addVoice()
        }
    }
}

@Composable
private fun VoiceTexts(app: AppController, modifier: Modifier, short: Boolean = false) = Column(modifier) {
    Text(missingVoice(app), fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp)
    if (!short) {
        Text(
            stringResource(Res.string.voice_missing_text),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            lineHeight = 17.sp,
        )
    }
}

/** Reads [text]. Without a voice the speaker stays crossed out and explains how to add one, instead of vanishing. */
@Composable
fun SayButton(app: AppController, text: String, size: Dp = 52.dp) {
    if (app.platform.tts.available) {
        SpeakerButton(size) { app.platform.tts.speak(text) }
    } else {
        val description = missingVoice(app)
        Box(
            Modifier.size(size).clip(CircleShape).background(C.Soft).clickable(
                role = Role.Button,
                onClickLabel = stringResource(Res.string.voice_add),
            ) { app.voiceHelp = true },
            contentAlignment = Alignment.Center,
        ) { LisIcon(LisIcons.SpeakerOff, C.Muted, size * 0.5f, description) }
    }
}

/** What is missing, how to add it and, where the system allows it, a button that opens the right settings. */
@Composable
fun VoiceSheet(app: AppController) {
    val close = { app.voiceHelp = false }
    if (!app.platform.tts.status.missing) LaunchedEffect(Unit) { close() } // the voice has just been installed
    Sheet(close) { VoiceCard(app, close) }
}

@Composable
internal fun ColumnScope.VoiceCard(app: AppController, onClose: () -> kotlin.Unit) {
    val tts = app.platform.tts
    var canOpen by remember { mutableStateOf(tts.opensVoiceSettings) }
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(
            start = 20.dp,
            end = 20.dp,
            top = 22.dp,
            bottom = 10.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(C.BlueLight), contentAlignment = Alignment.Center) {
            LisIcon(LisIcons.SpeakerOff, C.BlueText, 30.dp)
        }
        Text(missingVoice(app), Modifier.asHeading(), fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 29.sp)
        Text(
            stringResource(Res.string.voice_help_text),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            lineHeight = 20.sp,
        )
        stringArrayResource(tts.guide.steps).forEachIndexed { i, step ->
            Row {
                Box(Modifier.size(26.dp).clip(CircleShape).background(C.PrimaryLight), contentAlignment = Alignment.Center) {
                    Text(
                        "${i + 1}",
                        color = C.PrimaryDeep,
                        fontWeight = FontWeight.Black,
                        fontSize = fixedSp(14f),
                        lineHeight = fixedSp(16f),
                    )
                }
                Text(
                    step,
                    Modifier.weight(1f).padding(start = 12.dp, top = 2.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                )
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp)) {
        val later = @Composable { m: Modifier -> GhostBtn(stringResource(Res.string.onb_not_now), m, onClose) }
        val open = @Composable { m: Modifier ->
            Btn3D(stringResource(Res.string.voice_add), m) {
                if (!tts.openVoiceSettings()) {
                    canOpen =
                        false
                }
            }
        }
        when {
            !canOpen -> Btn3D(stringResource(Res.string.common_understood), Modifier.fillMaxWidth(), onClick = onClose)
            LocalDensity.current.fontScale > 1.3f -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                open(Modifier.fillMaxWidth())
                later(Modifier.fillMaxWidth())
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                later(Modifier.weight(1f))
                open(Modifier.weight(1f))
            }
        }
    }
}

private val VoiceGuide.steps: StringArrayResource
    get() = when (this) {
        VoiceGuide.ANDROID -> Res.array.voice_steps_android
        VoiceGuide.IOS -> Res.array.voice_steps_ios
        VoiceGuide.WINDOWS -> Res.array.voice_steps_windows
        VoiceGuide.MACOS -> Res.array.voice_steps_macos
        VoiceGuide.LINUX -> Res.array.voice_steps_linux
        VoiceGuide.WEB -> Res.array.voice_steps_web
    }
