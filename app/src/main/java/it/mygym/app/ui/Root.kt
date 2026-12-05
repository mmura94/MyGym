package it.mygym.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.mygym.app.AppViewModel

@Composable
fun MyGymRoot(vm: AppViewModel) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (!vm.configured) {
            FirebaseMissingScreen()
            return@Box
        }
        val user by vm.user.collectAsStateWithLifecycle()
        if (user == null) AuthScreen(vm) else MainScreen(vm)
    }
}

@Composable
private fun FirebaseMissingScreen() {
    Column(Modifier.systemBarsPadding().padding(24.dp).verticalScroll(rememberScrollState())) {
        ScreenTitle("Configura Firebase")
        Spacer(Modifier.height(12.dp))
        Text("Questa build non contiene la configurazione cloud. Per account e sincronizzazione:")
        Spacer(Modifier.height(8.dp))
        Bullet("Crea un progetto su console.firebase.google.com")
        Bullet("Aggiungi un'app Android con package com.mmura.mygym")
        Bullet("Abilita Authentication → Email/Password e crea un database Firestore")
        Bullet("Scarica google-services.json in app/ e ricompila (vedi README)")
    }
}

/** Traduce i messaggi di errore più comuni di Firebase Auth. */
private fun friendlyError(raw: String): String = when {
    raw.contains("CONFIGURATION_NOT_FOUND", true) || raw.contains("OPERATION_NOT_ALLOWED", true) ->
        "Accesso con email non attivo: in Firebase Console apri Authentication → Sign-in method e abilita Email/Password."
    raw.contains("INVALID_LOGIN_CREDENTIALS", true) || raw.contains("credential is incorrect", true) || raw.contains("password is invalid", true) ->
        "Email o password non corrette."
    raw.contains("no user record", true) || raw.contains("USER_NOT_FOUND", true) -> "Non esiste un account con questa email."
    raw.contains("already in use", true) || raw.contains("EMAIL_EXISTS", true) -> "Esiste già un account con questa email: usa Accedi."
    raw.contains("badly formatted", true) || raw.contains("INVALID_EMAIL", true) -> "L'indirizzo email non è valido."
    raw.contains("network", true) -> "Nessuna connessione. Controlla la rete e riprova."
    raw.contains("blocked all requests", true) || raw.contains("TOO_MANY", true) -> "Troppi tentativi. Riprova tra qualche minuto."
    else -> raw
}

@Composable
private fun AuthField(value: String, onChange: (String) -> Unit, label: String, password: Boolean = false) {
    val b = Brand.colors
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Email),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = b.accentText, unfocusedBorderColor = b.outline,
            focusedContainerColor = b.field, unfocusedContainerColor = b.field,
            focusedLabelColor = b.accentText, cursorColor = b.accentText,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AuthScreen(vm: AppViewModel) {
    val busy by vm.authBusy.collectAsStateWithLifecycle()
    val message by vm.authMessage.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val valid = email.contains('@') && password.length >= 6
    val b = Brand.colors

    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(40.dp))
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(b.accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.FitnessCenter, null, tint = b.onAccent, modifier = Modifier.size(34.dp))
        }
        Text("MyGym", fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 40.sp)
        Text(
            "Accedi per sincronizzare allenamenti, storico e progressi tra telefono, orologio e cloud.",
            color = b.muted, style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(4.dp))
        AuthField(email, { email = it.trim() }, "Email")
        AuthField(password, { password = it }, "Password (min. 6 caratteri)", password = true)
        message?.let {
            AppCard(color = b.cardHigh, padding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
                Text(friendlyError(it), color = if (it.startsWith("Email per il reset")) b.accentText else b.danger, fontSize = 14.sp)
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = b.accentText, trackColor = b.cardHigh)
        AccentButton("Accedi", { vm.signIn(email, password) }, Modifier.fillMaxWidth(), enabled = valid && !busy)
        SoftButton("Crea account", { if (valid && !busy) vm.register(email, password) }, Modifier.fillMaxWidth())
        TextButton(onClick = { vm.resetPassword(email) }, modifier = Modifier.fillMaxWidth()) {
            Text("Password dimenticata?", color = b.muted)
        }
    }
}
