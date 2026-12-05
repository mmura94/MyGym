package it.mygym.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import it.mygym.shared.Actions
import it.mygym.shared.ActiveSession
import it.mygym.shared.Fmt
import it.mygym.shared.RoutineCatalog
import it.mygym.shared.SessionFactory
import it.mygym.shared.Updater
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.delay

private val Lime = Color(0xFFD4FF3A)
private val Ink = Color(0xFF0E0F12)
private val Card = Color(0xFF1C1E24)
private val Orange = Color(0xFFFF9F5A)
private val Red = Color(0xFF8E1F1F)

@Composable
internal fun WearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = Colors(
            primary = Lime, primaryVariant = Orange, secondary = Lime, secondaryVariant = Orange,
            background = Color.Black, surface = Card, onPrimary = Ink, onSecondary = Ink,
            onSurface = Color(0xFFF2F3F5), onSurfaceVariant = Color(0xFF9BA1AC),
        ),
        content = content,
    )
}

@Composable
fun WearApp() {
    WearTheme {
        val nav = rememberSwipeDismissableNavController()
        val session by WearStore.session.collectAsStateWithLifecycle()
        val catalog by WearStore.catalog.collectAsStateWithLifecycle()

        SwipeDismissableNavHost(navController = nav, startDestination = "home") {
            composable("home") {
                HomeScreen(
                    session, catalog,
                    onStart = { preview ->
                        WearStore.dispatch(Actions.start(SessionFactory.start(preview)))
                        nav.navigate("workout")
                    },
                    onResume = { nav.navigate("workout") },
                    checkUpdates = true,
                )
            }
            composable("workout") {
                val s = session
                if (s == null) BackHome(nav)
                else WorkoutScreen(
                    s,
                    onExercise = { nav.navigate("exercise/$it") },
                    onRest = { nav.navigate("rest") },
                    onFinish = { nav.navigate("finish") },
                )
            }
            composable("exercise/{ex}") { entry ->
                val s = session
                val ex = entry.arguments?.getString("ex")?.toIntOrNull() ?: 0
                if (s == null) BackHome(nav)
                else ExerciseScreen(
                    s, ex,
                    onSet = { nav.navigate("set/$ex/$it") },
                    onRest = { nav.navigate("rest") },
                )
            }
            composable("set/{ex}/{set}") { entry ->
                val s = session
                val ex = entry.arguments?.getString("ex")?.toIntOrNull() ?: 0
                val set = entry.arguments?.getString("set")?.toIntOrNull() ?: 0
                if (s == null) BackHome(nav)
                else SetEditorScreen(s, ex, set) { startedRest ->
                    nav.popBackStack()
                    if (startedRest) nav.navigate("rest")
                }
            }
            composable("rest") { RestScreen(session) { nav.popBackStack() } }
            composable("finish") {
                val s = session
                if (s == null) BackHome(nav)
                else FinishScreen(
                    s,
                    onSave = {
                        WearStore.dispatch(Actions.finish(s))
                        nav.popBackStack("home", inclusive = false)
                    },
                    onDiscard = {
                        WearStore.dispatch(Actions.discard(s))
                        nav.popBackStack("home", inclusive = false)
                    },
                    onBack = { nav.popBackStack() },
                )
            }
        }
    }
}

@Composable
private fun BackHome(nav: NavHostController) {
    LaunchedEffect(Unit) { nav.popBackStack("home", inclusive = false) }
}

@Composable
private fun rememberNow(intervalMs: Long = 1_000): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(intervalMs)
    }
}

@Composable
private fun ScreenList(content: ScalingLazyListScope.() -> Unit) {
    val state = rememberScalingLazyListState()
    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = state) },
    ) {
        ScalingLazyColumn(state = state, modifier = Modifier.fillMaxSize(), content = content)
    }
}

private fun ScalingLazyListScope.restChip(s: ActiveSession, now: Long, onRest: () -> Unit) {
    val left = s.restEndsAt?.let { it - now }?.takeIf { it > 0 } ?: return
    item {
        Chip(
            onClick = onRest,
            label = { Text("Recupero ${Fmt.clock(left)}", fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Filled.Refresh, null) },
            colors = ChipDefaults.chipColors(backgroundColor = Orange, contentColor = Ink, iconColor = Ink),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ------------------------------------------------------------------ Home

@Composable
internal fun HomeScreen(
    session: ActiveSession?,
    catalog: RoutineCatalog?,
    onStart: (it.mygym.shared.RoutinePreview) -> Unit,
    onResume: () -> Unit,
    checkUpdates: Boolean = false,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var update by remember { mutableStateOf<Updater.Available?>(null) }
    val updateState by Updater.state.collectAsState()
    val scope = rememberCoroutineScope()
    if (checkUpdates) LaunchedEffect(Unit) { update = Updater.check(context, Updater.Target.WEAR) }
    ScreenList {
        item { ListHeader { Text("MyGym", fontWeight = FontWeight.Bold) } }
        update?.let { u ->
            item {
                val label = when (val st = updateState) {
                    is Updater.State.Downloading -> "Download ${(st.progress * 100).toInt()}%"
                    Updater.State.Installing -> "Installazione…"
                    is Updater.State.Failed -> "Errore · riprova"
                    Updater.State.Idle -> "Aggiorna a ${u.file.versionName}"
                }
                Chip(
                    onClick = { if (updateState !is Updater.State.Downloading) scope.launch { Updater.downloadAndInstall(context, u) } },
                    label = { Text(label, fontWeight = FontWeight.Bold) },
                    secondaryLabel = { Text((updateState as? Updater.State.Failed)?.message ?: "Nuova versione", maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Filled.Refresh, null) },
                    colors = ChipDefaults.chipColors(backgroundColor = Color(0xFF8AB4FF), contentColor = Ink, iconColor = Ink, secondaryContentColor = Ink),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        when {
            session != null -> item {
                Chip(
                    onClick = onResume,
                    label = { Text("Riprendi") },
                    secondaryLabel = { Text(session.routineName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Filled.PlayArrow, null) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            catalog == null -> {
                item {
                    Text(
                        "Apri MyGym sul telefono per sincronizzare le schede",
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.caption1,
                    )
                }
                item {
                    CompactChip(
                        onClick = { WearStore.requestSync() },
                        label = { Text("Sincronizza") },
                        icon = { Icon(Icons.Filled.Refresh, null) },
                    )
                }
            }
            else -> {
                item {
                    Text(catalog.programName, style = MaterialTheme.typography.caption2, color = MaterialTheme.colors.primary, textAlign = TextAlign.Center)
                }
                items(catalog.routines.size) { i ->
                    val r = catalog.routines[i]
                    val next = r.routineId == catalog.nextRoutineId
                    Chip(
                        onClick = { onStart(r) },
                        label = { Text(r.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = { Text(if (next) "Prossimo · ${r.exercises.size} esercizi" else "${r.exercises.size} esercizi") },
                        icon = { Icon(Icons.Filled.PlayArrow, null) },
                        colors = if (next) ChipDefaults.primaryChipColors() else ChipDefaults.secondaryChipColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    CompactChip(
                        onClick = { WearStore.requestSync() },
                        label = { Text("Aggiorna") },
                        icon = { Icon(Icons.Filled.Refresh, null) },
                    )
                }
            }
        }
    }
}

// --------------------------------------------------------------- Sessione

@Composable
internal fun WorkoutScreen(s: ActiveSession, onExercise: (Int) -> Unit, onRest: () -> Unit, onFinish: () -> Unit) {
    val now by rememberNow()
    ScreenList {
        item { Text(s.routineName, style = MaterialTheme.typography.title3, textAlign = TextAlign.Center, maxLines = 2) }
        item {
            Text(
                "${Fmt.clock(now - s.startedAt)} · ${s.doneSets}/${s.totalSets} serie",
                style = MaterialTheme.typography.caption2, color = MaterialTheme.colors.primary,
            )
        }
        restChip(s, now, onRest)
        items(s.exercises.size) { i ->
            val e = s.exercises[i]
            val done = e.sets.count { it.done }
            val allDone = e.sets.isNotEmpty() && done == e.sets.size
            val next = e.sets.firstOrNull { !it.done } ?: e.sets.lastOrNull()
            Chip(
                onClick = { onExercise(i) },
                label = { Text(e.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                secondaryLabel = { Text("$done/${e.sets.size} · ${next?.let { Fmt.setLabel(e, it) } ?: ""}", maxLines = 1) },
                icon = {
                    if (allDone) Icon(Icons.Filled.Check, null)
                    else Text("${i + 1}", fontWeight = FontWeight.Bold)
                },
                colors = if (allDone) ChipDefaults.secondaryChipColors() else ChipDefaults.primaryChipColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Chip(
                onClick = onFinish,
                label = { Text("Termina") },
                icon = { Icon(Icons.Filled.Done, null) },
                colors = ChipDefaults.primaryChipColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun ExerciseScreen(s: ActiveSession, exIndex: Int, onSet: (Int) -> Unit, onRest: () -> Unit) {
    val e = s.exercises.getOrNull(exIndex) ?: return
    val now by rememberNow()
    ScreenList {
        item { Text(e.name, style = MaterialTheme.typography.title3, textAlign = TextAlign.Center, maxLines = 2) }
        item {
            Text(
                "Obiettivo ${e.sets.firstOrNull()?.targetReps ?: ""} · rec. ${Fmt.clock(e.restSec * 1000L)}",
                style = MaterialTheme.typography.caption2, textAlign = TextAlign.Center,
            )
        }
        if (e.note.isNotBlank()) item { Text(e.note, style = MaterialTheme.typography.caption3, textAlign = TextAlign.Center) }
        restChip(s, now, onRest)
        items(e.sets.size) { j ->
            val set = e.sets[j]
            Chip(
                onClick = { onSet(j) },
                label = { Text(Fmt.setLabel(e, set), fontWeight = FontWeight.Bold) },
                secondaryLabel = {
                    Text(
                        if (set.prevWeight != null) "Prec. ${Fmt.prevLabel(set)}${if (set.progressed) " ↑" else ""}"
                        else "Obiettivo ${set.targetReps}",
                    )
                },
                icon = {
                    if (set.done) Icon(Icons.Filled.Check, null, tint = Lime)
                    else Text("${j + 1}", fontWeight = FontWeight.Bold)
                },
                colors = if (j == e.sets.indexOfFirst { !it.done }) ChipDefaults.primaryChipColors() else ChipDefaults.secondaryChipColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            CompactChip(
                onClick = { WearStore.dispatch(Actions.addSet(s, exIndex)) },
                label = { Text("Serie") },
                icon = { Icon(Icons.Filled.Add, null) },
            )
        }
    }
}

@Composable
internal fun SetEditorScreen(s: ActiveSession, exIndex: Int, setIndex: Int, onClose: (startedRest: Boolean) -> Unit) {
    val e = s.exercises.getOrNull(exIndex) ?: return
    val set = e.sets.getOrNull(setIndex) ?: return
    var weight by remember(s.id, exIndex, setIndex) { mutableDoubleStateOf(set.weight) }
    var reps by remember(s.id, exIndex, setIndex) { mutableIntStateOf(set.reps) }
    val changed = weight != set.weight || reps != set.reps

    ScreenList {
        item { Text(e.name, style = MaterialTheme.typography.caption1, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        item {
            Text(
                "Serie ${setIndex + 1}/${e.sets.size} · ${set.targetReps} rep",
                style = MaterialTheme.typography.caption2, color = MaterialTheme.colors.primary,
            )
        }
        item {
            Stepper(
                value = Fmt.kg(weight),
                label = if (e.bodyweight) "kg zavorra" else "kg",
                onMinus = { weight = (weight - e.step).coerceAtLeast(0.0) },
                onPlus = { weight += e.step },
            )
        }
        item {
            Stepper(
                value = reps.toString(),
                label = "ripetizioni",
                onMinus = { reps = (reps - 1).coerceAtLeast(0) },
                onPlus = { reps += 1 },
            )
        }
        item {
            Chip(
                onClick = {
                    WearStore.dispatch(Actions.updateSet(s, exIndex, setIndex, weight, reps, !set.done))
                    onClose(!set.done && e.restSec > 0)
                },
                label = { Text(if (set.done) "Segna da fare" else "Fatto", fontWeight = FontWeight.Bold) },
                icon = { Icon(if (set.done) Icons.Filled.Close else Icons.Filled.Check, null) },
                colors = if (set.done) ChipDefaults.secondaryChipColors() else ChipDefaults.primaryChipColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (set.done && changed) {
            item {
                Chip(
                    onClick = {
                        WearStore.dispatch(Actions.updateSet(s, exIndex, setIndex, weight, reps, true))
                        onClose(false)
                    },
                    label = { Text("Salva modifiche") },
                    colors = ChipDefaults.primaryChipColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Stepper(value: String, label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(onClick = onMinus, colors = ButtonDefaults.secondaryButtonColors(), modifier = Modifier.size(44.dp)) {
            Text("−", style = MaterialTheme.typography.title2)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.title1, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.caption3)
        }
        Button(onClick = onPlus, colors = ButtonDefaults.secondaryButtonColors(), modifier = Modifier.size(44.dp)) {
            Text("+", style = MaterialTheme.typography.title2)
        }
    }
}

// ---------------------------------------------------------------- Recupero

@Composable
internal fun RestScreen(s: ActiveSession?, onDone: () -> Unit) {
    val now by rememberNow(250)
    val end = s?.restEndsAt
    if (s == null || end == null || end <= now) {
        LaunchedEffect(Unit) { onDone() }
        return
    }
    val remaining = end - now
    val progress = (remaining / (s.restTotalSec.coerceAtLeast(1) * 1000f)).coerceIn(0f, 1f)
    val next = nextSetLabel(s)

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = progress,
            modifier = Modifier.fillMaxSize().padding(3.dp),
            strokeWidth = 7.dp,
            indicatorColor = Orange,
            trackColor = Color(0xFF3A2312),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("RECUPERO", style = MaterialTheme.typography.caption2, color = Orange, fontWeight = FontWeight.Bold)
            Text(Fmt.clock(remaining), style = MaterialTheme.typography.display2, fontWeight = FontWeight.Bold)
            next?.let {
                Text(
                    it, style = MaterialTheme.typography.caption3, textAlign = TextAlign.Center, maxLines = 2,
                    color = MaterialTheme.colors.onSurfaceVariant,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 34.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallButton("−15") { WearStore.dispatch(Actions.adjustRest(s, -15)) }
                SmallButton("+15") { WearStore.dispatch(Actions.adjustRest(s, 15)) }
            }
            Button(
                onClick = { WearStore.dispatch(Actions.skipRest(s)) },
                colors = ButtonDefaults.buttonColors(backgroundColor = Orange, contentColor = Ink),
                modifier = Modifier.size(width = 72.dp, height = 34.dp),
            ) { Text("Salta", style = MaterialTheme.typography.caption1, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, colors = ButtonDefaults.buttonColors(backgroundColor = Card), modifier = Modifier.size(width = 52.dp, height = 34.dp)) {
        Text(text, style = MaterialTheme.typography.caption2)
    }
}

private fun nextSetLabel(s: ActiveSession): String? {
    s.exercises.forEach { e ->
        e.sets.firstOrNull { !it.done }?.let { return "Poi: ${e.name} · ${Fmt.setLabel(e, it)}" }
    }
    return null
}

// ------------------------------------------------------------------ Fine

@Composable
internal fun FinishScreen(s: ActiveSession, onSave: () -> Unit, onDiscard: () -> Unit, onBack: () -> Unit) {
    ScreenList {
        item { Text("Terminare?", style = MaterialTheme.typography.title3) }
        item { Text("${s.doneSets}/${s.totalSets} serie completate", style = MaterialTheme.typography.caption2) }
        item {
            Chip(
                onClick = onSave,
                label = { Text("Salva allenamento") },
                icon = { Icon(Icons.Filled.Done, null) },
                colors = ChipDefaults.primaryChipColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Chip(
                onClick = onBack,
                label = { Text("Continua") },
                colors = ChipDefaults.secondaryChipColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Chip(
                onClick = onDiscard,
                label = { Text("Scarta allenamento") },
                icon = { Icon(Icons.Filled.Close, null) },
                colors = ChipDefaults.chipColors(backgroundColor = Red),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
