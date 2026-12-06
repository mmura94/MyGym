package it.mygym.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.mygym.app.AppViewModel
import it.mygym.app.content.UserProfile
import it.mygym.shared.Fmt
import it.mygym.shared.Programs

@Composable
fun ProfileScreen(vm: AppViewModel) {
    val user by vm.user.collectAsStateWithLifecycle()
    val saved by vm.profile.collectAsStateWithLifecycle()
    val programId by vm.programId.collectAsStateWithLifecycle()
    val nodes by vm.watchNodes.collectAsStateWithLifecycle()
    val vibration by vm.restVibration.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf(saved) }
    LaunchedEffect(saved) { draft = saved }
    val dirty = draft != saved
    val b = Brand.colors

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = NavBarSpace),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(b.accent), contentAlignment = Alignment.Center) {
                    Text(draft.name.take(1).uppercase().ifEmpty { "?" }, color = b.onAccent, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("Profilo", style = MaterialTheme.typography.headlineSmall)
                    Text(user?.email ?: "I tuoi dati e le impostazioni dell'app", fontSize = 13.sp, color = b.muted)
                }
            }
        }

        item {
            Section("Dati personali") {
                Label("Nome")
                AppTextField(draft.name, { draft = draft.copy(name = it.take(30)) }, placeholder = "Il tuo nome")
                Label("Sesso")
                Segmented(listOf(true, false), draft.male, { if (it) "Uomo" else "Donna" }, { draft = draft.copy(male = it) }, container = b.field)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Label("Anno di nascita")
                        NumberInput(draft.birthYear.toString(), { v -> v.toIntOrNull()?.let { if (it in 1930..2015) draft = draft.copy(birthYear = it) } })
                    }
                    Column(Modifier.weight(1f)) {
                        Label("Altezza (cm)")
                        NumberInput(draft.heightCm.toString(), { v -> v.toIntOrNull()?.let { if (it in 120..230) draft = draft.copy(heightCm = it) } })
                    }
                }
                Label("Peso attuale")
                Stepper(
                    "${Fmt.kg(draft.weightKg)} kg",
                    { draft = draft.copy(weightKg = (draft.weightKg - 0.5).coerceAtLeast(35.0), weightUpdatedAt = System.currentTimeMillis()) },
                    { draft = draft.copy(weightKg = (draft.weightKg + 0.5).coerceAtMost(250.0), weightUpdatedAt = System.currentTimeMillis()) },
                    big = true,
                )
                Text("Pesati una volta a settimana, al mattino a digiuno.", fontSize = 12.sp, color = b.muted)
                Label("Circonferenza vita all'ombelico (cm)")
                NumberInput(draft.waistCm?.toString() ?: "", { v -> draft = draft.copy(waistCm = v.toIntOrNull()?.takeIf { it in 40..200 }) }, placeholder = "Facoltativa")
            }
        }

        item {
            Section("Allenamento e obiettivo") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stepper("${draft.trainingDays}", { draft = draft.copy(trainingDays = (draft.trainingDays - 1).coerceAtLeast(1)) },
                        { draft = draft.copy(trainingDays = (draft.trainingDays + 1).coerceAtMost(6)) }, Modifier.weight(1f), "Allenamenti / sett.")
                }
                Label("Obiettivo")
                Segmented(Programs.all.map { it.id }, programId, { Programs.get(it).shortName }, vm::setProgram, container = b.field)
            }
        }

        if (dirty) item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("Annulla", { draft = saved }, Modifier.weight(1f))
                AccentButton("Salva dati", { vm.saveProfile(draft) }, Modifier.weight(2f))
            }
        }

        item { PhaseAdvice(draft) }

        item {
            Section("Aspetto") {
                Segmented(ThemeMode.entries, themeMode, { it.label }, vm::setThemeMode, container = b.field)
                Text("Con \"Sistema\" l'app segue il tema di Android. L'orologio usa sempre il tema scuro.", fontSize = 12.sp, color = b.muted)
            }
        }

        item {
            Section("Orologio") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Watch, null, tint = b.accentText)
                    Spacer(Modifier.width(10.dp))
                    Text(if (nodes.isEmpty()) "Nessun orologio connesso" else "Connesso: ${nodes.joinToString()}", Modifier.weight(1f))
                }
                AccentButton("Sincronizza orologio", vm::syncWatch, Modifier.fillMaxWidth(), height = 48.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Vibrazione a fine recupero sul telefono")
                        Text("Sull'orologio è sempre attiva.", fontSize = 12.sp, color = b.muted)
                    }
                    Switch(
                        checked = vibration, onCheckedChange = vm::setRestVibration,
                        colors = SwitchDefaults.colors(checkedTrackColor = b.accent, checkedThumbColor = b.onAccent),
                    )
                }
            }
        }

        item {
            val checked by vm.updateChecked.collectAsStateWithLifecycle()
            Section("App") {
                Text("Versione ${vm.versionName}", fontSize = 14.sp)
                SoftButton("Controlla aggiornamenti", { vm.checkUpdates(manual = true) }, Modifier.fillMaxWidth())
                checked?.let { Text(it, fontSize = 12.sp, color = b.muted) }
                Text("Gli aggiornamenti arrivano da soli: all'apertura l'app controlla se c'è una versione nuova.", fontSize = 12.sp, color = b.muted)
            }
        }
        item { SoftButton("Esci dall'account", vm::signOut, Modifier.fillMaxWidth()) }
        item {
            Text(
                "Le indicazioni di allenamento sono generali. In presenza di patologie o dubbi, confrontati con un medico.",
                fontSize = 12.sp, color = b.muted,
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    AppCard {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Brand.colors.muted)
}

@Composable
private fun NumberInput(value: String, onValid: (String) -> Unit, placeholder: String = "") {
    var text by remember(value) { mutableStateOf(value) }
    AppTextField(text, { v -> if (v.length <= 4 && v.all(Char::isDigit)) { text = v; onValid(v) } }, placeholder = placeholder, numeric = true)
}

@Composable
private fun PhaseAdvice(p: UserProfile) {
    val half = p.heightCm / 2
    val waist = p.waistCm
    val text = when {
        waist == null -> "Inserisci la circonferenza vita: con altezza e peso è il dato più utile per scegliere tra massa e definizione."
        waist < half -> "Vita $waist cm, sotto la metà della tua altezza ($half cm): puoi partire con la MASSA. Ricontrolla la misura ogni 2 settimane."
        else -> "Vita $waist cm, pari o sopra la metà della tua altezza ($half cm): fai prima 8-12 settimane di DEFINIZIONE, poi passa alla massa."
    }
    AppCard {
        Text("Massa o definizione?", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
