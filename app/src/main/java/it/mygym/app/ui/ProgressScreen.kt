@file:OptIn(ExperimentalMaterial3Api::class)

package it.mygym.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Alignment
import it.mygym.shared.Exercises
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.mygym.shared.ExercisePoint
import it.mygym.shared.ExercisePr
import it.mygym.shared.Fmt
import it.mygym.shared.Stats
import it.mygym.shared.WorkoutRecord

private enum class Metric(val label: String) {
    E1RM("1RM stimato"), MAX("Carico max"), VOLUME("Volume"), REPS("Rip. max");

    fun value(p: ExercisePoint): Double = when (this) {
        E1RM -> p.e1rm
        MAX -> p.maxWeight
        VOLUME -> p.volume
        REPS -> p.maxReps.toDouble()
    }
}

@Composable
fun ProgressScreen(workouts: List<WorkoutRecord>) {
    val prs = remember(workouts) { Stats.prs(workouts) }
    if (prs.isEmpty()) {
        EmptyState("Ancora nessun progresso", "Dopo il primo allenamento qui trovi grafici e record personali per ogni esercizio.")
        return
    }
    var selected by rememberSaveable { mutableStateOf(prs.first().exerciseId) }
    var metric by rememberSaveable { mutableStateOf(Metric.E1RM) }
    var menu by remember { mutableStateOf(false) }
    val pr = prs.firstOrNull { it.exerciseId == selected } ?: prs.first()
    val points = remember(workouts, pr.exerciseId) { Stats.points(workouts, pr.exerciseId) }

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = NavBarSpace), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Progressi", "Andamento e record personali") }
        item {
            Box {
                AppCard(onClick = { menu = true }, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExerciseThumb(Exercises.find(pr.exerciseId)?.gifId, pr.name, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(pr.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Filled.ArrowDropDown, null)
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    prs.forEach { p ->
                        DropdownMenuItem(text = { Text(p.name) }, onClick = {
                            selected = p.exerciseId
                            menu = false
                        })
                    }
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric.entries.forEach { m ->
                    val on = metric == m
                    Pill(m.label, Modifier.clickable { metric = m }.padding(0.dp),
                        container = if (on) Brand.colors.accent else Brand.colors.card,
                        content = if (on) Brand.colors.onAccent else Brand.colors.muted)
                }
            }
        }
        item {
            AppCard {
                run {
                    Text(
                        if (metric == Metric.REPS) metric.label else "${metric.label} (kg)",
                        style = MaterialTheme.typography.titleSmall, color = Brand.colors.muted,
                    )
                    Spacer(Modifier.height(8.dp))
                    LineChart(points.map { it.date to metric.value(it) }, Modifier.height(200.dp))
                }
            }
        }
        item { PrCard(pr) }
        item { Text("Tutti i record", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(prs, key = { it.exerciseId }) { p ->
            AppCard(onClick = { selected = p.exerciseId }) {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            prLine(p),
                            style = MaterialTheme.typography.bodySmall, color = Brand.colors.muted,
                        )
                    }
                    Text("${p.sessions}×", color = Brand.colors.accentText, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun prLine(p: ExercisePr) =
    if (p.maxWeight > 0) "Max ${Fmt.kg(p.maxWeight)} kg × ${p.maxWeightReps} · 1RM ~${Fmt.kg(Math.round(p.bestE1rm).toDouble())} kg"
    else "Max ${p.maxReps} ripetizioni"

@Composable
private fun PrCard(p: ExercisePr) {
    AppCard {
        run {
            Text("🏆 Record personali", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row {
                StatCell("${Fmt.kg(p.maxWeight)} kg × ${p.maxWeightReps}", "Carico massimo", Modifier.weight(1f))
                StatCell("${Fmt.kg(Math.round(p.bestE1rm).toDouble())} kg", "1RM stimato", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row {
                StatCell("${Fmt.kg(p.bestSetVolume)} kg", "Miglior serie (volume)", Modifier.weight(1f))
                StatCell("${p.maxReps}", "Ripetizioni max", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${p.sessions} sessioni · ultima ${dateLabel(p.lastDate)}",
                style = MaterialTheme.typography.bodySmall, color = Brand.colors.muted,
            )
        }
    }
    Spacer(Modifier.width(0.dp))
}
