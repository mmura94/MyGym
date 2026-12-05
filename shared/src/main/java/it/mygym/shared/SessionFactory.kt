package it.mygym.shared

import java.util.UUID

/** Prepara le schede con i carichi precompilati dallo storico (doppia progressione). */
object SessionFactory {

    fun catalog(program: Program, history: List<WorkoutRecord>): RoutineCatalog {
        val sorted = history.sortedByDescending { it.startedAt }
        val last = sorted.firstOrNull { it.programId == program.id }
        val idx = program.routines.indexOfFirst { it.id == last?.routineId }
        val next = if (idx < 0) program.routines.first() else program.routines[(idx + 1) % program.routines.size]
        return RoutineCatalog(
            programId = program.id,
            programName = program.name,
            routines = program.routines.map { preview(program, it, sorted) },
            nextRoutineId = next.id,
        )
    }

    fun preview(program: Program, routine: Routine, historyDesc: List<WorkoutRecord>) = RoutinePreview(
        routineId = routine.id,
        programId = program.id,
        name = routine.name,
        focus = routine.focus,
        exercises = routine.exercises.map { entry(it, historyDesc) },
    )

    fun start(preview: RoutinePreview, now: Long = System.currentTimeMillis()) = ActiveSession(
        id = UUID.randomUUID().toString(),
        routineId = preview.routineId,
        routineName = preview.name,
        programId = preview.programId,
        startedAt = now,
        exercises = preview.exercises,
    )

    private fun entry(re: RoutineExercise, history: List<WorkoutRecord>): ExerciseEntry {
        val ex = Exercises.resolve(re)
        val (low, high) = Fmt.parseRange(re.reps)
        val last = history.firstNotNullOfOrNull { r ->
            r.exercises.firstOrNull { it.exerciseId == re.exerciseId && it.sets.isNotEmpty() }
        }
        val progress = last != null && last.sets.size >= re.sets && last.sets.take(re.sets).all { it.reps >= high }
        val sets = (0 until re.sets).map { i ->
            if (last == null) {
                SetEntry(re.reps, Programs.startingWeights[re.exerciseId] ?: 0.0, low)
            } else {
                val prev = last.sets.getOrNull(i)
                val ref = prev ?: last.sets.last()
                if (progress) SetEntry(re.reps, ref.weight + ex.step, low, prevWeight = prev?.weight, prevReps = prev?.reps, progressed = true)
                else SetEntry(re.reps, ref.weight, ref.reps.coerceIn(low, high), prevWeight = prev?.weight, prevReps = prev?.reps)
            }
        }
        return ExerciseEntry(ex.id, ex.name, re.restSec, ex.step, ex.bodyweight, re.note, sets, ex.gifId, ex.group.name)
    }
}
