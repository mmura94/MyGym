package it.mygym.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import it.mygym.app.data.Cloud
import it.mygym.app.data.HistoryRepository
import it.mygym.app.data.PhoneSync
import it.mygym.app.data.ProfileRepository
import it.mygym.app.data.SessionRepository
import it.mygym.app.ui.ThemeMode
import it.mygym.app.content.NutritionCalc
import it.mygym.app.content.Targets
import it.mygym.app.content.UserProfile
import it.mygym.shared.Program
import it.mygym.shared.Routine
import it.mygym.shared.Actions
import it.mygym.shared.ActiveSession
import it.mygym.shared.DataLayer
import it.mygym.shared.Haptics
import it.mygym.shared.Programs
import it.mygym.shared.RoutineCatalog
import it.mygym.shared.RoutinePreview
import it.mygym.shared.SessionAction
import it.mygym.shared.SessionFactory
import it.mygym.shared.WorkoutRecord
import it.mygym.shared.Updater
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val configured: Boolean = BuildConfig.HAS_FIREBASE && Cloud.isConfigured(app)

    private val _user = MutableStateFlow(if (configured) Cloud.auth.currentUser else null)
    val user: StateFlow<FirebaseUser?> = _user.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()
    private val _authMessage = MutableStateFlow<String?>(null)
    val authMessage: StateFlow<String?> = _authMessage.asStateFlow()

    private val _watchNodes = MutableStateFlow<List<String>>(emptyList())
    val watchNodes: StateFlow<List<String>> = _watchNodes.asStateFlow()

    private val _restVibration = MutableStateFlow(Haptics.isEnabled(app))
    val restVibration: StateFlow<Boolean> = _restVibration.asStateFlow()

    private val prefs = app.getSharedPreferences("mygym_ui", android.content.Context.MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", null) ?: "") }.getOrDefault(ThemeMode.SYSTEM),
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
        _themeMode.value = mode
    }

    val workouts: StateFlow<List<WorkoutRecord>> = HistoryRepository.workouts
    val programId: StateFlow<String> = ProfileRepository.programId
    val session: StateFlow<ActiveSession?> = SessionRepository.envelope
        .map { it.session }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionRepository.envelope.value.session)
    val profile: StateFlow<UserProfile> = ProfileRepository.profile
    val customRoutines: StateFlow<Map<String, List<Routine>>> = ProfileRepository.customRoutines
    val program: StateFlow<Program> = combine(programId, customRoutines) { p, c -> Programs.effective(p, c) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Programs.effective(programId.value, customRoutines.value))
    val catalog: StateFlow<RoutineCatalog> = combine(program, workouts) { p, w -> SessionFactory.catalog(p, w) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionFactory.catalog(program.value, workouts.value))
    val targets: StateFlow<Targets> = combine(profile, programId) { pr, id -> NutritionCalc.targets(pr, id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, NutritionCalc.targets(profile.value, programId.value))

    private val authListener = FirebaseAuth.AuthStateListener { a ->
        _user.value = a.currentUser
        onUser(a.currentUser)
    }

    init {
        if (configured) {
            Cloud.auth.addAuthStateListener(authListener)
            // Le schede per l'orologio si aggiornano quando cambiano programma o storico.
            viewModelScope.launch {
                catalog.drop(1).collectLatest { c ->
                    delay(1_500)
                    if (_user.value != null) PhoneSync.publishCatalog(getApplication(), c)
                }
            }
        }
        refreshWatch()
    }

    private fun onUser(u: FirebaseUser?) {
        val app = getApplication<Application>()
        if (u != null) {
            SessionRepository.observe(app, u.uid)
            HistoryRepository.observe(u.uid)
            ProfileRepository.observe(u.uid)
            viewModelScope.launch {
                delay(2_000)
                PhoneSync.publishCatalog(app, catalog.value)
            }
        } else {
            SessionRepository.stop()
            HistoryRepository.stop()
            ProfileRepository.stop()
        }
    }

    // ------------------------------------------------------------ Allenamento
    private fun dispatch(a: SessionAction) {
        viewModelScope.launch { SessionRepository.dispatch(getApplication(), a) }
    }

    fun start(preview: RoutinePreview) {
        if (session.value == null) dispatch(Actions.start(SessionFactory.start(preview)))
    }

    fun updateSet(s: ActiveSession, ex: Int, set: Int, weight: Double, reps: Int, done: Boolean) =
        dispatch(Actions.updateSet(s, ex, set, weight, reps, done))

    fun addSet(s: ActiveSession, ex: Int) = dispatch(Actions.addSet(s, ex))
    fun adjustRest(s: ActiveSession, delta: Int) = dispatch(Actions.adjustRest(s, delta))
    fun skipRest(s: ActiveSession) = dispatch(Actions.skipRest(s))
    fun finish(s: ActiveSession) = dispatch(Actions.finish(s))
    fun discard(s: ActiveSession) = dispatch(Actions.discard(s))

    fun setProgram(id: String) {
        Cloud.uid?.let { ProfileRepository.setProgram(it, id) }
    }

    fun saveProfile(p: UserProfile) {
        val uid = Cloud.uid
        if (uid != null) ProfileRepository.saveProfile(uid, p)
    }

    /** Salva le schede del programma attivo; null ripristina quelle consigliate. */
    fun saveRoutines(routines: List<Routine>?) {
        val uid = Cloud.uid ?: return
        ProfileRepository.saveRoutines(uid, programId.value, routines)
    }

    fun deleteWorkout(id: String) {
        Cloud.uid?.let { HistoryRepository.delete(it, id) }
    }

    // ---------------------------------------------------------------- Account
    private fun authCall(block: () -> com.google.android.gms.tasks.Task<*>) {
        _authBusy.value = true
        _authMessage.value = null
        try {
            block().addOnCompleteListener { t ->
                _authBusy.value = false
                _authMessage.value = t.exception?.localizedMessage
            }
        } catch (e: Exception) {
            _authBusy.value = false
            _authMessage.value = e.localizedMessage
        }
    }

    fun signIn(email: String, password: String) = authCall { Cloud.auth.signInWithEmailAndPassword(email.trim(), password) }
    fun register(email: String, password: String) = authCall { Cloud.auth.createUserWithEmailAndPassword(email.trim(), password) }

    fun resetPassword(email: String) {
        if (email.isBlank()) {
            _authMessage.value = "Inserisci la tua email."
            return
        }
        Cloud.auth.sendPasswordResetEmail(email.trim()).addOnCompleteListener { t ->
            _authMessage.value = t.exception?.localizedMessage ?: "Email per il reset inviata."
        }
    }

    fun signOut() = Cloud.auth.signOut()

    // --------------------------------------------------------------- Orologio
    fun refreshWatch() {
        viewModelScope.launch { _watchNodes.value = DataLayer.connectedNodeNames(getApplication()) }
    }

    fun syncWatch() {
        viewModelScope.launch {
            SessionRepository.republish(getApplication())
            PhoneSync.publishCatalog(getApplication(), catalog.value)
            _watchNodes.value = DataLayer.connectedNodeNames(getApplication())
        }
    }

    fun setRestVibration(enabled: Boolean) {
        Haptics.setEnabled(getApplication(), enabled)
        _restVibration.value = enabled
    }

    // ---------------------------------------------------------- Aggiornamenti
    private val _update = MutableStateFlow<Updater.Available?>(null)
    val update: StateFlow<Updater.Available?> = _update.asStateFlow()
    val updateState: StateFlow<Updater.State> = Updater.state
    private val _updateDismissed = MutableStateFlow(false)
    val updateDismissed: StateFlow<Boolean> = _updateDismissed.asStateFlow()
    private val _updateChecked = MutableStateFlow<String?>(null)
    /** Esito dell'ultimo controllo manuale, mostrato nel Profilo. */
    val updateChecked: StateFlow<String?> = _updateChecked.asStateFlow()
    private var lastUpdateCheck = 0L
    val versionName: String = Updater.currentVersionName(app)

    /** Controllo automatico all'apertura dell'app (al massimo ogni 30 minuti). */
    fun checkUpdates(manual: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!manual && now - lastUpdateCheck < 30 * 60_000) return
        lastUpdateCheck = now
        viewModelScope.launch {
            if (manual) _updateChecked.value = "Controllo in corso…"
            val u = Updater.check(getApplication(), Updater.Target.PHONE)
            _update.value = u
            if (manual) {
                _updateDismissed.value = false
                _updateChecked.value = if (u == null) "Hai già l'ultima versione ($versionName)." else null
            }
        }
    }

    fun dismissUpdate() { _updateDismissed.value = true; Updater.reset() }

    fun installUpdate() {
        val u = _update.value ?: return
        val ctx = getApplication<Application>()
        if (!Updater.canInstall(ctx)) {
            Updater.openInstallPermissionSettings(ctx)
            return
        }
        viewModelScope.launch { Updater.downloadAndInstall(ctx, u) }
    }

    override fun onCleared() {
        if (configured) Cloud.auth.removeAuthStateListener(authListener)
    }
}
