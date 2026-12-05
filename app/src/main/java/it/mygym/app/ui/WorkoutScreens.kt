package it.mygym.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.mygym.app.AppViewModel
import it.mygym.shared.ActiveSession
import it.mygym.shared.ExerciseEntry
import it.mygym.shared.Fmt
import it.mygym.shared.MuscleGroup
import it.mygym.shared.Programs
import it.mygym.shared.RoutinePreview
import it.mygym.shared.SetEntry
import it.mygym.shared.Stats
import it.mygym.shared.WorkoutRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------------ Home

private val todayFmt = SimpleDateFormat("EEEE d MMMM", Locale.ITALIAN)
private val shortFmt = SimpleDateFormat("EEE d MMM", Locale.ITALIAN)

/** Durata stimata: per ogni serie ~45" di lavoro più il recupero. */
fun estimatedMinutes(r: RoutinePreview): Int {
    val sec = r.exercises.sumOf { e -> e.sets.size * (45 + e.restSec) }
    return ((sec / 60 + 2) / 5) * 5
}

fun muscleLabels(exercises: List<ExerciseEntry>): List<String> =
    exercises.map { MuscleGroup.of(it.group).label }.filter { it != MuscleGroup.OTHER.label }.distinct()

private fun routineLetter(name: String) = name.substringBefore(" ").substringBefore("·").trim().ifEmpty { name.take(1) }
private fun routineTitle(name: String) = name.substringAfter("· ", name)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutHomeScreen(vm: AppViewModel, onOpenActive: () -> Unit, onEdit: (String) -> Unit) {
    val programId by vm.programId.collectAsStateWithLifecycle()
    val program by vm.program.collectAsStateWithLifecycle()
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val workouts by vm.workouts.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var showGuidelines by rememberSaveable { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<RoutinePreview?>(null) }
    val b = Brand.colors

    val next = catalog.routines.firstOrNull { it.routineId == catalog.nextRoutineId } ?: catalog.routines.firstOrNull()
    val start: (RoutinePreview) -> Unit = { r ->
        vm.start(r)
        onOpenActive()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = NavBarSpace + if (session != null) 72.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.Bottom) {
                ScreenTitle(
                    "Ciao ${profile.name.ifBlank { "atleta" }}",
                    overline = todayFmt.format(Date()).replaceFirstChar { it.uppercase() },
                )
            }
        }
        item {
            Segmented(Programs.all.map { it.id }, programId, { id -> Programs.get(id).shortName }, vm::setProgram)
        }
        item { WeekStrip(workouts, profile.trainingDays) }
        item {
            val s = session
            if (s != null) ActiveHero(s, onOpenActive)
            else if (next != null) NextHero(next, onStart = { start(next) }, onEdit = { onEdit(next.routineId) })
        }
        item {
            SectionTitle("Le tue schede") {
                TextButton(onClick = { onEdit(next?.routineId ?: "") }) { Text("Modifica", color = b.accentText, fontWeight = FontWeight.Bold) }
            }
        }
        item {
            val others = catalog.routines.filter { it.routineId != next?.routineId || session != null }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 2) {
                others.forEach { r ->
                    val last = workouts.filter { it.routineId == r.routineId }.maxOfOrNull { it.startedAt }
                    RoutineTile(r, last, Modifier.weight(1f)) { if (session == null) confirm = r else onOpenActive() }
                }
                if (others.size % 2 == 1) Spacer(Modifier.weight(1f))
            }
        }
        item { HomeStats(workouts) }
        item {
            AppCard(onClick = { showGuidelines = !showGuidelines }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(program.name, style = MaterialTheme.typography.titleMedium)
                        Text(program.goal, style = MaterialTheme.typography.bodySmall, color = b.accentText)
                    }
                    Text(if (showGuidelines) "Chiudi" else "Linee guida", color = b.accentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                if (showGuidelines) {
                    Spacer(Modifier.height(10.dp))
                    Text(program.description, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    program.guidelines.forEach { Bullet(it) }
                }
            }
        }
    }

    confirm?.let { r ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Iniziare ${r.name}?") },
            text = { Text("${r.exercises.size} esercizi · ${r.exercises.sumOf { it.sets.size }} serie · circa ${estimatedMinutes(r)} minuti. La sequenza consigliata ripartirà da questa scheda.") },
            confirmButton = { TextButton(onClick = { confirm = null; start(r) }) { Text("Inizia", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Annulla") } },
        )
    }
}

@Composable
private fun WeekStrip(workouts: List<WorkoutRecord>, target: Int) {
    val b = Brand.colors
    val cal = Calendar.getInstance().apply {
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
    }
    val monday = cal.timeInMillis
    val day = 86_400_000L
    val todayIdx = ((System.currentTimeMillis() - monday) / day).toInt().coerceIn(0, 6)
    val letters = (0..6).map { i -> workouts.firstOrNull { it.startedAt in (monday + i * day) until (monday + (i + 1) * day) }?.let { routineLetter(it.routineName) } }
    val done = letters.count { it != null }
    val weekNo = Calendar.getInstance().get(Calendar.WEEK_OF_YEAR)

    AppCard {
        Row {
            Text("Settimana $weekNo", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text("$done di $target sedute", color = b.muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            listOf("L", "M", "M", "G", "V", "S", "D").forEachIndexed { i, d ->
                val letter = letters[i]
                val today = i == todayIdx
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(d, fontSize = 12.sp, color = if (today) MaterialTheme.colorScheme.onSurface else b.muted, fontWeight = if (today) FontWeight.Bold else FontWeight.Normal)
                    Box(
                        Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (letter != null) b.accent else b.cardHigh)
                            .then(if (today && letter == null) Modifier.border(1.5.dp, b.accentText, RoundedCornerShape(10.dp)) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (letter != null) Text(letter, color = b.onAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NextHero(r: RoutinePreview, onStart: () -> Unit, onEdit: () -> Unit) {
    val b = Brand.colors
    val ink = b.onAccent
    val progressed = r.exercises.count { e -> e.sets.firstOrNull()?.progressed == true }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(b.accent).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PROSSIMA SCHEDA", color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text("~${estimatedMinutes(r)} min", color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(ink.copy(alpha = 0.1f)).padding(horizontal = 10.dp, vertical = 5.dp))
        }
        Column {
            Text(r.name, color = ink, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 32.sp)
            Spacer(Modifier.height(6.dp))
            val extra = if (progressed > 0) " · $progressed carichi in aumento ↑" else ""
            Text("${r.exercises.size} esercizi · ${r.exercises.sumOf { it.sets.size }} serie$extra", color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            muscleLabels(r.exercises).take(5).forEach {
                Text(it, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).border(1.5.dp, ink.copy(alpha = 0.35f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Inizia", onStart, Modifier.weight(1f), icon = Icons.Filled.PlayArrow, container = ink, content = b.accent)
            Surface(onClick = onEdit, shape = RoundedCornerShape(16.dp), color = Color.Transparent, contentColor = ink,
                modifier = Modifier.size(52.dp).border(1.5.dp, ink.copy(alpha = 0.35f), RoundedCornerShape(16.dp))) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Edit, "Modifica scheda") }
            }
        }
    }
}

@Composable
private fun ActiveHero(s: ActiveSession, onOpen: () -> Unit) {
    val b = Brand.colors
    val now by rememberNow()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(b.accent).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("ALLENAMENTO IN CORSO", color = b.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(s.routineName, color = b.onAccent, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 28.sp)
        Text("${Fmt.clock(now - s.startedAt)} · ${s.doneSets} di ${s.totalSets} serie", color = b.onAccent, fontSize = 14.sp)
        AccentButton("Riprendi", onOpen, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, container = b.onAccent, content = b.accent)
    }
}

@Composable
private fun RoutineTile(r: RoutinePreview, last: Long?, modifier: Modifier, onClick: () -> Unit) {
    val b = Brand.colors
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(b.card).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(routineLetter(r.name), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = b.accentText)
        Text(routineTitle(r.name), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (last != null) "Ultima: ${shortFmt.format(Date(last))}" else "${r.exercises.size} esercizi", fontSize = 12.sp, color = b.muted)
    }
}

@Composable
private fun HomeStats(workouts: List<WorkoutRecord>) {
    val week = Stats.workoutsLastDays(workouts, 7)
    val vol = workouts.filter { it.startedAt > System.currentTimeMillis() - 7 * 86_400_000L }.sumOf { it.volume }
    val monthStart = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0) }.timeInMillis
    val prMap = remember(workouts) { Stats.prExercisesByRecord(workouts) }
    val prMonth = workouts.filter { it.startedAt >= monthStart }.sumOf { prMap[it.id]?.size ?: 0 }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile(if (vol >= 1000) "${Fmt.kg(Math.round(vol / 100.0) / 10.0)} t" else "${Fmt.kg(vol)} kg", "Volume 7 giorni", Modifier.weight(1f))
        StatTile("$prMonth", "Record nel mese", Modifier.weight(1f))
        StatTile("${workouts.size}", if (week > 0) "Sedute ($week questa sett.)" else "Sedute totali", Modifier.weight(1f))
    }
}

// --------------------------------------------------------- Sessione attiva

@Composable
fun ActiveWorkoutScreen(s: ActiveSession, vm: AppViewModel, onBack: () -> Unit) {
    val now by rememberNow()
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<ExerciseEntry?>(null) }
    val b = Brand.colors
    val restLeft = s.restEndsAt?.let { it - now }?.takeIf { it > 0 }
    val currentEx = s.exercises.indexOfFirst { e -> e.sets.any { !it.done } }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconSquare(Icons.AutoMirrored.Filled.ArrowBack, "Indietro", onBack)
                    Column(Modifier.weight(1f)) {
                        Text(s.routineName, style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${Fmt.clock(now - s.startedAt)} · ${s.doneSets} di ${s.totalSets} serie", fontSize = 13.sp, color = b.muted)
                    }
                    AccentButton("Termina", { confirmFinish = true }, height = 44.dp)
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(b.cardHigh)) {
                    Box(Modifier.fillMaxWidth(if (s.totalSets == 0) 0f else s.doneSets / s.totalSets.toFloat()).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(b.accentText))
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = if (restLeft != null) 130.dp else 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(s.exercises, key = { i, _ -> "${s.id}-$i" }) { i, e ->
                    ExerciseCard(
                        e, current = i == currentEx,
                        onUpdate = { setIdx, w, r, done -> vm.updateSet(s, i, setIdx, w, r, done) },
                        onAddSet = { vm.addSet(s, i) },
                        onInfo = { info = e },
                    )
                }
                item {
                    TextButton(onClick = { confirmDiscard = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Annulla allenamento", color = b.danger, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (restLeft != null) {
            RestBar(
                restLeft, nextSetLabel(s),
                onAdjust = { vm.adjustRest(s, it) }, onSkip = { vm.skipRest(s) },
                modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(12.dp),
            )
        }
    }

    info?.let { e -> ExerciseInfoSheet(e.name, e.gifId, MuscleGroup.of(e.group).label, onDismiss = { info = null }) }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Terminare l'allenamento?") },
            text = { Text("Hai completato ${s.doneSets} serie su ${s.totalSets}. Le serie non spuntate non vengono salvate.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    vm.finish(s)
                    onBack()
                }) { Text("Salva", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Continua") } },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Annullare l'allenamento?") },
            text = { Text("Tutte le serie di questa sessione andranno perse.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    vm.discard(s)
                    onBack()
                }) { Text("Annulla allenamento", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Indietro") } },
        )
    }
}

private fun nextSetLabel(s: ActiveSession): String? {
    s.exercises.forEach { e ->
        val i = e.sets.indexOfFirst { !it.done }
        if (i >= 0) return "poi ${e.name.substringBefore(" ")} · serie ${i + 1}"
    }
    return null
}

@Composable
private fun RestBar(remainingMs: Long, next: String?, onAdjust: (Int) -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    val b = Brand.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(b.rest).padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(listOfNotNull("Recupero", next).joinToString(" · "), color = b.onRest, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Fmt.clock(remainingMs), color = b.onRest, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 32.sp)
        }
        IconTextButton("−15", { onAdjust(-15) }, b.onRest.copy(alpha = 0.12f), b.onRest)
        IconTextButton("+15", { onAdjust(15) }, b.onRest.copy(alpha = 0.12f), b.onRest)
        IconTextButton("Salta", onSkip, b.onRest, b.rest, wide = true)
    }
}

@Composable
private fun IconTextButton(text: String, onClick: () -> Unit, container: Color, content: Color, wide: Boolean = false) {
    Surface(onClick = onClick, shape = RoundedCornerShape(14.dp), color = container, contentColor = content,
        modifier = Modifier.height(48.dp).then(if (wide) Modifier else Modifier.width(48.dp))) {
        Box(Modifier.padding(horizontal = if (wide) 16.dp else 0.dp), contentAlignment = Alignment.Center) { Text(text, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun ExerciseCard(e: ExerciseEntry, current: Boolean, onUpdate: (Int, Double, Int, Boolean) -> Unit, onAddSet: () -> Unit, onInfo: () -> Unit) {
    val b = Brand.colors
    val done = e.sets.count { it.done }
    AppCard(padding = PaddingValues(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
            Box(Modifier.clickable(onClick = onInfo)) { ExerciseThumb(e.gifId, e.name, 48.dp) }
            Column(Modifier.weight(1f).clickable(onClick = onInfo)) {
                Text(e.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = if (current) b.accentText else MaterialTheme.colorScheme.onSurface)
                val target = e.sets.firstOrNull()?.targetReps ?: ""
                val info = listOfNotNull(
                    MuscleGroup.of(e.group).label.takeIf { e.group != null && e.group != MuscleGroup.OTHER.name },
                    "${e.sets.size} × $target",
                    "rec. ${Fmt.clock(e.restSec * 1000L)}",
                    e.note.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                Text(info, fontSize = 12.sp, color = b.muted)
            }
            Pill("$done/${e.sets.size}", container = if (done == e.sets.size) b.accentSoft else b.cardHigh, content = if (done == e.sets.size) b.accentText else b.muted)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            HeaderText("Set", Modifier.width(34.dp), TextAlign.Center)
            HeaderText("Precedente", Modifier.weight(1f))
            HeaderText(if (e.bodyweight) "+Kg" else "Kg", Modifier.width(76.dp), TextAlign.Center)
            HeaderText("Rep", Modifier.width(62.dp), TextAlign.Center)
            Spacer(Modifier.width(52.dp))
        }
        Spacer(Modifier.height(6.dp))
        val firstOpen = e.sets.indexOfFirst { !it.done }
        e.sets.forEachIndexed { j, set ->
            SetRow(j, set, active = current && j == firstOpen, onUpdate = { w, r, d -> onUpdate(j, w, r, d) })
            Spacer(Modifier.height(6.dp))
        }
        TextButton(onClick = onAddSet, modifier = Modifier.fillMaxWidth()) {
            Text("+ Aggiungi serie", color = b.accentText, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SetRow(index: Int, set: SetEntry, active: Boolean, onUpdate: (Double, Int, Boolean) -> Unit) {
    val b = Brand.colors
    val focusManager = LocalFocusManager.current
    var w by remember(set.weight) { mutableStateOf(Fmt.kg(set.weight)) }
    var r by remember(set.reps) { mutableStateOf(set.reps.toString()) }
    val parsedW = w.replace(',', '.').toDoubleOrNull() ?: set.weight
    val parsedR = r.toIntOrNull() ?: set.reps
    val commit = { if (parsedW != set.weight || parsedR != set.reps) onUpdate(parsedW, parsedR, set.done) }
    val shape = RoundedCornerShape(14.dp)

    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (set.done) b.accentSoft else Color.Transparent)
            .accentBorder(active, b.accentText, shape)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${index + 1}", Modifier.width(30.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = if (set.done || active) MaterialTheme.colorScheme.onSurface else b.muted)
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(Fmt.prevLabel(set), fontSize = 13.sp, color = b.muted, maxLines = 1)
            if (set.progressed) Text("↑ ${set.targetReps} rep", fontSize = 11.sp, color = b.accentText, fontWeight = FontWeight.Bold)
            else Text("${set.targetReps} rep", fontSize = 11.sp, color = b.muted)
        }
        NumberField(w, { w = it }, Modifier.width(72.dp), decimal = true, filled = set.done, onCommit = commit)
        Spacer(Modifier.width(6.dp))
        NumberField(r, { r = it }, Modifier.width(56.dp), decimal = false, filled = set.done, onCommit = commit)
        Spacer(Modifier.width(6.dp))
        Surface(
            onClick = {
                // Prima salva gli eventuali valori digitati, poi cambia lo stato della serie.
                focusManager.clearFocus()
                onUpdate(parsedW, parsedR, !set.done)
            },
            shape = RoundedCornerShape(12.dp),
            color = if (set.done) b.accent else b.cardHigh,
            contentColor = if (set.done) b.onAccent else b.muted,
            modifier = Modifier.size(width = 46.dp, height = 42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, if (set.done) "Serie ${index + 1} completata" else "Segna serie ${index + 1}") }
        }
    }
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, modifier: Modifier, decimal: Boolean, filled: Boolean, onCommit: () -> Unit) {
    val b = Brand.colors
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = { v ->
            if (v.length <= 6 && v.all { it.isDigit() || (decimal && (it == '.' || it == ',')) }) onChange(v)
        },
        singleLine = true,
        textStyle = TextStyle(
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = Inter,
        ),
        cursorBrush = SolidColor(b.accentText),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (filled) MaterialTheme.colorScheme.background else b.cardHigh)
            .padding(vertical = 11.dp)
            .onFocusChanged { st ->
                if (focused && !st.isFocused) onCommit()
                focused = st.isFocused
            },
    )
}
