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

/** Filtro per attrezzo della libreria. */
enum class Gear(val label: String, private val curated: Set<String>, private val catalog: Set<String>) {
    ALL("Tutti", emptySet(), emptySet()),
    MACHINE("Macchine", setOf("Macchina"), setOf("leverage machine", "sled machine", "assisted")),
    CABLE("Cavi", setOf("Cavi", "Elastico / cavi"), setOf("cable", "rope")),
    SMITH("Multipower", setOf("Multipower"), setOf("smith machine")),
    BARBELL("Bilanciere", setOf("Bilanciere", "Bilanciere EZ"), setOf("barbell", "EZ bar", "olympic barbell", "trap bar")),
    DUMBBELL("Manubri", setOf("Manubri", "Manubrio"), setOf("dumbbell", "kettlebell")),
    BODY("Corpo libero", setOf("Corpo libero", "Ruota"), setOf("bodyweight", "weighted", "ab wheel", "suspension trainer"));

    fun matchesCurated(equipment: String) = this == ALL || equipment in curated
    fun matchesCatalog(e: String) = this == ALL || e.split(", ").any { it in catalog }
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

    /** Parole italiane comuni in palestra → termini inglesi del catalogo. */
    private val synonyms = listOf(
        "pressa" to "leg press", "macchina" to "machine", "cavi" to "cable", "cavo" to "cable", "multipower" to "smith",
        "manubri" to "dumbbell", "manubrio" to "dumbbell", "bilanciere" to "barbell", "panca" to "bench", "trazioni" to "pull-up",
        "rematore" to "row", "alzate laterali" to "lateral raise", "alzate" to "raise", "croci" to "fly", "spinte" to "press",
        "distensioni" to "press", "polpacci" to "calf", "affondi" to "lunge", "stacco" to "deadlift", "scrollate" to "shrug",
        "tirate" to "upright row", "piegamenti" to "push-up", "addominali" to "crunch", "glutei" to "glute", "femorali" to "leg curl",
        "pettorali" to "chest", "petto" to "chest", "spalle" to "shoulder", "dorso" to "back", "schiena" to "back",
        "tricipiti" to "triceps", "bicipiti" to "biceps", "corda" to "rope", "inclinata" to "incline", "declinata" to "decline",
        "seduto" to "seated", "in piedi" to "standing", "sdraiato" to "lying", "presa inversa" to "reverse grip", "presa supina" to "reverse grip",
        "lat machine" to "pulldown", "pulley" to "seated row", "pectoral" to "fly", "pec deck" to "fly", "adduttori" to "adduction",
        "abduttori" to "abduction", "adductor" to "adduction", "abductor" to "abduction", "hyperextension" to "back extension",
    )

    /** La query originale più la sua traduzione: un esercizio corrisponde se contiene tutte le parole di una delle due. */
    private fun variants(q: String): List<List<String>> {
        var t = q
        synonyms.forEach { (it, en) -> t = t.replace(it, en) }
        return listOf(q, t).distinct().map { v -> v.split(' ', '-').filter { it.isNotBlank() } }
    }

    private fun matches(text: String, vs: List<List<String>>) = vs.any { words -> words.all { text.contains(it) } }

    /**
     * Libreria: prima gli esercizi curati in italiano, poi il catalogo completo.
     * Il catalogo compare se cerchi per nome, se filtri per attrezzo o se chiedi tutto il gruppo ([full]).
     */
    suspend fun search(context: Context, group: MuscleGroup?, query: String, full: Boolean, gear: Gear = Gear.ALL): List<LibraryItem> {
        val q = query.trim().lowercase()
        val g = if (q.length >= 2) null else group
        val vs = variants(q)
        val curated = Exercises.all
            .filter { g == null || it.group == g }
            .filter { gear.matchesCurated(it.equipment) }
            .filter { q.isEmpty() || matches(it.name.lowercase(), vs) || it.group.label.lowercase().contains(q) }
            .map { LibraryItem.of(it) }
        if (q.length < 2 && !full && gear == Gear.ALL) return curated
        val usedGifs = Exercises.all.mapNotNull { it.gifId }.toSet()
        val extra = all(context).asSequence()
            .filter { it.i !in usedGifs }
            .filter { g == null || it.group == g }
            .filter { gear.matchesCatalog(it.e) }
            .filter { q.length < 2 || matches(it.n.lowercase(), vs) || Translate.muscle(it.m).lowercase().contains(q) }
            .take(if (q.length >= 2) 120 else 400)
            .map { LibraryItem.of(it) }
            .toList()
        return curated + extra
    }

    suspend fun countInGroup(context: Context, group: MuscleGroup, gear: Gear = Gear.ALL): Int {
        val usedGifs = Exercises.all.mapNotNull { it.gifId }.toSet()
        return all(context).count { it.group == group && it.i !in usedGifs && gear.matchesCatalog(it.e) }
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
