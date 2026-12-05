package it.mygym.wear

import android.content.Context
import it.mygym.shared.ActiveSession
import it.mygym.shared.Codec
import it.mygym.shared.DataLayer
import it.mygym.shared.RestAlarm
import it.mygym.shared.RoutineCatalog
import it.mygym.shared.SessionAction
import it.mygym.shared.SessionEngine
import it.mygym.shared.SessionEnvelope
import it.mygym.shared.WearPaths
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Stato dell'orologio: ultimo stato autorevole ricevuto dal telefono + azioni locali
 * in attesa di conferma (applicate subito, così l'interfaccia risponde anche offline).
 */
object WearStore {
    private const val PREFS = "mygym_wear"
    private const val K_AUTH = "auth"
    private const val K_PENDING = "pending"
    private const val K_CATALOG = "catalog"
    private const val PENDING_TTL = 6 * 3_600_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val auth = MutableStateFlow(SessionEnvelope())
    private val pending = MutableStateFlow<List<SessionAction>>(emptyList())
    private val _catalog = MutableStateFlow<RoutineCatalog?>(null)
    val catalog: StateFlow<RoutineCatalog?> = _catalog.asStateFlow()

    val session: StateFlow<ActiveSession?> = combine(auth, pending) { a, p -> SessionEngine.view(a, p) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    private var app: Context? = null

    @Synchronized
    fun init(context: Context) {
        if (app != null) return
        val ctx = context.applicationContext
        app = ctx
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        Codec.decodeEnvelope(prefs.getString(K_AUTH, null))?.let { auth.value = it }
        pending.value = Codec.decodeActions(prefs.getString(K_PENDING, null))
        Codec.decodeCatalog(prefs.getString(K_CATALOG, null))?.let { _catalog.value = it }

        scope.launch {
            DataLayer.read(ctx, WearPaths.SESSION)?.let { onSession(it) }
            DataLayer.read(ctx, WearPaths.ROUTINES)?.let { onCatalog(it) }
        }
        scope.launch {
            session.collect { s ->
                RestAlarm.sync(ctx, s?.restEndsAt)
                WorkoutService.sync(ctx, s)
            }
        }
    }

    @Synchronized
    fun onSession(json: String) {
        val env = Codec.decodeEnvelope(json) ?: return
        if (env.ts < auth.value.ts) return
        val cutoff = System.currentTimeMillis() - PENDING_TTL
        auth.value = env
        pending.value = pending.value.filter { it.id !in env.recentActionIds && it.at > cutoff }
        persist()
    }

    @Synchronized
    fun onCatalog(json: String) {
        val c = Codec.decodeCatalog(json) ?: return
        _catalog.value = c
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putString(K_CATALOG, json)?.apply()
    }

    fun dispatch(action: SessionAction) {
        val ctx = app ?: return
        synchronized(this) {
            pending.value = pending.value + action
            persist()
        }
        // Ogni azione è un DataItem univoco: il Data Layer lo consegna appena il telefono è raggiungibile.
        scope.launch { DataLayer.put(ctx, WearPaths.ACTION_PREFIX + action.id, Codec.encode(action)) }
    }

    fun requestSync() {
        val ctx = app ?: return
        scope.launch { DataLayer.sendToAll(ctx, WearPaths.REQUEST_SYNC) }
    }

    private fun persist() {
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putString(K_AUTH, Codec.encode(auth.value))
            ?.putString(K_PENDING, Codec.encodeActions(pending.value))
            ?.apply()
    }
}
