package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.Streak
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.*

@Composable
fun HomeScreen(app: AppController) {
    app.store.version // subscribe to state changes
    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        TopBar(app)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (app.tab) {
                Tab.Learn -> PathTab(app)
                Tab.Train -> ScrollTab { TrainTab(app) }
                Tab.Grammar -> ScrollTab { GrammarTab(app) }
                Tab.Words -> ScrollTab { WordsTab(app) }
                Tab.Profile -> ScrollTab { ProfileTab(app) }
            }
        }
        BottomBar(app)
    }
}

@Composable
private fun ScrollTab(content: @Composable ColumnScope.() -> kotlin.Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), content = content)
}

@Composable
private fun TopBar(app: AppController) {
    val st = app.st
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("🇬🇧", fontSize = 26.sp)
        Spacer(Modifier.width(6.dp))
        Pill(st.level, C.Primary)
        Spacer(Modifier.weight(1f))
        Text("🔥 ${st.streak}", fontWeight = FontWeight.Black, fontSize = 17.sp, color = Color(0xFFFF8C1A))
        if (st.freezes > 0) { Spacer(Modifier.width(8.dp)); Text("🧊${st.freezes}", fontWeight = FontWeight.Black, fontSize = 15.sp, color = C.Blue) }
        Spacer(Modifier.width(18.dp))
        Text("💎 ${st.xp}", fontWeight = FontWeight.Black, fontSize = 17.sp, color = C.Blue)
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(C.Line))
}

@Composable
private fun BottomBar(app: AppController) {
    val due = app.dueCount()
    Box(Modifier.fillMaxWidth().height(2.dp).background(C.Line))
    Row(Modifier.fillMaxWidth().background(Color.White)) {
        Tab.entries.forEach { t ->
            val on = app.tab == t
            Column(
                Modifier.weight(1f).clickable { app.tab = t }.padding(top = 8.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box {
                    Text(t.icon, fontSize = 22.sp, modifier = Modifier.alpha(if (on) 1f else 0.45f))
                    if (t == Tab.Train && due > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-4).dp)) {
                        Pill(if (due > 99) "99+" else "$due", C.Bad)
                    }
                }
                Text(stringResource(t.label), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (on) C.Primary else C.Muted)
            }
        }
    }
}

@Composable
private fun LevelChips(app: AppController) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LEVELS.forEach { l ->
            val on = l.id == app.st.level
            Column(
                Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) C.PrimaryLight else Color.White)
                    .border(2.dp, if (on) C.Primary else C.Line, RoundedCornerShape(14.dp))
                    .clickable { app.store.update { level = l.id } }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(l.id, fontWeight = FontWeight.Black, fontSize = 17.sp, color = if (on) C.Primary else if (l.ready) C.Text else C.Muted)
                Text(stringResource(if (l.ready) l.name else Res.string.level_soon), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = C.Muted)
            }
        }
    }
}

// ============================ PATH ============================
@Composable
private fun PathTab(app: AppController) {
    val course = app.course
    var sheet by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val listState = rememberLazyListState()
    if (course == null) {
        ScrollTab {
            LevelChips(app)
            SoonBox("🚧", "Poziom ${app.st.level}", "Ten poziom jest w przygotowaniu. Na razie ćwicz A1!") {
                Btn3D("Wróć do A1", Modifier.fillMaxWidth()) { app.store.update { level = "A1" } }
            }
        }
        return
    }
    val fo = app.firstOpen()
    // scroll to the current unit; at the very beginning stay at the top (placement test card)
    LaunchedEffect(Unit) { fo?.takeIf { it.first > 0 }?.let { listState.scrollToItem(it.first + 1) } }
    Column(Modifier.fillMaxSize()) {
    // planner card always visible above the path (the list scrolls to the current unit)
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) { PlanCards(app) }
    LazyColumn(state = listState, contentPadding = PaddingValues(16.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
        item { PathHeader(app) }
        itemsIndexed(course.units) { ui, u ->
            val color = C.UnitColors[ui % C.UnitColors.size]
            Column(Modifier.fillMaxWidth().padding(bottom = 26.dp)) {
                u.sec?.let { SectionDivider(it) }
                val locked = !app.available(ui, 0)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (locked) Color(0xFFC9C9D6) else color).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("CZĘŚĆ ${ui + 1}", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.Black)
                        Text(u.title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black)
                        Text(u.desc, color = Color.White, fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniChip("📘 ${u.gram.topic}") { app.screen = Screen.Reader(ui) }
                            if (u.role != null) MiniChip("💬 Rozmowa") { app.screen = Screen.Chat(ui) }
                        }
                    }
                    Text(u.icon, fontSize = 38.sp)
                }
                val side = if (ui % 2 == 0) 1 else -1
                val offsets = listOf(0, 44, 70, 70, 44, 0, -30)
                Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    for (l in 0..LESSONS_PER_UNIT) {
                        val trophy = l == LESSONS_PER_UNIT
                        val done = if (trophy) app.unitDone(ui) else app.isDone(ui, l)
                        val cur = !trophy && fo == ui to l
                        val open = !trophy && app.available(ui, l)
                        val (bg, sh, icon) = when {
                            done -> Triple(C.Gold, C.GoldDark, if (trophy) "🏆" else "✓")
                            cur || open -> Triple(color, Color.Black.copy(alpha = 0.22f), LESSON_ICONS[l])
                            else -> Triple(Color(0xFFE3E3EC), Color(0xFFCACAD8), if (trophy) "🏆" else "🔒")
                        }
                        Box(Modifier.offset(x = (offsets[l] * side).dp), contentAlignment = Alignment.TopCenter) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (cur) Box(Modifier.offset(y = (-6).dp).clip(RoundedCornerShape(10.dp)).border(2.dp, C.Line, RoundedCornerShape(10.dp)).background(Color.White).padding(horizontal = 10.dp, vertical = 3.dp)) {
                                    Text("START", color = color, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                }
                                Box(Modifier.size(width = 72.dp, height = 73.dp)) {
                                    Box(Modifier.size(72.dp, 66.dp).offset(y = 7.dp).clip(CircleShape).background(sh))
                                    Box(
                                        Modifier.size(72.dp, 66.dp).clip(CircleShape).background(bg).clickable {
                                            when {
                                                trophy -> app.showToast(if (done) text(Res.string.path_unit_done) else text(Res.string.path_trophy_locked, LESSONS_PER_UNIT))
                                                !open && !done -> app.showToast(text(Res.string.path_lesson_locked))
                                                else -> sheet = ui to l
                                            }
                                        },
                                        contentAlignment = Alignment.Center,
                                    ) { Text(icon, fontSize = 28.sp, color = Color.White, fontWeight = FontWeight.Black) }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { SoonBox("🎓", "Koniec poziomu A1", "Następny poziom: A2 – wkrótce!") {} }
    }
    }
    sheet?.let { (ui, l) ->
        val u = course.units[ui]
        val done = app.isDone(ui, l)
        // soft new material limit: warn, but do not block
        val limitNote = if (!done && l in 1..2 && app.overNewLimit())
            "\n\n" + pluralStringResource(Res.plurals.sheet_new_limit, app.newToday(), app.newToday(), app.st.newPerDay)
        else ""
        val body = stringResource(Res.string.sheet_body, l + 1, LESSONS_PER_UNIT, stringResource(LESSON_DESC[l]))
        val xpInfo = stringResource(if (done) Res.string.sheet_xp_replay else Res.string.sheet_xp_new)
        AlertDialog(
            onDismissRequest = { sheet = null },
            title = { Text("${LESSON_ICONS[l]} ${u.title} · ${stringResource(LESSON_NAMES[l])}", fontWeight = FontWeight.Black) },
            text = { Text("$body\n\n$xpInfo$limitNote") },
            confirmButton = { TextButton({ sheet = null; app.startLesson(ui, l) }) { Text(stringResource(if (done) Res.string.sheet_repeat else Res.string.sheet_start), fontWeight = FontWeight.Black) } },
            dismissButton = { if (l != 0) TextButton({ sheet = null; app.screen = Screen.Reader(ui) }) { Text(stringResource(Res.string.sheet_grammar)) } },
        )
    }
}

@Composable
private fun PathHeader(app: AppController) {
    val st = app.st
    Column {
        LevelChips(app)
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🎯", fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                ProgressBar(st.dayXp.toFloat() / st.goal, Modifier.weight(1f), color = C.Orange, height = 14.dp)
                Spacer(Modifier.width(10.dp))
                Text("${st.dayXp}/${st.goal} XP", fontWeight = FontWeight.ExtraBold)
            }
        }
        if (!st.placementDone && st.done.isEmpty()) {
            ActionCard("🎯", "Znasz już trochę angielskiego?", "Zrób 3-minutowy test i zacznij od odpowiedniej części", C.Teal) { app.startSession(SessionKind.PLACEMENT) }
        }
        val c = app.course!!
        val total = c.units.size * LESSONS_PER_UNIT
        val doneCount = c.units.indices.sumOf { ui -> (0 until LESSONS_PER_UNIT).count { app.isDone(ui, it) } }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            Text("Postęp ${st.level}", color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            ProgressBar(doneCount.toFloat() / total, Modifier.weight(1f), color = C.Primary, height = 8.dp)
            Spacer(Modifier.width(10.dp))
            Text("$doneCount/$total", color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
    }
}

/** Daily planner: a single "Learn" button plus a small review card when items are due below the threshold. */
@Composable
private fun PlanCards(app: AppController) {
    val c = app.course ?: return
    Column {
        val due = app.dueCount()
        when (val p = app.plan()) {
            is Plan.Review -> ActionCard("🔁", "Ucz się: najpierw powtórka", "${elements(p.due)} czeka – utrwal, zanim zapomnisz", C.Primary) { app.startPlan(p) }
            is Plan.Lesson -> ActionCard(
                "▶️", stringResource(Res.string.plan_lesson_title, c.units[p.unit].title, stringResource(LESSON_NAMES[p.lesson])),
                if (p.warmUp > 0) pluralStringResource(Res.plurals.plan_lesson_warm_up, p.warmUp, p.warmUp) else stringResource(LESSON_DESC[p.lesson]),
                C.Primary,
            ) { app.startPlan(p) }
            Plan.Rest -> SectionCard(onClick = { app.startPlan(p) }) {
                Text("🌱 Na dziś wystarczy nowego materiału", fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("Poznałeś dziś ${app.newToday()} nowych elementów. Mózg utrwala je w czasie odpoczynku – wróć jutro albo poćwicz słuchanie.",
                    color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Plan.LevelDone -> SectionCard(onClick = { app.startPlan(p) }) {
                Text("🎓 Poziom ukończony", fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("Powtarzaj, żeby nie zapomnieć – system podpowie, kiedy.", color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        if (due in 1 until Planner.REVIEW_FIRST) SectionCard(onClick = { app.startSession(SessionKind.REVIEW) }) {
            Text("🔁 Powtórka dnia: ${elements(due)}", fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
    }
}

/** Polish plural of "element": „1 element”, „3 elementy”, „5 elementów”. */
private fun elements(n: Int): String = "$n " + when {
    n == 1 -> "element"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "elementy"
    else -> "elementów"
}

@Composable
private fun ActionCard(icon: String, title: String, sub: String, color: Color, onClick: () -> kotlin.Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.8f)))).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 30.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
            Text(sub, color = Color.White.copy(alpha = 0.92f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Text("›", color = Color.White, fontSize = 26.sp)
    }
}

@Composable
private fun MiniChip(text: String, onClick: () -> kotlin.Unit) {
    Text(text, Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.22f)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
        color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1)
}

@Composable
fun SectionDivider(text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(2.dp).background(C.Line))
        Text(text, Modifier.padding(horizontal = 10.dp), color = C.Muted, fontWeight = FontWeight.Black, fontSize = 14.sp)
        Box(Modifier.weight(1f).height(2.dp).background(C.Line))
    }
}

@Composable
private fun SoonBox(icon: String, title: String, text: String, extra: @Composable () -> kotlin.Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(18.dp)).border(2.dp, C.Line, RoundedCornerShape(18.dp)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 48.sp)
        Text(title, fontWeight = FontWeight.Black, fontSize = 20.sp, textAlign = TextAlign.Center)
        Text(text, color = C.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        extra()
    }
}

// ============================ PRACTICE ============================
@Composable
private fun TrainTab(app: AppController) {
    val course = app.course
    if (course == null) { LevelChips(app); Text("🚧 Ten poziom jest w przygotowaniu", color = C.Muted); return }
    val st = app.st
    val now = app.now()
    val wordKeys = Memory.levelKeys(st, course).filter { it.startsWith("w|") }
    val cnt = IntArray(5)
    wordKeys.forEach { cnt[Memory.strength(st, it, now)]++ }
    val tot = maxOf(1, wordKeys.size)
    Title("🏋️ Trening")
    SectionCard {
        Row { Text("Twoja pamięć słówek", fontWeight = FontWeight.Black); Spacer(Modifier.weight(1f)); Text("${wordKeys.size} poznanych", color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
        Spacer(Modifier.height(10.dp))
        val colors = mapOf(4 to C.Ok, 3 to C.Teal, 2 to C.Orange, 1 to C.Bad)
        Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(99.dp)).background(C.Line)) {
            listOf(4, 3, 2, 1).forEach { s -> if (cnt[s] > 0) Box(Modifier.weight(cnt[s].toFloat() / tot).fillMaxHeight().background(colors.getValue(s))) }
            val rest = tot - (1..4).sumOf { cnt[it] }
            if (rest > 0 || wordKeys.isEmpty()) Box(Modifier.weight(maxOf(rest, 1).toFloat() / tot).fillMaxHeight())
        }
        Spacer(Modifier.height(8.dp))
        Text("🟩 Mocne ${cnt[4]}   🟦 Dobre ${cnt[3]}   🟧 Słabną ${cnt[2]}   🟥 Do powtórki ${cnt[1]}", fontSize = 12.5.sp, color = C.Muted, fontWeight = FontWeight.ExtraBold)
    }
    val due = app.dueCount()
    val mis = app.mistakeCount()
    TrainCard("🔁", "Powtórka dnia", if (due > 0) "$due do powtórki – system wie, co zaraz zapomnisz" else "Nic nie czeka – poćwicz najsłabsze elementy", due) { app.startSession(SessionKind.REVIEW) }
    TrainCard("❌", "Popraw błędy", if (mis > 0) "$mis do poprawienia" else "Brak błędów do poprawy 🎉", mis) { app.startSession(SessionKind.MISTAKES) }
    if (app.audioOn) TrainCard("👂", "Trening wymowy", "Pary słów trudne dla Polaków: ship/sheep, think/sink…", 0) { app.startSession(SessionKind.PAIRS) }
    if (app.audioOn) TrainCard("🎧", "Trening słuchu", "Rozumienie ze słuchu i dyktando", 0) { app.startSession(SessionKind.LISTEN) }
    if (st.speak) TrainCard("🗣️", "Trening mówienia", if (app.micOn) "Mów do mikrofonu – aplikacja sprawdzi wymowę" else "Mów na głos całe zdania – to wzmacnia pamięć", 0) { app.startSession(SessionKind.SPEAK) }
    TrainCard("🔀", "Gramatyka mieszana", "Pytania z różnych tematów naraz – uczysz się je rozróżniać", 0) { app.startSession(SessionKind.GRAMMAR) }
    Spacer(Modifier.height(8.dp))
    Text("Z AI", fontWeight = FontWeight.Black, fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(bottom = 8.dp))
    val fo = app.firstOpen()?.first ?: 0
    TrainCard("💬", "Rozmowa w scence", "Porozmawiaj z AI: ${course.units[fo].role?.pl ?: course.units[fo].title}", 0) { app.screen = Screen.Chat(fo) }
    TrainCard("✍️", "Napisz o sobie", course.units[fo].write?.p ?: "Krótkie wypracowanie", 0) { app.screen = Screen.Write(fo) }
    if (!app.ai.configured) Text("Rozmowy i poprawianie tekstów wymagają klucza API – dodasz go w Profilu.", color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    WhyItWorks()
}

@Composable
private fun TrainCard(icon: String, title: String, sub: String, badge: Int, onClick: () -> kotlin.Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 30.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            if (badge > 0) Pill(if (badge > 99) "99+" else "$badge", C.Bad) else Text("›", fontSize = 24.sp, color = C.Muted)
        }
    }
}

@Composable
private fun WhyItWorks() {
    var open by remember { mutableStateOf(false) }
    SectionCard(onClick = { open = !open }) {
        Text("🧠 Dlaczego to działa? ${if (open) "▲" else "▼"}", fontWeight = FontWeight.Black, fontSize = 16.sp)
        if (open) {
            val items = listOf(
                "Rozłożone powtórki" to "Aplikacja śledzi każde słowo i podsuwa je tuż przed zapomnieniem – za każdym razem z dłuższą przerwą (1, 2, 4, 7, 15, 30 dni…).",
                "Przypominanie zamiast czytania" to "Samodzielne wydobycie słowa z pamięci utrwala je mocniej. Im lepiej znasz słowo, tym trudniejsze zadanie: od obrazka, przez wpisywanie, po dyktando.",
                "Mówienie na głos" to "Słowa wypowiedziane na głos zapamiętujemy lepiej niż przeczytane po cichu (efekt produkcji).",
                "Mieszanie tematów" to "Przeplatanie zagadnień w kolejnych sesjach uczy je rozróżniać i daje trwalsze efekty.",
                "Zwroty w kontekście" to "Historyjki i rozmowy uczą całych zwrotów, nie tylko pojedynczych słów.",
            )
            items.forEach { (h, t) ->
                Text(h, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 10.dp))
                Text(t, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = C.Text)
            }
        }
    }
}

// ============================ GRAMMAR / WORDS ============================
@Composable
private fun GrammarTab(app: AppController) {
    val course = app.course ?: run { Text("🚧 Ten poziom jest w przygotowaniu", color = C.Muted); return }
    Title("📘 Gramatyka ${app.st.level}")
    Text("Wszystkie tematy: objaśnienia, przykłady z wymową, częste błędy i ciekawostki.", color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
    course.units.forEachIndexed { ui, u ->
        u.sec?.let { SectionDivider(it) }
        val color = C.UnitColors[ui % C.UnitColors.size]
        Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).border(2.dp, C.Line, RoundedCornerShape(14.dp))
                .clickable { app.screen = Screen.Reader(ui) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(6.dp).height(64.dp).background(color))
            Text(u.icon, fontSize = 28.sp, modifier = Modifier.padding(horizontal = 12.dp))
            Column(Modifier.weight(1f)) {
                Text("Część ${ui + 1} · ${u.title}", color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                Text(u.gram.topic, fontWeight = FontWeight.Black, fontSize = 17.sp)
            }
            Text(if (app.isDone(ui, 0)) "✅" else "›", fontSize = 20.sp, color = C.Muted, modifier = Modifier.padding(end = 12.dp))
        }
    }
}

@Composable
private fun WordsTab(app: AppController) {
    val course = app.course ?: run { Text("🚧 Ten poziom jest w przygotowaniu", color = C.Muted); return }
    val st = app.st
    val now = app.now()
    Title("Słówka ${st.level}")
    Text("Paski pokazują, jak mocno pamiętasz słowo. Słabnące słówka trafiają do Powtórki dnia.", color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
    course.units.forEachIndexed { ui, u ->
        var open by remember(ui) { mutableStateOf(false) }
        val known = u.words.indices.count { st.mem[Memory.keyWord(st.level, ui, it)] != null }
        SectionCard(onClick = { open = !open }) {
            Row {
                Text("${u.icon} ${u.title}", fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text("$known/${u.words.size}  ${if (open) "▲" else "▼"}", color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
            if (open) u.words.forEachIndexed { wi, w ->
                val s = Memory.strength(st, Memory.keyWord(st.level, ui, wi), now)
                Row(Modifier.fillMaxWidth().clickable { app.platform.tts.speak(w.en) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(w.emoji.ifEmpty { "📝" }, fontSize = 26.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(w.en, fontWeight = FontWeight.Black, fontSize = 17.sp)
                        Text(w.pl, color = C.Muted, fontSize = 14.sp)
                    }
                    if (s > 0) StrengthBars(s) else Pill("nowe", C.PrimaryLight, C.Primary)
                }
            }
        }
    }
}

// ============================ PROFILE ============================
@Composable
private fun ProfileTab(app: AppController) {
    val st = app.st
    var confirmReset by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf(st.apiKey) }
    val reminderTitle = stringResource(Res.string.reminder_title)
    val reminderBody = stringResource(Res.string.reminder_body)
    Title("🦊 Twój profil")
    val stats = listOf(
        "🔥" to "${st.streak}" to "dni z rzędu", "💎" to "${st.xp}" to "punktów XP",
        "📚" to "${st.lessons}" to "lekcji", "🔁" to "${st.sessions}" to "treningów",
        "🧠" to "${st.mem.keys.count { it.startsWith("w|") }}" to "słówek", "📘" to "${st.done.count { it.endsWith("|0") }}" to "tematów gramatyki",
    )
    stats.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
            row.forEach { (a, label) ->
                Row(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).border(2.dp, C.Line, RoundedCornerShape(16.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.first, fontSize = 26.sp)
                    Spacer(Modifier.width(10.dp))
                    Column { Text(a.second, fontWeight = FontWeight.Black, fontSize = 21.sp); Text(label, color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    LearningStats(app)
    SectionCard {
        ChoiceRow("🎯 Cel dnia (XP)", null, listOf(10, 20, 30, 50), st.goal) { g -> app.store.update { goal = g } }
        ChoiceRow("🌱 Nowe elementy dziennie", "Ile nowych słów, zdań i pytań planer proponuje na dzień", listOf(15, 30, 50), st.newPerDay) { n ->
            app.store.update { newPerDay = n }
        }
        SettingRow("❤️ Serca w lekcjach", "Wyłącz, jeśli błędy mają nie przerywać lekcji", st.hearts) { v -> app.store.update { hearts = v } }
        SettingRow("🔔 Dźwięki", null, st.sound) { v -> app.store.update { sound = v } }
        SettingRow("🎧 Ćwiczenia ze słuchu", if (app.platform.tts.available) null else "Lektor niedostępny", st.audio && app.platform.tts.available) { v -> app.store.update { audio = v } }
        SettingRow("🗣️ Ćwiczenia mówienia", "Wyłącz, gdy nie możesz mówić na głos", st.speak) { v -> app.store.update { speak = v } }
        SettingRow("🎤 Sprawdzaj wymowę mikrofonem", if (app.platform.stt.available) "Rozpoznawanie mowy w ćwiczeniach mówienia" else "Niedostępne na tym urządzeniu", st.useMic && app.platform.stt.available) { v -> app.store.update { useMic = v } }
        SettingRow("⏰ Codzienne przypomnienie", if (app.platform.reminders.available) "Codziennie o ${st.reminderHour}:00" else "Niedostępne", st.reminder) { v ->
            app.store.update { reminder = v }; app.applyReminder(reminderTitle, reminderBody)
        }
        if (st.reminder) Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(8, 12, 16, 17, 18, 19, 20).forEach { h ->
                val on = st.reminderHour == h
                Text("$h:00", Modifier.clip(RoundedCornerShape(10.dp)).border(2.dp, if (on) C.Primary else C.Line, RoundedCornerShape(10.dp))
                    .clickable { app.store.update { reminderHour = h }; app.applyReminder(reminderTitle, reminderBody) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    fontWeight = FontWeight.ExtraBold, color = if (on) C.Primary else C.Text)
            }
        }
        SettingRow("🔓 Tryb testowy", "Wszystkie lekcje odblokowane", st.unlockAll) { v -> app.store.update { unlockAll = v } }
    }
    SectionCard {
        Text("🤖 Klucz API Claude (rozmowy z AI)", fontWeight = FontWeight.Black)
        Text("Klucz zostaje tylko na tym urządzeniu. Do publikacji w sklepie potrzebny będzie własny serwer.", color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
        OutlinedTextField(keyDraft, { keyDraft = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("sk-ant-…") }, visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(8.dp))
        Btn3D(if (st.apiKey.isBlank()) "Zapisz klucz" else "Zaktualizuj klucz", Modifier.fillMaxWidth(), upper = false) {
            app.store.update { apiKey = keyDraft.trim() }; app.showToast(text(Res.string.toast_saved))
        }
    }
    GhostBtn("🎯 Zrób test poziomujący", Modifier.fillMaxWidth()) { app.startSession(SessionKind.PLACEMENT) }
    Spacer(Modifier.height(10.dp))
    GhostBtn("Zacznij od nowa", Modifier.fillMaxWidth()) { confirmReset = true }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Zacząć od nowa? 🤔") },
        text = { Text("Cały postęp, XP, seria i pamięć słówek zostaną usunięte.") },
        confirmButton = { TextButton({ confirmReset = false; app.store.reset() }) { Text("Usuń postęp", color = C.Bad) } },
        dismissButton = { TextButton({ confirmReset = false }) { Text("Anuluj") } },
    )
}

/** Learning effectiveness from the answer log: accuracy on due reviews (target 80–90%), new material, streak freezes. */
@Composable
private fun LearningStats(app: AppController) {
    val st = app.st
    val today = app.store.today()
    val rev = Journal.reviewAccuracy(st, today)
    val pct = rev.percent
    SectionCard {
        Text("📈 Skuteczność nauki", fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.padding(bottom = 6.dp))
        if (pct == null || rev.total < 10) {
            Text("Trafność w powtórkach pojawi się po kilku dniach nauki (potrzeba co najmniej 10 powtórek z ostatnich 7 dni).",
                color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        } else {
            val lo = (Journal.TARGET_REVIEW_ACCURACY.start * 100).toInt()
            val hi = (Journal.TARGET_REVIEW_ACCURACY.endInclusive * 100).toInt()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Trafność w powtórkach (7 dni)", fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Text("$pct%", fontWeight = FontWeight.Black, fontSize = 20.sp, color = if (pct in lo..hi) C.OkDark else C.Orange)
            }
            Text(
                when {
                    pct < lo -> "Powtórki są dla Ciebie trudne. Spróbuj mniejszego limitu nowych elementów – lepiej mniej, a trwale."
                    pct > hi -> "Świetnie pamiętasz! Jeśli chcesz szybciej, zwiększ limit nowych elementów."
                    else -> "Idealny poziom trudności (cel $lo–$hi%): uczysz się najszybciej, gdy czasem się mylisz."
                },
                color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
            )
        }
        Row(Modifier.padding(top = 4.dp)) {
            Text("🌱 Nowe dziś: ${app.newToday()}/${st.newPerDay}", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("🧊 Ochrona serii: ${st.freezes}/${Streak.MAX_FREEZES}", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        }
        Text("Ochronę serii dostajesz co ${Streak.FREEZE_EVERY} dni nauki z rzędu – ratuje serię, gdy opuścisz dzień.",
            color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ChoiceRow(title: String, sub: String?, options: List<Int>, value: Int, onPick: (Int) -> kotlin.Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.ExtraBold)
            sub?.let { Text(it, color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        options.forEach { o ->
            val on = value == o
            Text("$o", Modifier.padding(start = 6.dp).clip(RoundedCornerShape(10.dp)).border(2.dp, if (on) C.Primary else C.Line, RoundedCornerShape(10.dp))
                .background(if (on) C.PrimaryLight else Color.White).clickable { onPick(o) }.padding(horizontal = 10.dp, vertical = 6.dp),
                fontWeight = FontWeight.ExtraBold, color = if (on) C.Primary else C.Text)
        }
    }
}

@Composable
private fun SettingRow(title: String, sub: String?, value: Boolean, onChange: (Boolean) -> kotlin.Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.ExtraBold)
            sub?.let { Text(it, color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = C.Ok))
    }
}
