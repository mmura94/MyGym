package it.mygym.app.data

import android.content.Context
import it.mygym.shared.Exercise
import it.mygym.shared.Exercises
import it.mygym.shared.MuscleGroup
import it.mygym.shared.MyGymJson
import it.mygym.shared.RoutineExercise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString

/** Voce del catalogo ExerciseDB incluso nell'app (assets/exercisedb.json, 1.500 esercizi). */
@Serializable
data class CatalogExercise(
    val i: String,
    val n: String,
    val g: String,
    val m: String = "",
    val e: String = "",
    val s: List<String> = emptyList(),
) {
    val group: MuscleGroup get() = MuscleGroup.of(g)
    val name: String get() = n.replaceFirstChar { it.uppercase() }
    val muscle: String get() = Translate.muscle(m)
    val equipment: String get() = e.split(", ").joinToString(", ") { Translate.equipment(it) }
}

/** Voce mostrata in libreria: un esercizio italiano curato oppure uno del catalogo completo. */
data class LibraryItem(
    val id: String,
    val name: String,
    val group: MuscleGroup,
    val detail: String,
    val gifId: String?,
    val curated: Boolean,
    val steps: List<String> = emptyList(),
) {
    fun toRoutineExercise(): RoutineExercise {
        val (sets, reps, rest) = defaultsFor(group, id)
        return if (curated) RoutineExercise(id, sets, reps, rest)
        else RoutineExercise(id, sets, reps, rest, name = name, gifId = gifId, group = group.name)
    }

    companion object {
        fun of(e: Exercise) = LibraryItem(e.id, e.name, e.group, e.equipment, e.gifId, true)
        fun of(c: CatalogExercise) = LibraryItem("edb_${c.i}", c.name, c.group, listOf(c.muscle, c.equipment).filter { it.isNotBlank() }.joinToString(" · "), c.i, false, c.s)

        /** Serie, ripetizioni e recupero proposti quando aggiungi un esercizio. */
        fun defaultsFor(group: MuscleGroup, id: String): Triple<Int, String, Int> {
            val heavy = id in setOf("squat", "bench", "deadlift", "rdl", "barbell_row", "military_press", "hack_squat", "leg_press", "incline_bench")
            return when {
                heavy -> Triple(3, "6-8", 150)
                group == MuscleGroup.ABS || group == MuscleGroup.CALVES -> Triple(3, "12-15", 60)
                group in setOf(MuscleGroup.BICEPS, MuscleGroup.TRICEPS) || id in setOf("lateral_raise", "cable_lateral_raise", "face_pull", "reverse_fly") -> Triple(3, "10-12", 60)
                else -> Triple(3, "8-12", 90)
            }
        }
    }
}

object ExerciseCatalog {
    private val mutex = Mutex()
    @Volatile private var cache: List<CatalogExercise>? = null

    suspend fun all(context: Context): List<CatalogExercise> = cache ?: mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            val json = context.assets.open("exercisedb.json").bufferedReader().use { it.readText() }
            MyGymJson.decodeFromString<List<CatalogExercise>>(json)
        }.also { cache = it }
    }

    suspend fun byGif(context: Context, gifId: String?): CatalogExercise? =
        gifId?.let { id -> all(context).firstOrNull { it.i == id } }

    /**
     * Libreria: prima gli esercizi curati in italiano; il catalogo completo compare se cerchi per nome
     * o se chiedi di vedere tutto il gruppo ([full]).
     */
    suspend fun search(context: Context, group: MuscleGroup?, query: String, full: Boolean): List<LibraryItem> {
        val q = query.trim().lowercase()
        val g = if (q.length >= 2) null else group
        val curated = Exercises.all
            .filter { g == null || it.group == g }
            .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.group.label.lowercase().contains(q) }
            .map { LibraryItem.of(it) }
        if (q.length < 2 && !full) return curated
        val usedGifs = Exercises.all.mapNotNull { it.gifId }.toSet()
        val extra = all(context).asSequence()
            .filter { it.i !in usedGifs }
            .filter { g == null || it.group == g }
            .filter { q.length < 2 || it.n.contains(q) || Translate.muscle(it.m).lowercase().contains(q) }
            .take(if (q.length >= 2) 80 else 400)
            .map { LibraryItem.of(it) }
            .toList()
        return curated + extra
    }

    suspend fun countInGroup(context: Context, group: MuscleGroup): Int {
        val usedGifs = Exercises.all.mapNotNull { it.gifId }.toSet()
        return all(context).count { it.group == group && it.i !in usedGifs }
    }
}

/** Traduzioni dei termini inglesi del catalogo ExerciseDB. */
object Translate {
    private val muscles = mapOf(
        "abdominals" to "Addome", "pectorals" to "Pettorali", "glutes" to "Glutei", "biceps" to "Bicipiti",
        "triceps" to "Tricipiti", "deltoids" to "Deltoidi", "upper back" to "Dorso alto", "latissimus dorsi" to "Dorsali",
        "calves" to "Polpacci", "quadriceps" to "Quadricipiti", "forearms" to "Avambracci",
        "cardiovascular system" to "Cardio", "hamstrings" to "Femorali", "erector spinae" to "Lombari",
        "trapezius" to "Trapezio", "abductors" to "Abduttori", "serratus anterior" to "Dentato anteriore",
        "adductors" to "Adduttori", "levator scapulae" to "Elevatore della scapola",
    )
    private val equipment = mapOf(
        "bodyweight" to "Corpo libero", "dumbbell" to "Manubri", "cable" to "Cavi", "barbell" to "Bilanciere",
        "stability ball" to "Fitball", "leverage machine" to "Macchina", "resistance band" to "Elastico",
        "smith machine" to "Multipower", "kettlebell" to "Kettlebell", "weighted" to "Zavorra", "EZ bar" to "Bilanciere EZ",
        "assisted" to "Assistito", "sled machine" to "Slitta", "medicine ball" to "Palla medica", "rope" to "Corda",
        "roller" to "Rullo", "suspension trainer" to "TRX", "bosu ball" to "Bosu", "olympic barbell" to "Bilanciere olimpico",
        "ab wheel" to "Ruota", "trap bar" to "Trap bar",
    )
    fun muscle(m: String) = muscles[m] ?: m.replaceFirstChar { it.uppercase() }
    fun equipment(e: String) = equipment[e] ?: e.replaceFirstChar { it.uppercase() }
}
