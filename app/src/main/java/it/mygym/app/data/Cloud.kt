package it.mygym.app.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import it.mygym.app.content.UserProfile
import it.mygym.shared.ActiveSession
import it.mygym.shared.Codec
import it.mygym.shared.MyGymJson
import it.mygym.shared.Program
import it.mygym.shared.Routine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import it.mygym.shared.DataLayer
import it.mygym.shared.FinishWorkout
import it.mygym.shared.Programs
import it.mygym.shared.RestAlarm
import it.mygym.shared.RoutineCatalog
import it.mygym.shared.SessionAction
import it.mygym.shared.SessionEngine
import it.mygym.shared.SessionEnvelope
import it.mygym.shared.SessionFactory
import it.mygym.shared.WearPaths
import it.mygym.shared.WorkoutRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Struttura Firestore:
 *   users/{uid}                 -> { programId }
 *   users/{uid}/state/active    -> { json: SessionEnvelope, ts }
 *   users/{uid}/workouts/{id}   -> { startedAt, json: WorkoutRecord }
 */
object Cloud {
    fun isConfigured(context: Context) = FirebaseApp.getApps(context).isNotEmpty()
    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    val uid: String? get() = auth.currentUser?.uid

    fun userDoc(uid: String) = db.collection("users").document(uid)
    fun activeDoc(uid: String) = userDoc(uid).collection("state").document("active")
    fun workouts(uid: String) = userDoc(uid).collection("workouts")
}

private suspend fun <T> Task<T>.awaitOrNull(ms: Long): T? = try {
    withTimeout(ms) { await() }
} catch (e: Exception) {
    null
}

/**
 * Stato autorevole della sessione attiva. Il telefono è l'hub: applica le azioni
 * (dall'interfaccia o dall'orologio), salva su Firestore e ripubblica verso l'orologio.
 */
object SessionRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _envelope = MutableStateFlow(SessionEnvelope())
    val envelope: StateFlow<SessionEnvelope> = _envelope.asStateFlow()

    @Volatile private var loadedFor: String? = null
    private var registration: ListenerRegistration? = null
    private var observedUid: String? = null

    @Synchronized
    fun observe(context: Context, uid: String) {
        if (observedUid == uid) return
        registration?.remove()
        observedUid = uid
        val app = context.applicationContext
        registration = Cloud.activeDoc(uid).addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            val env = Codec.decodeEnvelope(snap.getString("json")) ?: SessionEnvelope()
            scope.launch { mutex.withLock { accept(app, uid, env) } }
        }
    }

    @Synchronized
    fun stop() {
        registration?.remove()
        registration = null
        observedUid = null
        loadedFor = null
        _envelope.value = SessionEnvelope()
    }

    private suspend fun accept(context: Context, uid: String, env: SessionEnvelope) {
        val current = _envelope.value
        if (loadedFor == uid && (env.ts < current.ts || env == current)) return
        loadedFor = uid
        _envelope.value = env
        propagate(context, env)
    }

    private suspend fun ensureLoaded(uid: String) {
        if (loadedFor == uid) return
        val snap: DocumentSnapshot? = Cloud.activeDoc(uid).get().awaitOrNull(5_000)
            ?: Cloud.activeDoc(uid).get(Source.CACHE).awaitOrNull(2_000)
        _envelope.value = Codec.decodeEnvelope(snap?.getString("json")) ?: SessionEnvelope()
        loadedFor = uid
    }

    suspend fun dispatch(context: Context, action: SessionAction) {
        val app = context.applicationContext
        val uid = Cloud.uid ?: return
        var finished: WorkoutRecord? = null
        val after = mutex.withLock {
            ensureLoaded(uid)
            val before = _envelope.value
            val next = SessionEngine.apply(before, action)
            if (next == before) return
            if (action is FinishWorkout) {
                finished = before.session?.takeIf { it.id == action.sessionId }?.let { SessionEngine.toRecord(it, action.at) }
            }
            _envelope.value = next
            next
        }
        val writes = mutableListOf<Task<Void>>()
        finished?.let {
            writes += Cloud.workouts(uid).document(it.id).set(mapOf("startedAt" to it.startedAt, "json" to Codec.encode(it)))
        }
        writes += Cloud.activeDoc(uid).set(mapOf("json" to Codec.encode(after), "ts" to after.ts))
        propagate(app, after)
        // Offline le scritture restano in coda locale: non blocchiamo oltre qualche secondo.
        withTimeoutOrNull(3_000) { writes.forEach { runCatching { it.await() } } }
        if (finished != null) PhoneSync.publishRoutines(app)
    }

    suspend fun republish(context: Context) {
        val uid = Cloud.uid ?: return
        mutex.withLock { ensureLoaded(uid) }
        propagate(context.applicationContext, _envelope.value)
    }

    /** Sessione attiva, caricata da Firestore se il processo è appena ripartito (es. pulsante della notifica). */
    suspend fun load(): ActiveSession? {
        val uid = Cloud.uid ?: return null
        return mutex.withLock {
            ensureLoaded(uid)
            _envelope.value.session
        }
    }

    private suspend fun propagate(context: Context, env: SessionEnvelope) {
        RestAlarm.sync(context, env.session?.restEndsAt)
        WorkoutNotification.update(context, env.session)
        DataLayer.put(context, WearPaths.SESSION, Codec.encode(env))
    }
}

object HistoryRepository {
    private val _workouts = MutableStateFlow<List<WorkoutRecord>>(emptyList())
    val workouts: StateFlow<List<WorkoutRecord>> = _workouts.asStateFlow()
    private var registration: ListenerRegistration? = null
    private var observedUid: String? = null

    private fun query(uid: String, limit: Long) =
        Cloud.workouts(uid).orderBy("startedAt", Query.Direction.DESCENDING).limit(limit)

    @Synchronized
    fun observe(uid: String) {
        if (observedUid == uid) return
        registration?.remove()
        observedUid = uid
        registration = query(uid, 1000).addSnapshotListener { snap, _ ->
            if (snap != null) _workouts.value = snap.documents.mapNotNull { Codec.decodeRecord(it.getString("json")) }
        }
    }

    @Synchronized
    fun stop() {
        registration?.remove()
        registration = null
        observedUid = null
        _workouts.value = emptyList()
    }

    suspend fun fetch(uid: String): List<WorkoutRecord> {
        val snap = query(uid, 100).get().awaitOrNull(8_000) ?: query(uid, 100).get(Source.CACHE).awaitOrNull(2_000)
        return snap?.documents?.mapNotNull { Codec.decodeRecord(it.getString("json")) } ?: _workouts.value
    }

    fun delete(uid: String, id: String) {
        Cloud.workouts(uid).document(id).delete()
    }
}

object ProfileRepository {
    private val _programId = MutableStateFlow(Programs.MASS)
    val programId: StateFlow<String> = _programId.asStateFlow()
    private val _profile = MutableStateFlow(UserProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()
    /** Schede personalizzate per programma (assenti = schede consigliate). */
    private val _customRoutines = MutableStateFlow<Map<String, List<Routine>>>(emptyMap())
    val customRoutines: StateFlow<Map<String, List<Routine>>> = _customRoutines.asStateFlow()
    private var registration: ListenerRegistration? = null
    private var observedUid: String? = null

    private fun routinesKey(programId: String) = "routines_$programId"

    private fun apply(snap: DocumentSnapshot) {
        snap.getString("programId")?.let { _programId.value = it }
        snap.getString("profile")?.let { json ->
            runCatching { MyGymJson.decodeFromString<UserProfile>(json) }.getOrNull()?.let { _profile.value = it }
        }
        _customRoutines.value = Programs.all.mapNotNull { p ->
            Codec.decodeRoutines(snap.getString(routinesKey(p.id)))?.takeIf { it.isNotEmpty() }?.let { p.id to it }
        }.toMap()
    }

    @Synchronized
    fun observe(uid: String) {
        if (observedUid == uid) return
        registration?.remove()
        observedUid = uid
        registration = Cloud.userDoc(uid).addSnapshotListener { snap, _ -> if (snap != null) apply(snap) }
    }

    @Synchronized
    fun stop() {
        registration?.remove()
        registration = null
        observedUid = null
        _programId.value = Programs.MASS
        _profile.value = UserProfile()
        _customRoutines.value = emptyMap()
    }

    fun setProgram(uid: String, id: String) {
        _programId.value = id
        Cloud.userDoc(uid).set(mapOf("programId" to id), SetOptions.merge())
    }

    fun saveProfile(uid: String, profile: UserProfile) {
        _profile.value = profile
        Cloud.userDoc(uid).set(mapOf("profile" to MyGymJson.encodeToString(profile)), SetOptions.merge())
    }

    /** null = torna alle schede consigliate. */
    fun saveRoutines(uid: String, programId: String, routines: List<Routine>?) {
        _customRoutines.value = if (routines == null) _customRoutines.value - programId else _customRoutines.value + (programId to routines)
        val value: Any = if (routines == null) FieldValue.delete() else Codec.encodeRoutines(routines)
        Cloud.userDoc(uid).set(mapOf(routinesKey(programId) to value), SetOptions.merge())
    }

    /** Programma effettivo letto da Firestore: usabile anche dal servizio in background. */
    suspend fun fetchProgram(uid: String): Program {
        val snap = Cloud.userDoc(uid).get().awaitOrNull(5_000)
        if (snap != null) apply(snap)
        return Programs.effective(_programId.value, _customRoutines.value)
    }
}

object PhoneSync {
    suspend fun publishCatalog(context: Context, catalog: RoutineCatalog) =
        DataLayer.put(context.applicationContext, WearPaths.ROUTINES, Codec.encode(catalog))

    /** Ricalcola le schede (con carichi dallo storico) leggendo da Firestore: usabile anche dal servizio. */
    suspend fun publishRoutines(context: Context) {
        val uid = Cloud.uid ?: return
        val program = ProfileRepository.fetchProgram(uid)
        val history = HistoryRepository.fetch(uid)
        publishCatalog(context, SessionFactory.catalog(program, history))
    }
}

/** Riceve dall'orologio le azioni (DataItem in coda) e le richieste di sincronizzazione. */
class PhoneWearListenerService : WearableListenerService() {

    override fun onDataChanged(events: DataEventBuffer) {
        val items = events.mapNotNull { ev ->
            val path = ev.dataItem.uri.path ?: return@mapNotNull null
            if (ev.type != DataEvent.TYPE_CHANGED || !path.startsWith(WearPaths.ACTION_PREFIX)) null
            else ev.dataItem.uri to DataLayer.jsonOf(ev.dataItem)
        }
        if (items.isEmpty() || !Cloud.isConfigured(this)) return
        runBlocking {
            items.mapNotNull { Codec.decodeAction(it.second) }
                .sortedBy { it.at }
                .forEach { SessionRepository.dispatch(applicationContext, it) }
            val client = Wearable.getDataClient(this@PhoneWearListenerService)
            items.forEach { (uri, _) -> runCatching { client.deleteDataItems(uri).await() } }
        }
    }

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WearPaths.REQUEST_SYNC || !Cloud.isConfigured(this)) return
        runBlocking {
            SessionRepository.republish(applicationContext)
            PhoneSync.publishRoutines(applicationContext)
        }
    }
}
