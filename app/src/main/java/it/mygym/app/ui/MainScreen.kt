package it.mygym.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.mygym.app.AppViewModel
import it.mygym.app.data.LibraryItem
import it.mygym.shared.ActiveSession
import it.mygym.shared.Fmt

private enum class Tab(val label: String, val icon: ImageVector) {
    Workout("Allena", Icons.Filled.FitnessCenter),
    History("Storico", Icons.Filled.History),
    Progress("Progressi", Icons.AutoMirrored.Filled.ShowChart),
    Nutrition("Nutrizione", Icons.Filled.Restaurant),
    Profile("Profilo", Icons.Filled.Person),
}

/** Spazio da lasciare in fondo alle liste per la barra di navigazione sospesa. */
val NavBarSpace = 112.dp

@Composable
fun MainScreen(vm: AppViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.Workout) }
    var showActive by rememberSaveable { mutableStateOf(false) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var routineId by rememberSaveable { mutableStateOf<String?>(null) }
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val editor = remember { EditorState() }
    val session by vm.session.collectAsStateWithLifecycle()
    val workouts by vm.workouts.collectAsStateWithLifecycle()
    val program by vm.program.collectAsStateWithLifecycle()

    val active = session
    val detail = detailId?.let { id -> workouts.firstOrNull { it.id == id } }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            editor.library != null -> {
                BackHandler { editor.library = null }
                LibraryScreen(
                    replace = editor.library == LibraryMode.Replace,
                    onBack = { editor.library = null },
                    onDone = { items: List<LibraryItem> -> editor.addFromLibrary(items) },
                )
            }
            editing != null -> {
                BackHandler { editing = null }
                EditorScreen(
                    state = editor,
                    program = program,
                    startRoutineId = editing!!,
                    onSave = { routines ->
                        vm.saveRoutines(routines)
                        editing = null
                    },
                    onReset = {
                        vm.saveRoutines(null)
                        editing = null
                    },
                    onClose = { editing = null },
                )
            }
            showActive && active != null -> {
                BackHandler { showActive = false }
                ActiveWorkoutScreen(active, vm, onBack = { showActive = false })
            }
            routineId != null && catalog.routines.any { it.routineId == routineId } -> {
                val r = catalog.routines.first { it.routineId == routineId }
                BackHandler { routineId = null }
                RoutineDetailScreen(
                    r = r,
                    isNext = r.routineId == catalog.nextRoutineId,
                    lastDone = workouts.filter { it.routineId == r.routineId }.maxOfOrNull { it.startedAt },
                    sessionActive = active != null,
                    onBack = { routineId = null },
                    onStart = {
                        if (active == null) vm.start(r)
                        routineId = null
                        showActive = true
                    },
                    onEdit = {
                        editor.reset()
                        editing = r.routineId
                    },
                )
            }
            detail != null -> {
                BackHandler { detailId = null }
                WorkoutDetailScreen(detail, workouts, onBack = { detailId = null }, onDelete = {
                    vm.deleteWorkout(detail.id)
                    detailId = null
                })
            }
            else -> {
                Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    when (tab) {
                        Tab.Workout -> WorkoutHomeScreen(
                            vm,
                            onOpenActive = { showActive = true },
                            onEdit = { id ->
                                editor.reset()
                                editing = id
                            },
                            onOpenRoutine = { routineId = it },
                        )
                        Tab.History -> HistoryScreen(workouts, onOpen = { detailId = it })
                        Tab.Progress -> ProgressScreen(workouts)
                        Tab.Nutrition -> NutritionScreen(vm)
                        Tab.Profile -> ProfileScreen(vm)
                    }
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 12.dp).padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (active != null) ActiveBanner(active) { showActive = true }
                    FloatingNav(tab) { tab = it }
                }
            }
        }
        UpdateDialog(vm)
    }
}

@Composable
private fun FloatingNav(selected: Tab, onSelect: (Tab) -> Unit) {
    val b = Brand.colors
    Row(
        Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(24.dp)).background(b.card)
            .border(1.dp, b.outline, RoundedCornerShape(24.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEach { t ->
            val on = t == selected
            Column(
                Modifier.weight(1f).fillMaxSize().clickable(role = Role.Tab) { onSelect(t) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) b.accent else androidx.compose.ui.graphics.Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Icon(t.icon, contentDescription = null, tint = if (on) b.onAccent else b.muted, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    t.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                    overflow = TextOverflow.Clip, color = if (on) MaterialTheme.colorScheme.onSurface else b.muted,
                )
            }
        }
    }
}

@Composable
private fun ActiveBanner(s: ActiveSession, onClick: () -> Unit) {
    val now by rememberNow()
    val rest = s.restEndsAt?.let { it - now }?.takeIf { it > 0 }
    val b = Brand.colors
    Surface(
        onClick = onClick, shape = RoundedCornerShape(20.dp),
        color = if (rest != null) b.rest else b.accent, contentColor = if (rest != null) b.onRest else b.onAccent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Timer, null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Allenamento in corso", fontWeight = FontWeight.Bold)
                Text("${s.routineName} · ${Fmt.clock(now - s.startedAt)}", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                if (rest != null) "Rec. ${Fmt.clock(rest)}" else "${s.doneSets}/${s.totalSets}",
                fontWeight = FontWeight.Bold, fontFamily = Grotesk, fontSize = 18.sp,
            )
        }
    }
}
