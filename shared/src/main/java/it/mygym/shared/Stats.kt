package it.mygym.shared

data class ExercisePoint(val date: Long, val maxWeight: Double, val e1rm: Double, val volume: Double, val maxReps: Int)

data class ExercisePr(
    val exerciseId: String,
    val name: String,
    val maxWeight: Double,
    val maxWeightReps: Int,
    val bestE1rm: Double,
    val bestSetVolume: Double,
    val maxReps: Int,
    val sessions: Int,
    val lastDate: Long,
)

object Stats {
    /** 1RM stimato (Epley). */
    fun e1rm(w: Double, r: Int): Double = when {
        r <= 0 || w <= 0 -> 0.0
        r == 1 -> w
        else -> w * (1 + r / 30.0)
    }

    private fun score(s: RecordSet) = if (s.weight > 0) e1rm(s.weight, s.reps) else s.reps.toDouble()

    fun points(history: List<WorkoutRecord>, exerciseId: String): List<ExercisePoint> =
        history.sortedBy { it.startedAt }.mapNotNull { rec ->
            val sets = rec.exercises.filter { it.exerciseId == exerciseId }.flatMap { it.sets }
            if (sets.isEmpty()) null
            else ExercisePoint(
                date = rec.startedAt,
                maxWeight = sets.maxOf { it.weight },
                e1rm = sets.maxOf { e1rm(it.weight, it.reps) },
                volume = sets.sumOf { it.weight * it.reps },
                maxReps = sets.maxOf { it.reps },
            )
        }

    fun prs(history: List<WorkoutRecord>): List<ExercisePr> =
        history.flatMap { rec -> rec.exercises.map { rec to it } }
            .groupBy { it.second.exerciseId }
            .map { (id, list) ->
                val sets = list.flatMap { it.second.sets }
                val top = sets.maxWith(compareBy<RecordSet>({ it.weight }, { it.reps }))
                ExercisePr(
                    exerciseId = id,
                    name = list.first().second.name,
                    maxWeight = top.weight,
                    maxWeightReps = top.reps,
                    bestE1rm = sets.maxOf { e1rm(it.weight, it.reps) },
                    bestSetVolume = sets.maxOf { it.weight * it.reps },
                    maxReps = sets.maxOf { it.reps },
                    sessions = list.map { it.first.id }.distinct().size,
                    lastDate = list.maxOf { it.first.startedAt },
                )
            }
            .sortedByDescending { it.lastDate }

    /** Per ogni allenamento, gli esercizi in cui è stato battuto il record precedente. */
    fun prExercisesByRecord(history: List<WorkoutRecord>): Map<String, Set<String>> {
        val best = mutableMapOf<String, Double>()
        val result = mutableMapOf<String, MutableSet<String>>()
        history.sortedBy { it.startedAt }.forEach { rec ->
            rec.exercises.forEach { ex ->
                val v = ex.sets.maxOfOrNull { score(it) } ?: return@forEach
                val prev = best[ex.exerciseId]
                if (prev != null && v > prev) result.getOrPut(rec.id) { mutableSetOf() }.add(ex.exerciseId)
                if (prev == null || v > prev) best[ex.exerciseId] = v
            }
        }
        return result
    }

    fun workoutsLastDays(history: List<WorkoutRecord>, days: Int, now: Long = System.currentTimeMillis()) =
        history.count { now - it.startedAt <= days * 86_400_000L }
}
