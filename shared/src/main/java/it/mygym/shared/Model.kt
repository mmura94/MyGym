package it.mygym.shared

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

val MyGymJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "type"
}

/** Percorsi del Wear Data Layer condivisi tra telefono e orologio. */
object WearPaths {
    const val SESSION = "/mygym/session"
    const val ROUTINES = "/mygym/routines"
    const val ACTION_PREFIX = "/mygym/action/"
    const val REQUEST_SYNC = "/mygym/request_sync"
}

@Serializable
data class SetEntry(
    val targetReps: String,
    val weight: Double,
    val reps: Int,
    val done: Boolean = false,
    val prevWeight: Double? = null,
    val prevReps: Int? = null,
    /** true se il carico è stato aumentato automaticamente (doppia progressione). */
    val progressed: Boolean = false,
)

@Serializable
data class ExerciseEntry(
    val exerciseId: String,
    val name: String,
    val restSec: Int,
    val step: Double = 2.5,
    val bodyweight: Boolean = false,
    val note: String = "",
    val sets: List<SetEntry>,
    val gifId: String? = null,
    val group: String? = null,
)

@Serializable
data class ActiveSession(
    val id: String,
    val routineId: String,
    val routineName: String,
    val programId: String,
    val startedAt: Long,
    val exercises: List<ExerciseEntry>,
    val restEndsAt: Long? = null,
    val restTotalSec: Int = 0,
) {
    val doneSets: Int get() = exercises.sumOf { e -> e.sets.count { it.done } }
    val totalSets: Int get() = exercises.sumOf { it.sets.size }
}

/** Stato autorevole pubblicato dal telefono: sessione attiva + id delle azioni già applicate. */
@Serializable
data class SessionEnvelope(
    val session: ActiveSession? = null,
    val recentActionIds: List<String> = emptyList(),
    val ts: Long = 0,
)

@Serializable
data class RoutinePreview(
    val routineId: String,
    val programId: String,
    val name: String,
    val focus: String,
    val exercises: List<ExerciseEntry>,
)

@Serializable
data class RoutineCatalog(
    val programId: String,
    val programName: String,
    val routines: List<RoutinePreview>,
    val nextRoutineId: String? = null,
)

@Serializable
data class RecordSet(val weight: Double, val reps: Int)

@Serializable
data class RecordExercise(val exerciseId: String, val name: String, val sets: List<RecordSet>)

@Serializable
data class WorkoutRecord(
    val id: String,
    val routineId: String,
    val routineName: String,
    val programId: String,
    val startedAt: Long,
    val endedAt: Long,
    val exercises: List<RecordExercise>,
) {
    val volume: Double get() = exercises.sumOf { e -> e.sets.sumOf { it.weight * it.reps } }
    val setCount: Int get() = exercises.sumOf { it.sets.size }
    val durationMin: Int get() = ((endedAt - startedAt) / 60_000).toInt()
}

// ---------------------------------------------------------------- Azioni

@Serializable
sealed interface SessionAction {
    val id: String
    val at: Long
}

@Serializable
@SerialName("start")
data class StartWorkout(override val id: String, override val at: Long, val session: ActiveSession) : SessionAction

@Serializable
@SerialName("set")
data class UpdateSet(
    override val id: String,
    override val at: Long,
    val sessionId: String,
    val exIndex: Int,
    val setIndex: Int,
    val weight: Double,
    val reps: Int,
    val done: Boolean,
) : SessionAction

@Serializable
@SerialName("add_set")
data class AddSet(override val id: String, override val at: Long, val sessionId: String, val exIndex: Int) : SessionAction

@Serializable
@SerialName("rest")
data class AdjustRest(override val id: String, override val at: Long, val sessionId: String, val deltaSec: Int) : SessionAction

@Serializable
@SerialName("skip_rest")
data class SkipRest(override val id: String, override val at: Long, val sessionId: String) : SessionAction

@Serializable
@SerialName("finish")
data class FinishWorkout(override val id: String, override val at: Long, val sessionId: String) : SessionAction

@Serializable
@SerialName("discard")
data class DiscardWorkout(override val id: String, override val at: Long, val sessionId: String) : SessionAction

/** Costruttori comodi: generano id univoco e timestamp. */
object Actions {
    private fun id() = UUID.randomUUID().toString()
    private fun now() = System.currentTimeMillis()

    fun start(session: ActiveSession) = StartWorkout(id(), now(), session)
    fun updateSet(s: ActiveSession, ex: Int, set: Int, weight: Double, reps: Int, done: Boolean) =
        UpdateSet(id(), now(), s.id, ex, set, weight, reps, done)
    fun addSet(s: ActiveSession, ex: Int) = AddSet(id(), now(), s.id, ex)
    fun adjustRest(s: ActiveSession, deltaSec: Int) = AdjustRest(id(), now(), s.id, deltaSec)
    fun skipRest(s: ActiveSession) = SkipRest(id(), now(), s.id)
    fun finish(s: ActiveSession) = FinishWorkout(id(), now(), s.id)
    fun discard(s: ActiveSession) = DiscardWorkout(id(), now(), s.id)
}

object Codec {
    fun encode(a: SessionAction): String = MyGymJson.encodeToString<SessionAction>(a)
    fun decodeAction(json: String?): SessionAction? =
        json?.let { runCatching { MyGymJson.decodeFromString<SessionAction>(it) }.getOrNull() }

    fun encode(e: SessionEnvelope): String = MyGymJson.encodeToString(e)
    fun decodeEnvelope(json: String?): SessionEnvelope? =
        json?.let { runCatching { MyGymJson.decodeFromString<SessionEnvelope>(it) }.getOrNull() }

    fun encode(c: RoutineCatalog): String = MyGymJson.encodeToString(c)
    fun decodeCatalog(json: String?): RoutineCatalog? =
        json?.let { runCatching { MyGymJson.decodeFromString<RoutineCatalog>(it) }.getOrNull() }

    fun encode(r: WorkoutRecord): String = MyGymJson.encodeToString(r)
    fun decodeRecord(json: String?): WorkoutRecord? =
        json?.let { runCatching { MyGymJson.decodeFromString<WorkoutRecord>(it) }.getOrNull() }

    fun encodeRoutines(r: List<Routine>): String = MyGymJson.encodeToString(r)
    fun decodeRoutines(json: String?): List<Routine>? =
        json?.let { runCatching { MyGymJson.decodeFromString<List<Routine>>(it) }.getOrNull() }

    fun encodeActions(list: List<SessionAction>): String = MyGymJson.encodeToString<List<SessionAction>>(list)
    fun decodeActions(json: String?): List<SessionAction> =
        json?.let { runCatching { MyGymJson.decodeFromString<List<SessionAction>>(it) }.getOrNull() } ?: emptyList()
}
