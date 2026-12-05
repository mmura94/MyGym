package it.mygym.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.mygym.app.AppViewModel
import it.mygym.shared.Updater

/** Finestra "Nuova versione disponibile" con avanzamento del download. */
@Composable
fun UpdateDialog(vm: AppViewModel) {
    val update by vm.update.collectAsStateWithLifecycle()
    val dismissed by vm.updateDismissed.collectAsStateWithLifecycle()
    val state by vm.updateState.collectAsStateWithLifecycle()
    val u = update ?: return
    if (dismissed) return
    val b = Brand.colors
    val busy = state is Updater.State.Downloading || state is Updater.State.Installing

    AlertDialog(
        onDismissRequest = { if (!busy) vm.dismissUpdate() },
        title = { Text("Nuova versione ${u.file.versionName}") },
        text = {
            Column {
                Text("Hai la ${vm.versionName}.", color = b.muted, fontSize = 13.sp)
                if (u.notes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(u.notes, fontSize = 14.sp)
                }
                Spacer(Modifier.height(12.dp))
                when (val s = state) {
                    is Updater.State.Downloading -> {
                        Text("Download ${(s.progress * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth(), color = b.accentText, trackColor = b.cardHigh)
                    }
                    Updater.State.Installing -> Text("Installazione… se Android chiede conferma tocca \"Aggiorna\".", fontSize = 13.sp)
                    is Updater.State.Failed -> Text(s.message, color = b.danger, fontSize = 13.sp)
                    Updater.State.Idle -> Text(
                        "I tuoi dati restano: sono nel cloud e l'app si aggiorna sul posto. La prima volta Android ti chiede di consentire a MyGym di installare app.",
                        color = b.muted, fontSize = 12.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = vm::installUpdate, enabled = !busy) {
                Text(if (state is Updater.State.Failed) "Riprova" else "Aggiorna", fontWeight = FontWeight.Bold, color = b.accentText)
            }
        },
        dismissButton = { if (!busy) TextButton(onClick = vm::dismissUpdate) { Text("Più tardi") } },
    )
}
