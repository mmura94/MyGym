@file:OptIn(ExperimentalMaterial3Api::class)

package it.mygym.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.mygym.shared.Fmt
import it.mygym.shared.Stats
import it.mygym.shared.WorkoutRecord

private val Gold = Color(0xFFF5B301)


@Composable
fun HistoryScreen(workouts: List<WorkoutRecord>, onOpen: (String) -> Unit) {
    if (workouts.isEmpty()) {
        EmptyState("Nessun allenamento salvato", "Completa il tuo primo allenamento: lo troverai qui con tutti i dettagli.")
        return
    }
    val prs = remember(workouts) { Stats.prExercisesByRecord(workouts) }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = NavBarSpace), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ScreenTitle(
                "Storico",
                "${workouts.size} allenamenti · ultimi 7 giorni: ${Stats.workoutsLastDays(workouts, 7)} · ultimi 30: ${Stats.workoutsLastDays(workouts, 30)}",
            )
        }
        items(workouts, key = { it.id }) { w ->
            AppCard(onClick = { onOpen(w.id) }) {
                run {
                    Text(w.routineName, style = MaterialTheme.typography.titleLarge, fontSize = 18.sp)
                    Text(dateLabel(w.startedAt), style = MaterialTheme.typography.bodySmall, color = Brand.colors.muted)
                    Spacer(Modifier.height(10.dp))
                    Row {
                        StatCell("${w.durationMin} min", "Durata", Modifier.weight(1f))
                        StatCell("${Fmt.kg(w.volume)} kg", "Volume", Modifier.weight(1f))
                        StatCell("${w.setCount}", "Serie", Modifier.weight(1f))
                        val n = prs[w.id]?.size ?: 0
                        StatCell(if (n > 0) "🏆 $n" else "—", "Record", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    w.exercises.take(5).forEach { e ->
                        Text(
                            "${e.sets.size}× ${e.name}",
                            style = MaterialTheme.typography.bodySmall, color = Brand.colors.muted,
                        )
                    }
                    if (w.exercises.size > 5) {
                        Text("+${w.exercises.size - 5} esercizi", style = MaterialTheme.typography.bodySmall, color = Brand.colors.muted)
                    }
                }
            }
        }
    }
}

@Composable
fun WorkoutDetailScreen(w: WorkoutRecord, all: List<WorkoutRecord>, onBack: () -> Unit, onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val prs = remember(all) { Stats.prExercisesByRecord(all) }[w.id].orEmpty()
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Indietro") } },
                title = { Text(w.routineName) },
                actions = { IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, "Elimina") } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(dateLabel(w.startedAt), color = Brand.colors.muted)
                Spacer(Modifier.height(8.dp))
                Row {
                    StatCell("${w.durationMin} min", "Durata", Modifier.weight(1f))
                    StatCell("${Fmt.kg(w.volume)} kg", "Volume", Modifier.weight(1f))
                    StatCell("${w.setCount}", "Serie", Modifier.weight(1f))
                }
            }
            items(w.exercises) { e ->
                AppCard {
                    run {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (e.exerciseId in prs) {
                                Icon(Icons.Filled.EmojiEvents, "Record", tint = Gold)
                                Text(" Record", color = Gold, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        e.sets.forEachIndexed { i, s ->
                            Row(Modifier.padding(vertical = 2.dp)) {
                                Text("${i + 1}", Modifier.width(28.dp), fontWeight = FontWeight.Bold)
                                Text("${Fmt.kg(s.weight)} kg × ${s.reps}", Modifier.weight(1f))
                                val e1 = Stats.e1rm(s.weight, s.reps)
                                if (e1 > 0) Text("1RM ~${Fmt.kg(Math.round(e1).toDouble())} kg", style = MaterialTheme.typography.bodySmall, color = Brand.colors.muted)
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Eliminare l'allenamento?") },
            text = { Text("L'operazione non si può annullare.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onDelete()
                }) { Text("Elimina", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annulla") } },
        )
    }
}
