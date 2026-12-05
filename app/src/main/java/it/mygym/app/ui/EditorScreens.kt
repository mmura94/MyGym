@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package it.mygym.app.ui

import it.mygym.app.data.Gear
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.mygym.app.data.ExerciseCatalog
import it.mygym.app.data.LibraryItem
import it.mygym.shared.Exercises
import it.mygym.shared.Fmt
import it.mygym.shared.MuscleGroup
import it.mygym.shared.Program
import it.mygym.shared.Routine
import it.mygym.shared.RoutineExercise
import java.util.UUID

enum class LibraryMode { Add, Replace }

/** Bozza delle schede in modifica: sopravvive al passaggio editor ⇄ libreria. */
class EditorState {
    val routines = mutableStateListOf<Routine>()
    var selected by mutableIntStateOf(0)
    var expanded by mutableStateOf<Int?>(null)
    var library by mutableStateOf<LibraryMode?>(null)
    var dirty by mutableStateOf(false)
    private var replaceIndex: Int? = null
    private var loaded = false

    fun reset() {
        routines.clear(); loaded = false; selected = 0; expanded = null; library = null; dirty = false
    }

    fun load(p: Program, startId: String) {
        if (loaded) return
        routines.addAll(p.routines)
        selected = p.routines.indexOfFirst { it.id == startId }.coerceAtLeast(0)
        loaded = true
    }

    val current: Routine? get() = routines.getOrNull(selected)

    fun update(r: Routine) {
        routines[selected] = r
        dirty = true
    }

    fun updateExercise(i: Int, f: (RoutineExercise) -> RoutineExercise) {
        val r = current ?: return
        update(r.copy(exercises = r.exercises.mapIndexed { k, e -> if (k == i) f(e) else e }))
    }

    fun move(i: Int, delta: Int) {
        val r = current ?: return
        val j = i + delta
        if (j !in r.exercises.indices) return
        val list = r.exercises.toMutableList()
        val e = list.removeAt(i)
        list.add(j, e)
        update(r.copy(exercises = list))
        expanded = j
    }

    fun remove(i: Int) {
        val r = current ?: return
        update(r.copy(exercises = r.exercises.filterIndexed { k, _ -> k != i }))
        expanded = null
    }

    fun openReplace(i: Int) {
        replaceIndex = i
        library = LibraryMode.Replace
    }

    fun openAdd() {
        replaceIndex = null
        library = LibraryMode.Add
    }

    fun addFromLibrary(items: List<LibraryItem>) {
        val r = current
        val idx = replaceIndex
        if (r != null && items.isNotEmpty()) {
            if (library == LibraryMode.Replace && idx != null && idx in r.exercises.indices) {
                val old = r.exercises[idx]
                val n = items.first().toRoutineExercise().copy(sets = old.sets, reps = old.reps, restSec = old.restSec)
                update(r.copy(exercises = r.exercises.mapIndexed { k, e -> if (k == idx) n else e }))
            } else {
                update(r.copy(exercises = r.exercises + items.map { it.toRoutineExercise() }))
                expanded = null
            }
        }
        library = null
        replaceIndex = null
    }

    fun addRoutine() {
        val letter = ('A' + routines.size).toString()
        routines.add(Routine("custom_" + UUID.randomUUID().toString().take(8), "$letter · Nuova scheda", "", emptyList()))
        selected = routines.lastIndex
        expanded = null
        dirty = true
    }

    fun deleteRoutine() {
        if (routines.size <= 1) return
        routines.removeAt(selected)
        selected = selected.coerceAtMost(routines.lastIndex)
        dirty = true
    }

    /** Schede pronte da salvare: aggiorna il "focus" con i muscoli allenati. */
    fun result(): List<Routine> = routines.map { r ->
        val groups = r.exercises.map { Exercises.resolve(it).group }.filter { it != MuscleGroup.OTHER }.distinct().take(3)
        r.copy(focus = groups.joinToString(", ") { it.label }.ifEmpty { r.focus })
    }
}

// ----------------------------------------------------------------- Editor

@Composable
fun EditorScreen(
    state: EditorState,
    program: Program,
    startRoutineId: String,
    onSave: (List<Routine>) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
) {
    LaunchedEffect(program.id) { state.load(program, startRoutineId) }
    val b = Brand.colors
    var confirmClose by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<RoutineExercise?>(null) }
    val r = state.current

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconSquare(Icons.Filled.Close, "Chiudi", { if (state.dirty) confirmClose = true else onClose() })
                Text("Modifica scheda", style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, modifier = Modifier.weight(1f))
                AccentButton("Salva", { onSave(state.result()) }, enabled = state.dirty, height = 44.dp)
            }
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.routines.forEachIndexed { i, rt ->
                            val on = i == state.selected
                            Text(
                                if (on) rt.name else rt.name.substringBefore(" "),
                                Modifier.clip(RoundedCornerShape(50)).background(if (on) MaterialTheme.colorScheme.onSurface else b.cardHigh)
                                    .clickable { state.selected = i; state.expanded = null }.padding(horizontal = 14.dp, vertical = 9.dp),
                                color = if (on) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1,
                            )
                        }
                        Text(
                            "+ Nuova",
                            Modifier.clip(RoundedCornerShape(50)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                                .clickable { state.addRoutine() }.padding(horizontal = 14.dp, vertical = 8.dp),
                            color = b.muted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        )
                    }
                }
                if (r != null) {
                    item {
                        Text("Nome della scheda", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = b.muted)
                        Spacer(Modifier.height(6.dp))
                        AppTextField(r.name, { state.update(r.copy(name = it)) })
                    }
                    item { MuscleSummary(r) }
                    if (r.exercises.isEmpty()) item {
                        AppCard { Text("Nessun esercizio: aggiungine dalla libreria.", color = b.muted) }
                    }
                    itemsIndexed(r.exercises, key = { i, e -> "${r.id}-$i-${e.exerciseId}" }) { i, e ->
                        EditorRow(
                            e, expanded = state.expanded == i, first = i == 0, last = i == r.exercises.lastIndex,
                            onToggle = { state.expanded = if (state.expanded == i) null else i },
                            onChange = { f -> state.updateExercise(i, f) },
                            onMove = { state.move(i, it) },
                            onReplace = { state.openReplace(i) },
                            onRemove = { state.remove(i) },
                            onInfo = { info = e },
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            if (state.routines.size > 1) TextButton(onClick = { confirmDelete = true }) { Text("Elimina scheda", color = b.danger) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { confirmReset = true }) { Text("Ripristina consigliate", color = b.muted) }
                        }
                    }
                }
            }
        }
        AccentButton(
            "Aggiungi esercizio", { state.openAdd() },
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(16.dp),
            icon = Icons.Filled.Add, container = MaterialTheme.colorScheme.onSurface, content = MaterialTheme.colorScheme.background, height = 54.dp,
        )
    }

    info?.let { e ->
        val ex = Exercises.resolve(e)
        ExerciseInfoSheet(ex.name, ex.gifId, ex.group.label, onDismiss = { info = null })
    }
    if (confirmClose) ConfirmDialog("Uscire senza salvare?", "Le modifiche alle schede andranno perse.", "Esci", { confirmClose = false; onClose() }, { confirmClose = false })
    if (confirmReset) ConfirmDialog("Ripristinare le schede consigliate?", "Le schede personalizzate di questa fase verranno sostituite da quelle originali.", "Ripristina", { confirmReset = false; onReset() }, { confirmReset = false })
    if (confirmDelete) ConfirmDialog("Eliminare questa scheda?", "Verrà tolta dalla rotazione quando salvi.", "Elimina", { confirmDelete = false; state.deleteRoutine() }, { confirmDelete = false })
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
fun AppTextField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "", numeric: Boolean = false) {
    val b = Brand.colors
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, fontFamily = Inter),
        cursorBrush = SolidColor(b.accentText),
        keyboardOptions = if (numeric) androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal) else androidx.compose.foundation.text.KeyboardOptions.Default,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(b.card)
            .border(1.dp, b.outline, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 14.dp),
        decorationBox = { inner ->
            Box { if (value.isEmpty()) Text(placeholder, color = b.muted, fontSize = 16.sp); inner() }
        },
    )
}

@Composable
private fun MuscleSummary(r: Routine) {
    val b = Brand.colors
    val sets = r.exercises.sumOf { it.sets }
    val minutes = ((r.exercises.sumOf { it.sets * (45 + it.restSec) } / 60 + 2) / 5) * 5
    val byGroup = r.exercises.groupBy { Exercises.resolve(it).group }.mapValues { (_, l) -> l.sumOf { it.sets } }
        .filterKeys { it != MuscleGroup.OTHER }.entries.sortedByDescending { it.value }
    AppCard(padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Muscoli allenati · $sets serie · ~$minutes min", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = b.muted)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (byGroup.isEmpty()) Text("—", color = b.muted)
            byGroup.forEach { (g, n) -> Pill("${g.label} $n") }
        }
    }
}

@Composable
private fun EditorRow(
    e: RoutineExercise,
    expanded: Boolean,
    first: Boolean,
    last: Boolean,
    onToggle: () -> Unit,
    onChange: ((RoutineExercise) -> RoutineExercise) -> Unit,
    onMove: (Int) -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onInfo: () -> Unit,
) {
    val b = Brand.colors
    val ex = Exercises.resolve(e)
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(b.card).accentBorder(expanded, b.accentText, shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.clickable(onClick = onInfo)) { ExerciseThumb(ex.gifId, ex.name, 44.dp) }
            Column(Modifier.weight(1f).clickable(onClick = onToggle)) {
                Text(ex.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${ex.group.label} · ${e.sets} × ${e.reps} · ${Fmt.clock(e.restSec * 1000L)}", fontSize = 12.sp, color = b.muted)
            }
            IconSquare(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, if (expanded) "Chiudi" else "Modifica", onToggle, size = 40.dp)
        }
        if (expanded) {
            val (lo, hi) = Fmt.parseRange(e.reps)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stepper("${e.sets}", { onChange { it.copy(sets = (it.sets - 1).coerceAtLeast(1)) } }, { onChange { it.copy(sets = (it.sets + 1).coerceAtMost(10)) } }, Modifier.weight(1f), "Serie")
                Stepper(Fmt.clock(e.restSec * 1000L), { onChange { it.copy(restSec = (it.restSec - 15).coerceAtLeast(30)) } }, { onChange { it.copy(restSec = (it.restSec + 15).coerceAtMost(300)) } }, Modifier.weight(1f), "Recupero")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fun reps(l: Int, h: Int) = if (l == h) "$l" else "$l-$h"
                Stepper("$lo", { onChange { it.copy(reps = reps((lo - 1).coerceAtLeast(1), hi)) } }, { onChange { it.copy(reps = reps((lo + 1).coerceAtMost(hi), hi)) } }, Modifier.weight(1f), "Rip. minime")
                Stepper("$hi", { onChange { it.copy(reps = reps(lo, (hi - 1).coerceAtLeast(lo))) } }, { onChange { it.copy(reps = reps(lo, (hi + 1).coerceAtMost(30))) } }, Modifier.weight(1f), "Rip. massime")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconSquare(Icons.Filled.KeyboardArrowUp, "Sposta su", { if (!first) onMove(-1) }, tint = if (first) b.muted else MaterialTheme.colorScheme.onSurface)
                IconSquare(Icons.Filled.KeyboardArrowDown, "Sposta giù", { if (!last) onMove(1) }, tint = if (last) b.muted else MaterialTheme.colorScheme.onSurface)
                SoftButton("Sostituisci", onReplace, Modifier.weight(1f), icon = Icons.Filled.SwapHoriz)
                IconSquare(Icons.Filled.Delete, "Rimuovi esercizio", onRemove, tint = b.danger)
            }
        }
    }
}

// --------------------------------------------------------------- Libreria

@Composable
fun LibraryScreen(replace: Boolean, onBack: () -> Unit, onDone: (List<LibraryItem>) -> Unit) {
    val context = LocalContext.current
    val b = Brand.colors
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(MuscleGroup.CHEST) }
    var full by remember { mutableStateOf(false) }
    var gear by remember { mutableStateOf(Gear.ALL) }
    var items by remember { mutableStateOf<List<LibraryItem>>(emptyList()) }
    var extraCount by remember { mutableIntStateOf(0) }
    val picked = remember { mutableStateListOf<LibraryItem>() }
    var info by remember { mutableStateOf<LibraryItem?>(null) }

    LaunchedEffect(group, query, full, gear) {
        items = ExerciseCatalog.search(context, group, query, full, gear)
        extraCount = ExerciseCatalog.countInGroup(context, group, gear)
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconSquare(Icons.AutoMirrored.Filled.ArrowBack, "Indietro", onBack)
                    Text(if (replace) "Sostituisci esercizio" else "Aggiungi esercizi", style = MaterialTheme.typography.titleLarge, fontSize = 20.sp)
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(14.dp)).background(b.card).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, null, tint = b.muted)
                    BasicTextField(
                        query, { query = it; full = false }, singleLine = true,
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontFamily = Inter, fontWeight = FontWeight.Medium),
                        cursorBrush = SolidColor(b.accentText),
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 14.dp),
                        decorationBox = { inner -> Box { if (query.isEmpty()) Text("Cerca: pressa, lat machine, croci…", color = b.muted, fontSize = 15.sp); inner() } },
                    )
                    if (query.isNotEmpty()) IconSquare(Icons.Filled.Close, "Cancella ricerca", { query = "" }, container = Color.Transparent, size = 36.dp)
                }
            }
            if (query.length < 2) item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    MuscleGroup.entries.forEach { g ->
                        val on = g == group
                        Text(
                            g.label,
                            Modifier.clip(RoundedCornerShape(50)).background(if (on) b.accent else b.cardHigh)
                                .clickable { group = g; full = false }.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = if (on) b.onAccent else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, fontSize = 13.sp,
                        )
                    }
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gear.entries.forEach { gr ->
                        val on = gr == gear
                        Text(
                            gr.label,
                            Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) b.info else b.card)
                                .border(1.dp, if (on) b.info else b.outline, RoundedCornerShape(10.dp))
                                .clickable { gear = gr; full = false }.padding(horizontal = 12.dp, vertical = 7.dp),
                            color = if (on) Color(0xFF0E0F12) else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp,
                        )
                    }
                }
            }
            val curated = items.filter { it.curated }
            val extra = items.filter { !it.curated }
            item {
                Text(
                    if (query.length >= 2) "Risultati per \"$query\"" else "${group.label}${if (gear != Gear.ALL) " · " + gear.label else ""} · libreria MyGym",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, color = b.muted, modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(curated, key = { "c-" + it.id }) { item ->
                LibraryRow(item, picked.any { it.id == item.id }, onInfo = { info = item }) {
                    if (replace) onDone(listOf(item)) else if (!picked.removeAll { p -> p.id == item.id }) picked.add(item)
                }
            }
            if (extra.isNotEmpty()) item {
                Text("Catalogo ExerciseDB · nomi in inglese", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = b.muted, modifier = Modifier.padding(top = 10.dp))
            }
            items(extra, key = { "e-" + it.id }) { item ->
                LibraryRow(item, picked.any { it.id == item.id }, onInfo = { info = item }) {
                    if (replace) onDone(listOf(item)) else if (!picked.removeAll { p -> p.id == item.id }) picked.add(item)
                }
            }
            if (curated.isEmpty() && extra.isEmpty()) item {
                Text("Nessun esercizio trovato. Prova un altro gruppo o un altro attrezzo.", fontSize = 13.sp, color = b.muted, modifier = Modifier.padding(vertical = 12.dp))
            }
            if (query.length < 2 && !full && gear == Gear.ALL && extraCount > 0) item {
                SoftButton("Mostra altri $extraCount esercizi dal catalogo", { full = true }, Modifier.fillMaxWidth().padding(top = 6.dp))
            }
            item {
                Text("GIF e dati: ExerciseDB (AscendAPI)", fontSize = 11.sp, color = b.muted, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            }
        }
        if (!replace) {
            val n = picked.size
            AccentButton(
                when (n) { 0 -> "Seleziona uno o più esercizi"; 1 -> "Aggiungi 1 esercizio"; else -> "Aggiungi $n esercizi" },
                { onDone(picked.toList()) },
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(16.dp),
                enabled = n > 0, height = 54.dp,
            )
        }
    }

    info?.let { item -> ExerciseInfoSheet(item.name, item.gifId, listOf(item.group.label, item.detail).filter { it.isNotBlank() }.joinToString(" · "), item.steps, onDismiss = { info = null }) }
}

@Composable
private fun LibraryRow(item: LibraryItem, selected: Boolean, onInfo: () -> Unit, onClick: () -> Unit) {
    val b = Brand.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp).clip(RoundedCornerShape(18.dp)).background(b.card).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.clickable(onClick = onInfo)) { ExerciseThumb(item.gifId, item.name, 52.dp) }
        Column(Modifier.weight(1f)) {
            Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (item.detail.isNotBlank()) Text(item.detail, fontSize = 12.sp, color = b.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconSquare(Icons.Filled.Info, "Come si esegue ${item.name}", onInfo, container = Color.Transparent, tint = b.muted, size = 40.dp)
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(if (selected) b.accent else Color.Transparent)
                .then(if (selected) Modifier else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(9.dp))),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Filled.Check, "Selezionato", tint = b.onAccent, modifier = Modifier.size(18.dp)) }
    }
}

/** Scheda con GIF grande e istruzioni (in inglese, da ExerciseDB). */
@Composable
fun ExerciseInfoSheet(name: String, gifId: String?, subtitle: String, steps: List<String> = emptyList(), onDismiss: () -> Unit) {
    val context = LocalContext.current
    var instructions by remember(gifId) { mutableStateOf(steps) }
    LaunchedEffect(gifId) {
        if (instructions.isEmpty()) instructions = ExerciseCatalog.byGif(context, gifId)?.s.orEmpty()
    }
    val b = Brand.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = b.card) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (gifId != null) ExerciseThumb(gifId, name, size = 320.dp, modifier = Modifier.align(Alignment.CenterHorizontally), corner = 20.dp)
            Text(name, style = MaterialTheme.typography.titleLarge)
            if (subtitle.isNotBlank()) Text(subtitle, color = b.muted)
            if (instructions.isNotEmpty()) {
                Text("Esecuzione", fontWeight = FontWeight.Bold)
                instructions.forEachIndexed { i, s ->
                    Row {
                        Text("${i + 1}", Modifier.width(24.dp), color = b.accentText, fontWeight = FontWeight.Bold)
                        Text(s, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text("Istruzioni in inglese da ExerciseDB.", fontSize = 11.sp, color = b.muted)
            } else if (gifId == null) {
                Text("Per questo esercizio non c'è ancora una dimostrazione.", color = b.muted)
            }
        }
    }
}
