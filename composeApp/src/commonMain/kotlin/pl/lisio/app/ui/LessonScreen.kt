package pl.lisio.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.lisio.app.ai.ChatMsg
import pl.lisio.app.ai.Prompts
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.levenshtein
import pl.lisio.app.logic.normAnswer
import pl.lisio.app.logic.speechScore
import pl.lisio.app.logic.stripTags

/** Stan stopki ustawiany przez bieżące ćwiczenie. */
class FooterState {
    var ready by mutableStateOf(false)
    var hidden by mutableStateOf(false)
    var cardLabel by mutableStateOf<String?>(null)
    var onCheck: (() -> kotlin.Unit)? = null
}

@Composable
fun LessonScreen(app: AppController, lc: LessonController) {
    var confirmClose by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("✕", fontSize = 24.sp, color = C.Muted, modifier = Modifier.clickable { confirmClose = true }.padding(4.dp))
            Spacer(Modifier.width(12.dp))
            ProgressBar(lc.progress, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            if (lc.heartsOn) Text("❤️ ${lc.hearts}", fontWeight = FontWeight.Black, color = C.Bad, fontSize = 17.sp)
        }
        val footer = remember(lc.stepId) { FooterState() }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(lc.stepId) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp)) {
                    lc.current.tag?.let { Tag(it, Color(0xFFA05CE0)); Spacer(Modifier.height(4.dp)) }
                    ExerciseView(app, lc, lc.current, footer, locked = lc.feedback != null)
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
        Footer(app, lc, footer)
    }
    if (confirmClose) AlertDialog(
        onDismissRequest = { confirmClose = false },
        title = { Text("Chcesz przerwać? 😢") },
        text = { Text("Postęp tej lekcji przepadnie, ale zapamiętane słówka zostają w powtórkach.") },
        confirmButton = { TextButton({ confirmClose = false }) { Text("Ucz się dalej") } },
        dismissButton = { TextButton({ confirmClose = false; app.goHome() }) { Text("Przerwij", color = C.Muted) } },
    )
    if (lc.outOfHearts) AlertDialog(
        onDismissRequest = {},
        title = { Text("💔 Skończyły się serca") },
        text = { Text("Nic nie szkodzi – każdy błąd to nauka. Trudne słówka trafiły do „Popraw błędy”.") },
        confirmButton = { TextButton({ lc.outOfHearts = false; lc.restart() }) { Text("Spróbuj ponownie") } },
        dismissButton = { TextButton({ app.goHome() }) { Text("Wróć", color = C.Muted) } },
    )
}

@Composable
private fun Footer(app: AppController, lc: LessonController, footer: FooterState) {
    val fb = lc.feedback
    // pierwsze spotkanie z elementem: błąd to zgadywanie, więc informacja zwrotna jest neutralna (nie czerwona)
    val learnNew = fb != null && !fb.ok && fb.firstTime
    val bg by animateColorAsState(when { fb == null -> Color.White; fb.ok -> C.OkLight; learnNew -> C.PrimaryLight; else -> C.BadLight })
    val scope = rememberCoroutineScope()
    var mnemonic by remember(lc.stepId, fb) { mutableStateOf<String?>(null) }
    var loading by remember(lc.stepId, fb) { mutableStateOf(false) }
    if (fb == null && footer.hidden) return
    Column(Modifier.fillMaxWidth().background(bg).padding(horizontal = 18.dp, vertical = 14.dp)) {
        if (fb != null) {
            val accent = when { fb.ok -> C.OkDark; learnNew -> C.PrimaryDark; else -> C.BadDark }
            Text(fb.title, fontSize = 20.sp, fontWeight = FontWeight.Black, color = accent)
            fb.answer?.let { Text(it, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = if (learnNew) C.PrimaryDark else C.BadDark) }
            fb.yours?.takeIf { it.isNotBlank() }?.let {
                Text("Twoja odpowiedź: $it", fontSize = 14.sp, color = C.Text, textDecoration = TextDecoration.LineThrough)
            }
            fb.note?.let { Text(it, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.Text) }
            fb.why?.takeIf { it.isNotBlank() }?.let { Text("💡 $it", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.Text, modifier = Modifier.padding(top = 4.dp)) }
            val w = fb.mnemonicWord
            if (w != null && app.ai.configured) {
                if (mnemonic == null) Text(
                    if (loading) "🦊 Wymyślam skojarzenie…" else "💡 Pomóż mi zapamiętać „${w.en}”",
                    color = C.Primary, fontWeight = FontWeight.Black, fontSize = 15.sp,
                    modifier = Modifier.padding(top = 8.dp).clickable(enabled = !loading) {
                        loading = true
                        scope.launch {
                            mnemonic = try { app.ai.send("Jesteś pomocnym nauczycielem angielskiego.", listOf(ChatMsg("user", Prompts.mnemonic(w.en, w.pl))), 200) } catch (e: Exception) { "⚠️ ${e.message}" }
                            loading = false
                        }
                    },
                ) else Text("🧠 $mnemonic", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.Text, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(12.dp))
            Btn3D(
                when { fb.ok -> "Dalej"; learnNew -> "Zapamiętam"; else -> "Rozumiem" }, Modifier.fillMaxWidth(),
                color = when { fb.ok -> C.Ok; learnNew -> C.Primary; else -> C.Bad },
                shadow = when { fb.ok -> C.OkDark; learnNew -> C.PrimaryDark; else -> C.BadDark },
            ) { lc.next() }
        } else if (footer.cardLabel != null) {
            Btn3D(footer.cardLabel!!, Modifier.fillMaxWidth()) { lc.cardNext() }
        } else {
            Btn3D("Sprawdź", Modifier.fillMaxWidth(), enabled = footer.ready) { footer.onCheck?.invoke() }
        }
    }
}

@Composable
private fun ExerciseView(app: AppController, lc: LessonController, ex: Ex, footer: FooterState, locked: Boolean) {
    val tts = app.platform.tts
    when (ex) {
        is Ex.Pick -> PickEx(app, lc, ex, footer, locked)
        is Ex.Mc -> ChoiceEx(app, lc, "Co znaczy to słowo?", ex.w.en, ex.opts.map { it.pl }, ex.opts.indexOf(ex.w), footer, locked,
            onResult = { ok -> lc.submit(ok, answer = ex.w.en + " – " + ex.w.pl, mnemonicWord = ex.w) })
        is Ex.Mcs -> ChoiceEx(app, lc, "Co znaczy to zdanie?", ex.s.en, ex.opts.map { it.pl }, ex.opts.indexOf(ex.s), footer, locked,
            onResult = { ok -> lc.submit(ok, answer = ex.s.pl) })
        is Ex.Type -> TypeEx(app, lc, ex, footer, locked)
        is Ex.Fill -> FillEx(app, lc, ex, footer, locked)
        is Ex.Build -> BuildEx(app, lc, ex, footer, locked)
        is Ex.Speak -> SpeakEx(app, lc, ex, footer)
        is Ex.Match -> MatchEx(app, lc, ex, footer)
        is Ex.Gq -> GqEx(app, lc, ex, footer, locked)
        is Ex.GCard -> {
            footer.cardLabel = "Dalej"
            Tag("📘 ${ex.topic.uppercase()} · ${ex.n}/${ex.of}")
            Title(stripTags(ex.card.h))
            RichText(ex.card.body)
            Spacer(Modifier.height(14.dp))
            ExampleList(app, ex.card.ex.map { it.en to it.pl })
        }
        is Ex.GMist -> {
            footer.cardLabel = "Zapamiętam"
            Tag("⚠️ CZĘSTY BŁĄD", C.BadDark)
            Title("Uważaj na to!")
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFFFECEC)).padding(12.dp)) {
                Text("❌ ${ex.m.bad}", color = C.BadDark, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, textDecoration = TextDecoration.LineThrough)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFE3FBEC)).padding(12.dp)) {
                Text("✅ ${ex.m.good}", color = C.OkDark, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
            Spacer(Modifier.height(14.dp))
            RichText(ex.m.why)
        }
        is Ex.GFun -> {
            footer.cardLabel = "Super!"
            Tag("💡 CIEKAWOSTKA", Color(0xFFD99A00))
            Title("Czy wiesz, że…?")
            FunBox(ex.text)
        }
        is Ex.SLine -> StoryLineEx(app, ex, footer)
        is Ex.Sq -> StoryQuestionEx(app, lc, ex, footer, locked)
        is Ex.PairEx -> PairExView(app, lc, ex, footer, locked)
    }
    // auto-odtwarzanie dla zadań z angielskim tekstem
    LaunchedEffect(lc.stepId) {
        delay(300)
        if (!app.audioOn) return@LaunchedEffect
        when (ex) {
            is Ex.Pick -> tts.speak(ex.w.en)
            is Ex.Mc -> tts.speak(ex.w.en)
            is Ex.Mcs -> tts.speak(ex.s.en)
            is Ex.Type -> if (ex.dictation) tts.speak(ex.w.en)
            is Ex.Build -> if (ex.listen) tts.speak(ex.s.en)
            is Ex.PairEx -> tts.speak(ex.target)
            else -> {}
        }
    }
}

@Composable
fun FunBox(html: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.FunBg).border(2.dp, C.FunBorder, RoundedCornerShape(18.dp)).padding(16.dp)) {
        Text("🦊", fontSize = 40.sp)
        Spacer(Modifier.width(12.dp))
        RichText(html, boldColor = Color(0xFFB67A00))
    }
}

@Composable
fun ExampleList(app: AppController, items: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (en, pl) ->
            OptionCard(Modifier.fillMaxWidth(), onClick = { app.platform.tts.speak(en) }) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (app.platform.tts.available) { Text("🔊", fontSize = 20.sp); Spacer(Modifier.width(12.dp)) }
                    Column {
                        Text(en, fontWeight = FontWeight.Black, fontSize = 16.sp, color = C.Text)
                        Text(pl, color = C.Muted, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Obrazek: uczeń widzi i słyszy angielskie słowo i wybiera obrazek (EN → obraz).
 * Opcje to same emoji, więc zadania nie da się rozwiązać bez zrozumienia angielskiego słowa.
 */
@Composable
private fun PickEx(app: AppController, lc: LessonController, ex: Ex.Pick, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    if (ex.tag == null) Tag("✨ SŁÓWKO")
    Title("Co to jest?")
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 18.dp)) {
        if (app.platform.tts.available) { SpeakerButton { app.platform.tts.speak(ex.w.en) }; Spacer(Modifier.width(14.dp)) }
        Text(ex.w.en, fontSize = 28.sp, fontWeight = FontWeight.Black, color = C.Text)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ex.opts.chunked(2).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { c, w ->
                    val i = r * 2 + c
                    OptionCard(Modifier.weight(1f), selected = sel == i, onClick = if (locked) null else ({ sel = i })) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                            Text(w.emoji, fontSize = 56.sp)
                        }
                    }
                }
            }
        }
    }
    footer.ready = sel >= 0
    footer.onCheck = { lc.submit(ex.opts[sel] == ex.w, answer = "${ex.w.emoji} ${ex.w.en} – ${ex.w.pl}", mnemonicWord = ex.w) }
}

@Composable
private fun ChoiceEx(
    app: AppController, lc: LessonController, title: String, en: String, opts: List<String>, right: Int,
    footer: FooterState, locked: Boolean, onResult: (Boolean) -> kotlin.Unit,
) {
    var sel by remember { mutableStateOf(-1) }
    Title(title)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 22.dp)) {
        if (app.platform.tts.available) { SpeakerButton { app.platform.tts.speak(en) }; Spacer(Modifier.width(14.dp)) }
        Text(en, fontSize = 24.sp, fontWeight = FontWeight.Black, color = C.Text)
    }
    OptionList(opts, sel, locked) { sel = it }
    footer.ready = sel >= 0
    footer.onCheck = { onResult(sel == right) }
}

@Composable
fun OptionList(opts: List<String>, sel: Int, locked: Boolean, onSelect: (Int) -> kotlin.Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        opts.forEachIndexed { i, o ->
            OptionCard(Modifier.fillMaxWidth(), selected = sel == i, onClick = if (locked) null else ({ onSelect(i) })) {
                Text(o, Modifier.padding(15.dp), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = if (sel == i) C.PrimaryDark else C.Text)
            }
        }
    }
}

@Composable
private fun TypeEx(app: AppController, lc: LessonController, ex: Ex.Type, footer: FooterState, locked: Boolean) {
    var text by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf<String?>(null) } // druga szansa: podpowiedź przy prawie dobrej odpowiedzi
    if (ex.dictation) {
        Tag("🎧 DYKTANDO")
        Title("Napisz, co słyszysz")
        ListenButtons(app, ex.w.en)
    } else {
        Title("Napisz po angielsku")
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 22.dp)) {
            if (ex.w.emoji.isNotEmpty()) { Text(ex.w.emoji, fontSize = 54.sp); Spacer(Modifier.width(12.dp)) }
            Text(ex.w.pl, fontSize = 26.sp, fontWeight = FontWeight.Black, color = C.Text)
        }
    }
    val check: () -> kotlin.Unit = {
        val v = normAnswer(text)
        val goods = (listOf(ex.w.en) + ex.w.alts).map { normAnswer(it) }
        val ans = ex.w.en + " – " + ex.w.pl
        val retry = hint != null
        when {
            v in goods -> lc.submit(
                true, speakOnOk = ex.w.en,
                grade = if (retry) Grade.HARD else Grade.GOOD, note = if (retry) "Dobrze – za drugim razem." else null,
            )
            goods.any { it.length > 3 && levenshtein(v, it) == 1 } ->
                lc.submit(true, note = "Mała literówka – poprawnie: ${ex.w.en}", speakOnOk = ex.w.en, grade = Grade.HARD)
            !retry && v.isNotEmpty() && goods.any { it.length >= 3 && levenshtein(v, it) <= 2 } ->
                hint = "Prawie! Spróbuj jeszcze raz. Podpowiedź: ${maskHint(ex.w.en)}"
            else -> lc.submit(false, answer = ans, yours = text.trim(), mnemonicWord = ex.w)
        }
    }
    hint?.let { Text("💡 $it", color = Color(0xFFB67A00), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.padding(bottom = 10.dp)) }
    OutlinedTextField(
        value = text, onValueChange = { if (!locked) text = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Wpisz po angielsku…") },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = C.Primary, unfocusedBorderColor = C.Line),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank() && !locked) check() }),
    )
    footer.ready = text.isNotBlank()
    footer.onCheck = { check() }
}

/** Podpowiedź: pierwsza litera każdego słowa, reszta jako podkreślenia („t____ y__”). */
private fun maskHint(en: String): String =
    en.split(" ").joinToString("  ") { w -> w.mapIndexed { i, c -> if (i == 0 || !c.isLetter()) c else '_' }.joinToString(" ") }

@Composable
fun ListenButtons(app: AppController, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 0.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
        SpeakerButton(110.dp) { app.platform.tts.speak(text) }
        Spacer(Modifier.width(14.dp))
        SpeakerButton(62.dp, "🐢") { app.platform.tts.speak(text, slow = true) }
    }
    Spacer(Modifier.height(16.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FillEx(app: AppController, lc: LessonController, ex: Ex.Fill, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    Title("Uzupełnij lukę")
    FoxBubble(ex.s.pl)
    val punct = ex.s.en.lastOrNull()?.takeIf { it in ".!?" }?.toString() ?: ""
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        ex.toks.forEachIndexed { i, t ->
            val last = i == ex.toks.lastIndex
            if (i == ex.blank) {
                Box(Modifier.widthIn(min = 84.dp).border(width = 0.dp, color = Color.Transparent).padding(bottom = 2.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (sel >= 0) ex.opts[sel] else " ", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = C.Primary)
                        Box(Modifier.width(84.dp).height(3.dp).background(C.Primary))
                    }
                }
                if (last && punct.isNotEmpty()) Text(punct, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            } else Text(t + if (last) punct else "", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = C.Text)
        }
    }
    Spacer(Modifier.height(16.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ex.opts.forEachIndexed { i, o ->
            OptionCard(selected = sel == i, radius = 14.dp, onClick = if (locked) null else ({ sel = i; app.platform.tts.speak(o) })) {
                Text(o, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
        }
    }
    footer.ready = sel >= 0
    footer.onCheck = { lc.submit(ex.opts[sel].equals(ex.ans, ignoreCase = true), answer = ex.s.en, speakOnOk = ex.s.en) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildEx(app: AppController, lc: LessonController, ex: Ex.Build, footer: FooterState, locked: Boolean) {
    val chosen = remember { mutableStateListOf<Int>() }
    var hint by remember { mutableStateOf<String?>(null) } // druga szansa: dobre słowa, zła kolejność
    if (ex.listen) {
        Title("Posłuchaj i ułóż zdanie")
        ListenButtons(app, ex.s.en)
    } else {
        Title("Przetłumacz to zdanie")
        FoxBubble(ex.s.pl)
    }
    hint?.let { Text("💡 $it", color = Color(0xFFB67A00), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp)) }
    // pole odpowiedzi
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chosen.forEachIndexed { k, i ->
            OptionCard(radius = 14.dp, onClick = if (locked) null else ({ chosen.removeAt(k); kotlin.Unit })) {
                Text(ex.tiles[i], Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(C.Line))
    Spacer(Modifier.height(20.dp))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ex.tiles.forEachIndexed { i, w ->
            val used = i in chosen
            OptionCard(radius = 14.dp, state = if (used) OptState.Gone else OptState.Normal,
                onClick = if (locked || used) null else ({ chosen.add(i); app.platform.tts.speak(w) })) {
                Text(w, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp,
                    color = if (used) Color.Transparent else C.Text)
            }
        }
    }
    footer.ready = chosen.isNotEmpty()
    footer.onCheck = {
        val mine = chosen.joinToString(" ") { ex.tiles[it] }
        val ok = mine.equals(ex.toks.joinToString(" "), ignoreCase = true)
        val retry = hint != null
        val sameWords = chosen.map { ex.tiles[it].lowercase() }.sorted() == ex.toks.map { it.lowercase() }.sorted()
        when {
            ok -> lc.submit(
                true, speakOnOk = ex.s.en,
                grade = if (retry) Grade.HARD else Grade.GOOD, note = if (retry) "Dobrze – za drugim razem." else null,
            )
            !retry && sameWords -> hint = "Dobre słowa, ale kolejność nie ta. Spróbuj jeszcze raz!"
            else -> lc.submit(false, answer = ex.s.en + if (ex.listen) " – " + ex.s.pl else "", yours = mine, speakOnOk = ex.s.en)
        }
    }
}

/** „Powiedz na głos” – z rozpoznawaniem mowy (jeśli dostępne) albo z samooceną. */
@Composable
private fun SpeakEx(app: AppController, lc: LessonController, ex: Ex.Speak, footer: FooterState) {
    var stage by remember { mutableStateOf(if (app.micOn) "mic" else "self") } // mic | listening | self | revealed
    var heard by remember { mutableStateOf<String?>(null) }
    footer.hidden = true
    Tag("🗣️ POWIEDZ NA GŁOS", C.Pink)
    Title("Powiedz to zdanie po angielsku")
    FoxBubble(ex.s.pl)
    when (stage) {
        "mic", "listening" -> {
            Text(if (stage == "listening") "Słucham… mów teraz 🎙️" else "Naciśnij mikrofon i powiedz całe zdanie.", color = C.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
            heard?.let { Text("Usłyszałem: „$it” – spróbuj jeszcze raz", color = C.BadDark, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp)) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(110.dp).clip(RoundedCornerShape(55.dp)).background(if (stage == "listening") C.Bad else C.Pink)
                        .clickable(enabled = stage == "mic") {
                            stage = "listening"
                            app.platform.stt.listen { results ->
                                if (results.isNullOrEmpty()) { stage = "mic"; heard = "(nic nie usłyszałem)"; return@listen }
                                val best = results.maxBy { speechScore(ex.s.en, it) }
                                val score = speechScore(ex.s.en, best)
                                if (score >= 0.8) {
                                    lc.submit(true, note = "Usłyszałem: „$best”", speakOnOk = null)
                                } else if (heard != null) {
                                    // druga nieudana próba – pokazujemy wzór i zapisujemy błąd
                                    lc.submit(false, answer = ex.s.en, yours = best, soft = true)
                                } else { heard = best; stage = "mic" }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { Text("🎤", fontSize = 48.sp) }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text("🔊 Posłuchaj wzoru", color = C.Blue, fontWeight = FontWeight.Black, modifier = Modifier.clickable { app.platform.tts.speak(ex.s.en) })
                Spacer(Modifier.weight(1f))
                Text("Oceń sam", color = C.Muted, fontWeight = FontWeight.Black, modifier = Modifier.clickable { stage = "self" })
            }
        }
        "self" -> {
            Text("Powiedz całe zdanie na głos – nawet cicho. Potem sprawdź i oceń się uczciwie.", color = C.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 14.dp))
            GhostBtn("👀 Pokaż odpowiedź", Modifier.fillMaxWidth()) { app.platform.tts.speak(ex.s.en); stage = "revealed" }
        }
        "revealed" -> {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFE3FBEC)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                SpeakerButton { app.platform.tts.speak(ex.s.en) }
                Spacer(Modifier.width(12.dp))
                Text(ex.s.en, fontSize = 18.sp, fontWeight = FontWeight.Black, color = C.Text)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn3D("Pomyliłem się", Modifier.weight(1f), color = C.Bad, shadow = C.BadDark, upper = false) {
                    footer.hidden = false; lc.submit(false, answer = ex.s.en, soft = true, why = "Powtórz zdanie jeszcze raz na głos – wróci w powtórce.")
                }
                Btn3D("Powiedziałem dobrze", Modifier.weight(1f), color = C.Ok, shadow = C.OkDark, upper = false) {
                    footer.hidden = false; lc.submit(true)
                }
            }
        }
    }
    if (lc.feedback != null) footer.hidden = false
}

@Composable
private fun MatchEx(app: AppController, lc: LessonController, ex: Ex.Match, footer: FooterState) {
    val left = remember { ex.pairs.shuffled() }
    val right = remember { ex.pairs.shuffled() }
    var selL by remember { mutableStateOf<String?>(null) }
    var selR by remember { mutableStateOf<String?>(null) }
    val gone = remember { mutableStateListOf<String>() }
    val missed = remember { mutableStateListOf<String>() }
    var wrong by remember { mutableStateOf<Pair<String, String>?>(null) }
    footer.hidden = true
    val unit = app.course!!.units[ex.ui]
    fun keyOf(en: String) = pl.lisio.app.logic.Memory.keyWord(app.st.level, ex.ui, unit.words.indexOfFirst { it.en == en })
    LaunchedEffect(selL, selR) {
        val l = selL; val r = selR
        if (l != null && r != null) {
            if (l == r) {
                if (l !in missed) lc.markMatch(keyOf(l), true)
                gone += l; selL = null; selR = null
                if (gone.size == ex.pairs.size) { delay(350); footer.hidden = false; lc.submit(true, markKey = false) }
            } else {
                if (l !in missed) { missed += l; lc.markMatch(keyOf(l), false) }
                lc.matchMistake()
                wrong = l to r; selL = null; selR = null
                delay(500); wrong = null
            }
        }
    }
    Title("Połącz pary")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            left.forEach { w ->
                val st = when { w.en in gone -> OptState.Gone; wrong?.first == w.en -> OptState.Wrong; else -> OptState.Normal }
                OptionCard(Modifier.fillMaxWidth().heightIn(min = 56.dp), selected = selL == w.en, state = st, onClick = { selL = w.en; app.platform.tts.speak(w.en) }) {
                    Text(w.en, Modifier.fillMaxWidth().padding(12.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            right.forEach { w ->
                val st = when { w.en in gone -> OptState.Gone; wrong?.second == w.en -> OptState.Wrong; else -> OptState.Normal }
                OptionCard(Modifier.fillMaxWidth().heightIn(min = 56.dp), selected = selR == w.en, state = st, onClick = { selR = w.en }) {
                    Text(w.pl, Modifier.fillMaxWidth().padding(12.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun GqEx(app: AppController, lc: LessonController, ex: Ex.Gq, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    if (ex.tag == null) Tag("✏️ SPRAWDŹ SIĘ")
    val shown = if (sel >= 0 && "___" in ex.q) ex.q.replace("___", "[ ${ex.opts[sel]} ]") else ex.q
    Title(shown)
    OptionList(ex.opts, sel, locked) { sel = it }
    footer.ready = sel >= 0
    val full = if ("___" in ex.q) ex.q.replace("___", ex.ans) else ex.ans
    val speakable = "___" in ex.q && !Regex("[ąćęłńóśźż:(]", RegexOption.IGNORE_CASE).containsMatchIn(ex.q)
    footer.onCheck = { lc.submit(ex.opts[sel] == ex.ans, answer = full, why = ex.why, speakOnOk = if (speakable) full else null) }
}

@Composable
private fun ChatBubbles(app: AppController, ui: Int, n: Int, dim: Boolean) {
    val story = app.course!!.units[ui].story
    val ids = story.who.map { it.id }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        story.lines.take(n).forEachIndexed { i, ln ->
            val sp = story.who.firstOrNull { it.id == ln.who } ?: story.who.first()
            val right = ids.indexOf(ln.who) % 2 == 1
            var tr by remember(i) { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (right) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Bottom) {
                if (!right) { Text(sp.emoji, fontSize = 32.sp); Spacer(Modifier.width(8.dp)) }
                Column(
                    Modifier.widthIn(max = 270.dp).clip(RoundedCornerShape(16.dp)).background(if (right) C.PrimaryLight else Color.White)
                        .border(2.dp, if (right) Color(0xFFDCD5FF) else C.Line, RoundedCornerShape(16.dp))
                        .clickable { tr = !tr; app.platform.tts.speak(ln.en, pitch = sp.pitch) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(sp.name, fontSize = 11.sp, color = C.Muted, fontWeight = FontWeight.Black)
                    Text(ln.en, fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, color = if (dim) C.Muted else C.Text)
                    if (tr) Text(ln.pl, fontSize = 13.5.sp, color = C.Muted, fontWeight = FontWeight.Bold)
                }
                if (right) { Spacer(Modifier.width(8.dp)); Text(sp.emoji, fontSize = 32.sp) }
            }
        }
    }
}

@Composable
private fun StoryLineEx(app: AppController, ex: Ex.SLine, footer: FooterState) {
    val story = app.course!!.units[ex.ui].story
    footer.cardLabel = "Dalej"
    Tag("📖 HISTORYJKA · ${story.title.uppercase()}", Color(0xFF22B455))
    Spacer(Modifier.height(10.dp))
    ChatBubbles(app, ex.ui, ex.n, dim = false)
    Text("Dotknij dymka, aby zobaczyć tłumaczenie lub odsłuchać ponownie.", color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
    LaunchedEffect(ex) {
        delay(250)
        val ln = story.lines[ex.n - 1]
        val pitch = story.who.firstOrNull { it.id == ln.who }?.pitch ?: 1f
        if (app.audioOn) app.platform.tts.speak(ln.en, pitch = pitch)
    }
}

@Composable
private fun StoryQuestionEx(app: AppController, lc: LessonController, ex: Ex.Sq, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    Tag("📖 PYTANIE DO HISTORYJKI", Color(0xFF22B455))
    Spacer(Modifier.height(10.dp))
    ChatBubbles(app, ex.ui, ex.n, dim = true)
    Spacer(Modifier.height(18.dp))
    Title(ex.q)
    OptionList(ex.opts, sel, locked) { sel = it }
    footer.ready = sel >= 0
    footer.onCheck = { lc.submit(ex.opts[sel] == ex.ans, answer = ex.ans, soft = true) }
}

@Composable
private fun PairExView(app: AppController, lc: LessonController, ex: Ex.PairEx, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    Tag("👂 WYMOWA · ${ex.group.sound.uppercase()}", C.Blue)
    Title("Które słowo słyszysz?")
    ListenButtons(app, ex.target)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(ex.pair.a to ex.pair.aPl, ex.pair.b to ex.pair.bPl).forEachIndexed { i, (en, pl) ->
            OptionCard(Modifier.weight(1f), selected = sel == i, onClick = if (locked) null else ({ sel = i })) {
                Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(en, fontSize = 24.sp, fontWeight = FontWeight.Black, color = C.Text)
                    Text(pl, fontSize = 14.sp, color = C.Muted, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    footer.ready = sel >= 0
    footer.onCheck = {
        val ok = (sel == 0) == ex.targetIsA
        lc.submit(ok, answer = "${ex.target} (${if (ex.targetIsA) ex.pair.aPl else ex.pair.bPl})", why = stripTags(ex.group.tip), markKey = false)
    }
}

@Composable
fun DoneScreen(app: AppController, r: LessonResult) {
    Column(
        Modifier.fillMaxSize().background(Color.White).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text("🦊", fontSize = 100.sp)
        Text(r.title, fontSize = 28.sp, fontWeight = FontWeight.Black, color = C.Orange, textAlign = TextAlign.Center)
        Text(r.sub, color = C.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, bottom = 20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("XP", "+${r.xp}", C.Orange, Modifier.weight(1f))
            StatTile("TRAFNOŚĆ", "${r.accuracy}%", C.Ok, Modifier.weight(1f))
            StatTile("CZAS", "${r.seconds / 60}:${(r.seconds % 60).toString().padStart(2, '0')}", C.Blue, Modifier.weight(1f))
        }
        if (r.cando.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            SectionCard {
                Text("Teraz potrafisz:", fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.padding(bottom = 6.dp))
                r.cando.forEach { Text("✅ $it", fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(vertical = 3.dp)) }
            }
        }
        Spacer(Modifier.height(24.dp))
        // planer dnia: od razu proponujemy kolejny najlepszy krok
        val p = remember { app.plan() }
        val c = app.course
        val nextLabel = when (p) {
            is Plan.Review -> "Dalej: powtórka (${p.due})"
            is Plan.Lesson -> "Dalej: ${c?.units?.getOrNull(p.unit)?.title ?: "lekcja"} · ${LESSON_NAMES[p.lesson]}"
            Plan.Rest -> null
            Plan.LevelDone -> "Dalej: powtórka"
        }
        if (nextLabel != null) {
            Btn3D(nextLabel, Modifier.fillMaxWidth(), upper = false) { app.startPlan(p) }
            Spacer(Modifier.height(10.dp))
            GhostBtn("Wróć do ścieżki", Modifier.fillMaxWidth()) { app.goHome() }
        } else {
            Text("🌱 Na dziś wystarczy nowego materiału – mózg utrwala go w czasie odpoczynku. Wróć jutro albo poćwicz słuchanie.",
                color = C.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 14.dp))
            Btn3D("Dalej", Modifier.fillMaxWidth()) { app.goHome() }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).border(2.dp, color, RoundedCornerShape(16.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, Modifier.fillMaxWidth().background(color).padding(4.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text(value, Modifier.padding(vertical = 10.dp), color = color, fontSize = 22.sp, fontWeight = FontWeight.Black)
    }
}
