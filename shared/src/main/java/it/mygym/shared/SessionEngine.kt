package it.mygym.shared

/**
 * Logica pura della sessione, identica su telefono e orologio.
 * Il telefono applica le azioni allo stato autorevole; l'orologio le applica
 * in modo ottimistico sopra l'ultimo stato ricevuto finché non vengono confermate.
 */
object SessionEngine {
    private const val MAX_RECENT = 300

    fun reduce(s: ActiveSession?, a: SessionAction): ActiveSession? = when (a) {
        is StartWorkout -> s ?: a.session
        is FinishWorkout -> if (s?.id == a.sessionId) null else s
        is DiscardWorkout -> if (s?.id == a.sessionId) null else s
        is UpdateSet -> s?.takeIf { it.id == a.sessionId }?.let { updateSet(it, a) } ?: s
        is AddSet -> s?.takeIf { it.id == a.sessionId }?.let { addSet(it, a) } ?: s
        is AdjustRest -> s?.takeIf { it.id == a.sessionId }?.let { adjustRest(it, a) } ?: s
        is SkipRest -> s?.takeIf { it.id == a.sessionId }?.copy(restEndsAt = null) ?: s
    }

    /** Applica un'azione allo stato autorevole (idempotente grazie a recentActionIds). */
    fun apply(env: SessionEnvelope, a: SessionAction, now: Long = System.currentTimeMillis()): SessionEnvelope {
        if (a.id in env.recentActionIds) return env
        return SessionEnvelope(
            session = reduce(env.session, a),
            recentActionIds = (env.recentActionIds + a.id).takeLast(MAX_RECENT),
            ts = maxOf(env.ts + 1, now),
        )
    }

    /** Stato visualizzato: autorevole + azioni locali non ancora confermate. */
    fun view(auth: SessionEnvelope, pending: List<SessionAction>): ActiveSession? =
        pending.filter { it.id !in auth.recentActionIds }
            .sortedBy { it.at }
            .fold(auth.session) { s, a -> reduce(s, a) }

    /** Converte la sessione in allenamento salvato: solo le serie spuntate. */
    fun toRecord(s: ActiveSession, endedAt: Long): WorkoutRecord? {
        val exercises = s.exercises.mapNotNull { e ->
            val sets = e.sets.filter { it.done && it.reps > 0 }.map { RecordSet(it.weight, it.reps) }
            if (sets.isEmpty()) null else RecordExercise(e.exerciseId, e.name, sets)
        }
        if (exercises.isEmpty()) return null
        return WorkoutRecord(s.id, s.routineId, s.routineName, s.programId, s.startedAt, endedAt, exercises)
    }

    private fun updateSet(s: ActiveSession, a: UpdateSet): ActiveSession {
        val ex = s.exercises.getOrNull(a.exIndex) ?: return s
        val old = ex.sets.getOrNull(a.setIndex) ?: return s
        val newSet = old.copy(weight = a.weight.coerceAtLeast(0.0), reps = a.reps.coerceAtLeast(0), done = a.done)
        val sets = ex.sets.toMutableList().also { it[a.setIndex] = newSet }
        val exercises = s.exercises.toMutableList().also { it[a.exIndex] = ex.copy(sets = sets) }
        val startRest = a.done && !old.done && ex.restSec > 0
        return s.copy(
            exercises = exercises,
            restEndsAt = if (startRest) a.at + ex.restSec * 1000L else s.restEndsAt,
            restTotalSec = if (startRest) ex.restSec else s.restTotalSec,
        )
    }

    private fun addSet(s: ActiveSession, a: AddSet): ActiveSession {
        val ex = s.exercises.getOrNull(a.exIndex) ?: return s
        val template = ex.sets.lastOrNull()?.copy(done = false, prevWeight = null, prevReps = null, progressed = false)
            ?: SetEntry("8-12", 0.0, 8)
        val exercises = s.exercises.toMutableList().also { it[a.exIndex] = ex.copy(sets = ex.sets + template) }
        return s.copy(exercises = exercises)
    }

    private fun adjustRest(s: ActiveSession, a: AdjustRest): ActiveSession {
        val end = s.restEndsAt ?: return s
        val newEnd = end + a.deltaSec * 1000L
        return if (newEnd <= a.at) s.copy(restEndsAt = null)
        else s.copy(restEndsAt = newEnd, restTotalSec = (s.restTotalSec + a.deltaSec).coerceAtLeast(1))
    }
}
