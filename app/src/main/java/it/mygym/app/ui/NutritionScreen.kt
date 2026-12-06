@file:OptIn(ExperimentalLayoutApi::class)

package it.mygym.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.mygym.app.AppViewModel
import it.mygym.app.content.Foods
import it.mygym.app.content.GuideSection
import it.mygym.app.content.Macro
import it.mygym.app.content.MealPlanner
import it.mygym.app.content.MealSlot
import it.mygym.app.content.NutritionGuide
import it.mygym.app.content.fmtPortions
import it.mygym.shared.Programs
import java.text.NumberFormat
import java.util.Locale

private fun kcal(n: Int) = NumberFormat.getIntegerInstance(Locale.ITALIAN).format(n)

@Composable
private fun macroColors(m: Macro): Pair<Color, Color> {
    val b = Brand.colors
    return when (m) {
        Macro.PROTEIN -> b.accentSoft to b.accentText
        Macro.CARBS -> b.restSoft to b.restText
        Macro.FAT -> b.infoSoft to b.infoText
    }
}

@Composable
fun NutritionScreen(vm: AppViewModel) {
    val programId by vm.programId.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val targets by vm.targets.collectAsStateWithLifecycle()
    var training by rememberSaveable { mutableStateOf(true) }
    val plan = remember(targets, profile, training) { MealPlanner.plan(targets, profile, training) }
    val b = Brand.colors
    val phase = Programs.get(programId).shortName

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = NavBarSpace),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Nutrizione", overline = "Guida $phase · metodo a porzioni") }
        item { Segmented(listOf(true, false), training, { if (it) "Giorno di allenamento" else "Giorno di riposo" }, { training = it }) }
        item {
            AppCard {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(kcal(targets.kcal(training)), fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 34.sp)
                    Text(" kcal", color = b.muted, fontSize = 15.sp, modifier = Modifier.padding(bottom = 6.dp))
                    Spacer(Modifier.weight(1f))
                    val delta = targets.kcal(training) - targets.tdee
                    Text(
                        (if (delta >= 0) "Surplus +" else "Deficit ") + kcal(delta) + " kcal",
                        color = b.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MacroCell(Macro.PROTEIN, "${targets.protein} g", "${fmtPortions(plan.p)} porz.", Modifier.weight(1f))
                    MacroCell(Macro.CARBS, "${targets.carbs(training)} g", "${fmtPortions(plan.c)} porz.", Modifier.weight(1f))
                    MacroCell(Macro.FAT, "${targets.fat} g", "${fmtPortions(plan.f)} porz.", Modifier.weight(1f))
                }
            }
        }
        item { Text(NutritionGuide.intro(programId, profile.name), style = MaterialTheme.typography.bodyMedium, color = b.muted) }
        item { SectionTitle("La tua giornata") }
        items(plan.meals) { MealCard(it, profile.excludedFoods) }
        item { SectionTitle("Tabella delle porzioni") }
        item { Text("Ogni riga vale 1 porzione. Scegli liberamente all'interno dello stesso gruppo.", style = MaterialTheme.typography.bodySmall, color = b.muted) }
        items(Macro.entries) { PortionCard(it, profile.excludedFoods) }
        item { VegCard(profile.excludedFoods) }
        item { SectionTitle("Linee guida") }
        items(listOf(NutritionGuide.howTo, NutritionGuide.adjust(programId), NutritionGuide.timing, NutritionGuide.weekly, NutritionGuide.supplements, NutritionGuide.lifestyle)) {
            GuideCard(it, initiallyOpen = it == NutritionGuide.howTo)
        }
        item {
            Text(
                "Indicazioni generali per una persona sana. In presenza di patologie o dubbi confrontati con un medico o un nutrizionista.",
                style = MaterialTheme.typography.bodySmall, color = b.muted,
            )
        }
    }
}

@Composable
private fun MacroCell(m: Macro, grams: String, portions: String, modifier: Modifier) {
    val (_, text) = macroColors(m)
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(text))
        Spacer(Modifier.height(8.dp))
        Text(grams, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("${m.label} · $portions", fontSize = 12.sp, color = Brand.colors.muted)
    }
}

@Composable
private fun MacroPill(m: Macro, portions: Double) {
    val (bg, fg) = macroColors(m)
    Pill("${m.short} ${fmtPortions(portions)}", container = bg, content = fg)
}

@Composable
private fun MealCard(meal: MealSlot, excluded: List<String>) {
    val b = Brand.colors
    AppCard(padding = PaddingValues(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(meal.time, Modifier.width(42.dp).padding(top = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = b.muted)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(meal.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (meal.p > 0) MacroPill(Macro.PROTEIN, meal.p)
                    if (meal.c > 0) MacroPill(Macro.CARBS, meal.c)
                    if (meal.f > 0) MacroPill(Macro.FAT, meal.f)
                }
                meal.note?.let { Text(it, fontSize = 12.sp, fontStyle = FontStyle.Italic, color = b.muted) }
                val choices = remember(meal, excluded) { meal.choices(excluded) }
                var selected by rememberSaveable(meal.name) { mutableIntStateOf(0) }
                val current = choices[selected.coerceIn(0, choices.lastIndex)]
                if (choices.size > 1) {
                    Text("Scegli un'alternativa", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = b.muted, letterSpacing = 0.6.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        choices.forEachIndexed { i, choice ->
                            val on = choice === current
                            Text(
                                choice.label,
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (on) b.accent else b.cardHigh)
                                    .clickable { selected = i }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                color = if (on) b.onAccent else MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1,
                            )
                        }
                    }
                } else {
                    Text("Esempio", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = b.muted, letterSpacing = 0.6.sp)
                }
                current.lines.forEach { Text("• $it", fontSize = 13.sp, lineHeight = 18.sp) }
            }
        }
    }
}

@Composable
private fun PortionCard(m: Macro, excluded: List<String>) {
    var open by rememberSaveable(m) { mutableStateOf(false) }
    val (bg, fg) = macroColors(m)
    val foods = Foods.of(m).filter { f -> excluded.none { it.isNotBlank() && f.name.contains(it.trim(), true) } }
    AppCard(onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(m.short, container = bg, content = fg)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(m.label, fontWeight = FontWeight.SemiBold)
                Text(m.portion, fontSize = 12.sp, color = Brand.colors.muted)
            }
            Text(if (open) "Chiudi" else "${foods.size} alimenti", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Brand.colors.accentText)
        }
        if (open) {
            Spacer(Modifier.height(10.dp))
            foods.forEach { f ->
                Row(Modifier.padding(vertical = 5.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(f.name, fontSize = 14.sp)
                        f.note?.let { Text(it, fontSize = 11.sp, color = Brand.colors.muted) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(f.amount(1.0), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VegCard(excluded: List<String>) {
    val veg = Foods.vegetables.filter { v -> excluded.none { it.isNotBlank() && v.contains(it.trim(), true) } }
    AppCard {
        Text("Verdure · libere", fontWeight = FontWeight.SemiBold)
        Text("A pranzo e a cena, almeno 200-300 g. Variale per colore.", fontSize = 12.sp, color = Brand.colors.muted)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            veg.forEach { Pill(it, container = Brand.colors.cardHigh, content = MaterialTheme.colorScheme.onSurface) }
        }
        if (excluded.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Esclusi dal profilo: ${excluded.joinToString(", ")}.", fontSize = 11.sp, color = Brand.colors.muted)
        }
    }
}

@Composable
private fun GuideCard(section: GuideSection, initiallyOpen: Boolean) {
    var open by rememberSaveable(section.title) { mutableStateOf(initiallyOpen) }
    AppCard(onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(section.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (open) "−" else "+", fontSize = 20.sp, color = Brand.colors.accentText, fontWeight = FontWeight.Bold)
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            section.items.forEach { Bullet(it) }
        }
    }
}
