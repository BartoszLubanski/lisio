package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.OwnText
import pl.lisio.app.model.WriteCheck
import pl.lisio.app.resources.*

/**
 * A text in the learner's own words (#290): first writing, then the model text and a list of things to check. The app cannot judge the
 * whole text, so it says only what it knows for sure and leaves the rest to the learner. The text is kept on the device ("writes").
 */
@Composable
internal fun OwnWordsEx(app: AppController, lc: LessonController, ex: Ex.OwnWords, footer: FooterState) {
    val unit = app.known.units[ex.ui].id
    val task = ex.task
    var text by remember { mutableStateOf(app.st.writes[unit].orEmpty()) }
    var comparing by remember { mutableStateOf(false) }
    val words = OwnText.wordCount(text)

    footer.enterIsNewLine = !comparing
    footer.checkLabel = Res.string.own_compare
    footer.ready = words >= task.min
    footer.onCheck = {
        app.store.update { it.copy(writes = it.writes + (unit to text.trim())) }
        comparing = true
    }
    footer.content = if (!comparing) {
        null
    } else {
        (
            {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostBtn(stringResource(Res.string.own_fix), Modifier.weight(1f)) { comparing = false }
                    Btn3D(stringResource(Res.string.own_ready), Modifier.weight(1f)) { lc.cardNext() }
                }
            }
            )
    }

    Tag(stringResource(Res.string.own_tag), C.OkText)
    Title(task.p)
    if (!comparing) {
        SectionCard {
            Text(
                stringResource(Res.string.own_start),
                Modifier.padding(bottom = 4.dp),
                color = C.Muted,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
            )
            task.ask.forEach {
                Text("• $it", Modifier.padding(vertical = 2.dp), fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp)
            }
        }
        OutlinedTextField(
            value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(), minLines = 6,
            label = { Text(stringResource(Res.string.own_label)) }, placeholder = {
                Text(stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.language)))
            },
            textStyle = TextStyle(fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold), shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = C.Primary,
                unfocusedBorderColor = C.Muted,
                focusedLabelColor = C.PrimaryText,
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
        )
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.own_private),
                Modifier.weight(1f),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
            Text(
                stringResource(Res.string.own_count, words, task.min),
                color = if (words >= task.min) C.OkText else C.Muted,
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
            )
        }
    } else {
        TextCard(stringResource(Res.string.own_yours), text.trim(), C.Text)
        TextCard(stringResource(Res.string.own_model), task.ex, C.OkText, stringResource(Res.string.own_model_hint))
        SectionCard {
            Text(
                stringResource(Res.string.own_check),
                Modifier.asHeading().padding(bottom = 4.dp),
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
            )
            task.check.forEach { CheckRow(it, OwnText.check(text, it)) }
        }
    }
}

@Composable
private fun TextCard(heading: String, body: String, color: Color, hint: String? = null) = SectionCard {
    Text(heading, Modifier.asHeading(), color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    Text(foreign(body), Modifier.padding(top = 6.dp), color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp)
    if (hint != null) {
        Text(hint, Modifier.padding(top = 8.dp), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** One thing to check: marked by the app where it can tell, otherwise ticked by the learner. */
@Composable
private fun CheckRow(check: WriteCheck, result: OwnText.Result) {
    var ticked by remember(check) { mutableStateOf(false) }
    val row = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
    Row(
        (if (result == OwnText.Result.Ask) row.toggleable(ticked, role = Role.Checkbox) { ticked = it } else row).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (result) {
            OwnText.Result.Found -> OptionMark(OptState.Right)
            is OwnText.Result.Mistake -> OptionMark(OptState.Wrong)
            OwnText.Result.Ask if ticked -> OptionMark(OptState.Right)
            else -> Box(
                Modifier
                    .size(26.dp)
                    .clip(
                        if (result == OwnText.Result.Ask) {
                            RoundedCornerShape(8.dp)
                        } else {
                            CircleShape
                        },
                    ).background(C.Surface)
                    .border(2.dp, C.Muted, if (result == OwnText.Result.Ask) RoundedCornerShape(8.dp) else CircleShape),
            )
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(check.t, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp)
            when (result) {
                is OwnText.Result.Mistake -> Text(
                    stringResource(Res.string.own_mistake, result.phrase),
                    color = C.BadText,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                )
                OwnText.Result.Missing -> Text(
                    stringResource(Res.string.own_missing),
                    color = C.GoldDeep,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                )
                else -> {}
            }
        }
    }
}
