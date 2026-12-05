@file:OptIn(ExperimentalLayoutApi::class)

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.mygym.shared.ExerciseEntry
import it.mygym.shared.Fmt
import it.mygym.shared.MuscleGroup
import it.mygym.shared.RoutinePreview
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val lastFmt = SimpleDateFormat("EEEE d MMMM", Locale.ITALIAN)

/**
 * Dettaglio di una scheda: esercizi in ordine, serie con i carichi proposti
 * (già calcolati con la doppia progressione), recuperi e note.
 */
@Composable
fun RoutineDetailScreen(
    r: RoutinePreview,
    isNext: Boolean,
    lastDone: Long?,
    sessionActive: Boolean,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onEdit: () -> Unit,
) {
    val b = Brand.colors
    var info by remember { mutableStateOf<ExerciseEntry?>(null) }
    val totalSets = r.exercises.sumOf { it.sets.size }
    val progressed = r.exercises.count { e -> e.sets.any { it.progressed } }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconSquare(Icons.AutoMirrored.Filled.ArrowBack, "Indietro", onBack)
                    Spacer(Modifier.weight(1f))
                    IconSquare(Icons.Filled.Edit, "Modifica scheda", onEdit)
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isNext) Pill("PROSSIMA SCHEDA", container = b.accent, content = b.onAccent)
                    Text(r.name, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 34.sp)
                    if (r.focus.isNotBlank()) Text(r.focus, color = b.muted, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (lastDone != null) "Ultima volta: ${lastFmt.format(Date(lastDone))}" else "Non ancora eseguita",
                        color = b.muted, fontSize = 13.sp,
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailStat("${r.exercises.size}", "esercizi", Modifier.weight(1f))
                    DetailStat("$totalSets", "serie", Modifier.weight(1f))
                    DetailStat("~${estimatedMinutes(r)}", "minuti", Modifier.weight(1f))
                }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    muscleLabels(r.exercises).forEach { Pill(it, container = b.cardHigh, content = MaterialTheme.colorScheme.onSurface) }
                }
            }
            if (progressed > 0) item {
                AppCard(color = b.accentSoft, padding = PaddingValues(14.dp)) {
                    Text(
                        "↑ Carico aumentato su $progressed ${if (progressed == 1) "esercizio" else "esercizi"}: la volta scorsa hai chiuso tutte le serie al massimo delle ripetizioni.",
                        color = b.accentText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            item { SectionTitle("Esercizi") }
            itemsIndexed(r.exercises) { i, e -> ExerciseDetailCard(i + 1, e) { info = e } }
            item {
                Text(
                    "I carichi proposti partono dall'ultima volta che hai fatto l'esercizio. Se ancora non l'hai mai fatto, scegli un peso che ti lasci 2 ripetizioni di riserva.",
                    fontSize = 12.sp, color = b.muted,
                )
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp),
        ) {
            AccentButton(
                if (sessionActive) "Riprendi allenamento in corso" else "Inizia questa scheda",
                onStart, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, height = 56.dp,
            )
        }
    }

    info?.let { e -> ExerciseInfoSheet(e.name, e.gifId, MuscleGroup.of(e.group).label, onDismiss = { info = null }) }
}

@Composable
private fun DetailStat(value: String, label: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Brand.colors.card).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Text(label, fontSize = 12.sp, color = Brand.colors.muted)
    }
}

@Composable
private fun ExerciseDetailCard(n: Int, e: ExerciseEntry, onInfo: () -> Unit) {
    val b = Brand.colors
    AppCard(padding = PaddingValues(14.dp)) {
        Row(Modifier.clickable(onClick = onInfo), verticalAlignment = Alignment.CenterVertically) {
            Box {
                ExerciseThumb(e.gifId, e.name, 64.dp, corner = 14.dp)
                Text(
                    "$n", color = b.onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp).clip(RoundedCornerShape(6.dp)).background(b.accent).padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(e.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val target = e.sets.firstOrNull()?.targetReps ?: ""
                Text(
                    listOfNotNull(
                        MuscleGroup.of(e.group).label.takeIf { e.group != null && e.group != MuscleGroup.OTHER.name },
                        "${e.sets.size} × $target",
                        "recupero ${Fmt.clock(e.restSec * 1000L)}",
                    ).joinToString(" · "),
                    fontSize = 12.sp, color = b.muted,
                )
                Text("Tocca per vedere l'esecuzione", fontSize = 11.sp, color = b.accentText, fontWeight = FontWeight.SemiBold)
            }
        }
        if (e.note.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(e.note, fontSize = 13.sp, color = b.muted, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(b.field).padding(10.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.padding(horizontal = 4.dp)) {
            Text("SERIE", Modifier.width(48.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = b.muted)
            Text("PROPOSTA", Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = b.muted)
            Text("VOLTA SCORSA", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = b.muted)
        }
        e.sets.forEachIndexed { j, s ->
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(b.cardHigh).padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${j + 1}", Modifier.width(36.dp), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(Fmt.setLabel(e, s), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (s.progressed) {
                        Spacer(Modifier.width(6.dp))
                        Text("↑", color = b.accentText, fontWeight = FontWeight.Bold)
                    }
                }
                Text(if (s.prevWeight != null) Fmt.prevLabel(s) else "—", fontSize = 13.sp, color = b.muted)
            }
        }
    }
}

/** Riga della lista "Le tue schede" nella home. */
@Composable
fun RoutineRow(r: RoutinePreview, isNext: Boolean, lastDone: Long?, onClick: () -> Unit) {
    val b = Brand.colors
    val letter = r.name.substringBefore(" ").substringBefore("·").trim().ifEmpty { r.name.take(1) }
    AppCard(onClick = onClick, padding = PaddingValues(14.dp), modifier = if (isNext) Modifier.border(1.5.dp, b.accentText, CardShape) else Modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(if (isNext) b.accent else b.cardHigh),
                contentAlignment = Alignment.Center,
            ) {
                Text(letter.take(2), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = if (isNext) b.onAccent else b.accentText)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.name.substringAfter("· ", r.name), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (isNext) { Spacer(Modifier.width(6.dp)); Pill("Prossima") }
                }
                Text(
                    "${r.exercises.size} esercizi · ${r.exercises.sumOf { it.sets.size }} serie · ~${estimatedMinutes(r)} min",
                    fontSize = 12.sp, color = b.muted,
                )
                Text(
                    muscleLabels(r.exercises).take(4).joinToString(" · ").ifEmpty { r.focus },
                    fontSize = 12.sp, color = b.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (lastDone != null) Text("Ultima: ${SimpleDateFormat("EEE d MMM", Locale.ITALIAN).format(Date(lastDone))}", fontSize = 11.sp, color = b.muted)
            }
            Text("›", fontSize = 26.sp, color = b.muted, modifier = Modifier.padding(start = 8.dp))
        }
    }
}
