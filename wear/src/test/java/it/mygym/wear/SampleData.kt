package it.mygym.wear

import it.mygym.shared.ActiveSession
import it.mygym.shared.Fmt
import it.mygym.shared.Programs
import it.mygym.shared.RoutineCatalog
import it.mygym.shared.SessionEngine
import it.mygym.shared.SessionFactory
import it.mygym.shared.WorkoutRecord

/** Dati di esempio per gli screenshot: 9 sedute simulate con il motore vero dell'app. */
object SampleData {
    private const val DAY = 86_400_000L
    private const val MIN = 60_000L

    /** Carichi plausibili per gli esercizi senza peso iniziale (solo per gli screenshot). */
    private val firstLoads = mapOf(
        "db_shoulder_press" to 16.0, "barbell_curl" to 25.0, "cable_crunch" to 30.0, "rdl" to 70.0,
        "incline_db_press" to 18.0, "lat_pulldown" to 50.0, "leg_press" to 120.0, "lateral_raise" to 8.0,
        "triceps_pushdown" to 25.0, "deadlift" to 100.0, "db_bench" to 20.0, "bulgarian_split" to 14.0,
        "seated_row" to 50.0, "face_pull" to 20.0, "hammer_curl" to 14.0,
        "leg_curl_seated" to 35.0, "machine_shoulder_press" to 30.0, "calf_machine_standing" to 60.0, "pec_deck" to 40.0,
        "machine_lateral_raise" to 20.0, "chest_press" to 50.0, "machine_row" to 50.0, "leg_extension" to 40.0,
        "reverse_pec_deck" to 25.0, "machine_preacher_curl" to 20.0, "calf_machine_seated" to 40.0,
    )

    fun history(now: Long = System.currentTimeMillis()): List<WorkoutRecord> {
        val history = mutableListOf<WorkoutRecord>()
        // Lun/Mer/Ven delle ultime 3 settimane, sempre alle 18:00 circa.
        val offsets = listOf(25, 23, 21, 18, 16, 14, 11, 9, 2)
        offsets.forEachIndexed { n, daysAgo ->
            val start = now - daysAgo * DAY - 2 * 60 * MIN
            val catalog = SessionFactory.catalog(Programs.mass, history)
            val preview = catalog.routines.first { it.routineId == catalog.nextRoutineId }
            val s = SessionFactory.start(preview, start)
            val done = s.copy(exercises = s.exercises.mapIndexed { ei, e ->
                e.copy(sets = e.sets.mapIndexed { si, set ->
                    val (lo, hi) = Fmt.parseRange(set.targetReps)
                    // Ogni tanto l'ultima serie resta sotto il massimo: niente progressione.
                    val reps = if ((n + ei) % 3 == 0 && si == e.sets.lastIndex) maxOf(lo, hi - 2) else hi
                    val w = if (set.weight == 0.0) firstLoads[e.exerciseId] ?: 0.0 else set.weight
                    set.copy(weight = w, reps = reps, done = true)
                })
            })
            history += SessionEngine.toRecord(done, start + (62 + n % 4 * 6) * MIN)!!
        }
        return history.sortedByDescending { it.startedAt }
    }

    fun catalog(history: List<WorkoutRecord>): RoutineCatalog = SessionFactory.catalog(Programs.mass, history)

    /** Seduta in corso da 23': primo esercizio quasi finito, recupero attivo. */
    fun activeSession(history: List<WorkoutRecord>, now: Long = System.currentTimeMillis()): ActiveSession {
        val catalog = catalog(history)
        val preview = catalog.routines.first { it.routineId == catalog.nextRoutineId }
        val s = SessionFactory.start(preview, now - 23 * MIN)
        val first = s.exercises[0]
        val exercises = s.exercises.toMutableList()
        exercises[0] = first.copy(sets = first.sets.mapIndexed { i, set ->
            if (i < first.sets.size - 1) set.copy(done = true, reps = Fmt.parseRange(set.targetReps).second - if (i == 2) 1 else 0) else set
        })
        return s.copy(exercises = exercises, restEndsAt = now + 95_000, restTotalSec = first.restSec)
    }
}
