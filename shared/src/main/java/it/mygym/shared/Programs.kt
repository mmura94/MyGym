package it.mygym.shared

import kotlinx.serialization.Serializable

/** Gruppi muscolari della libreria, in italiano. */
enum class MuscleGroup(val label: String) {
    CHEST("Petto"), BACK("Dorso"), SHOULDERS("Spalle"), BICEPS("Bicipiti"), TRICEPS("Tricipiti"),
    QUADS("Quadricipiti"), HAMSTRINGS_GLUTES("Femorali e glutei"), CALVES("Polpacci"), ABS("Addome"), OTHER("Altro");

    companion object {
        fun of(name: String?): MuscleGroup = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

data class Exercise(
    val id: String,
    val name: String,
    val group: MuscleGroup,
    /** Incremento di carico usato da +/- e dalla progressione automatica. */
    val step: Double = 2.5,
    /** A corpo libero: il carico indicato è la zavorra aggiuntiva. */
    val bodyweight: Boolean = false,
    /** Id ExerciseDB per la GIF dimostrativa (null se non disponibile). */
    val gifId: String? = null,
    val equipment: String = "",
) {
    val muscle: String get() = group.label
}

@Serializable
data class RoutineExercise(
    val exerciseId: String,
    val sets: Int,
    val reps: String,
    val restSec: Int,
    val note: String = "",
    /** Per esercizi presi dal catalogo ExerciseDB (non nella libreria italiana). */
    val name: String? = null,
    val gifId: String? = null,
    val group: String? = null,
)

@Serializable
data class Routine(val id: String, val name: String, val focus: String, val exercises: List<RoutineExercise>)

data class Program(
    val id: String,
    val name: String,
    val shortName: String,
    val goal: String,
    val description: String,
    val guidelines: List<String>,
    val routines: List<Routine>,
)

/** URL della GIF ExerciseDB (CDN pubblico, senza limiti di richieste). */
object ExerciseMedia {
    fun gifUrl(gifId: String?) = gifId?.let { "https://static.exercisedb.dev/media/$it.gif" }
}

object Exercises {
    private val C = MuscleGroup.CHEST; private val B = MuscleGroup.BACK; private val S = MuscleGroup.SHOULDERS
    private val BI = MuscleGroup.BICEPS; private val T = MuscleGroup.TRICEPS; private val Q = MuscleGroup.QUADS
    private val H = MuscleGroup.HAMSTRINGS_GLUTES; private val CA = MuscleGroup.CALVES; private val A = MuscleGroup.ABS

    val all = listOf(
        // Petto
        Exercise("bench", "Panca piana bilanciere", C, gifId = "EIeI8Vf", equipment = "Bilanciere"),
        Exercise("incline_bench", "Panca inclinata bilanciere", C, gifId = "9Z23cLE", equipment = "Bilanciere"),
        Exercise("incline_db_press", "Panca inclinata manubri", C, 2.0, gifId = "ns0SIbU", equipment = "Manubri"),
        Exercise("db_bench", "Distensioni manubri su panca piana", C, 2.0, gifId = "SpYC0Kp", equipment = "Manubri"),
        Exercise("chest_press", "Chest press", C, 5.0, gifId = "wDN97Ca", equipment = "Macchina"),
        Exercise("cable_fly", "Croci ai cavi", C, gifId = "Pr9Rhf4", equipment = "Cavi"),
        Exercise("db_fly", "Croci con manubri", C, 2.0, gifId = "yz9nUhF", equipment = "Manubri"),
        Exercise("incline_chest_press", "Chest press inclinata", C, 5.0, gifId = "jHAnWmT", equipment = "Macchina"),
        Exercise("pec_deck", "Pectoral machine (pec deck)", C, 5.0, gifId = "v3xmPAR", equipment = "Macchina"),
        Exercise("cable_crossover", "Croci ai cavi alti (crossover)", C, gifId = "0CXGHya", equipment = "Cavi"),
        Exercise("cable_crossover_low", "Croci ai cavi dal basso", C, gifId = "j7XMAyn", equipment = "Cavi"),
        Exercise("smith_bench", "Panca piana al multipower", C, gifId = "trqKQv2", equipment = "Multipower"),
        Exercise("smith_incline", "Panca inclinata al multipower", C, gifId = "5v7KYld", equipment = "Multipower"),
        Exercise("dips", "Dip alle parallele", C, bodyweight = true, gifId = "9WTm7dq", equipment = "Corpo libero"),
        Exercise("pushup", "Piegamenti sulle braccia", C, bodyweight = true, gifId = "I4hDWkc", equipment = "Corpo libero"),
        // Dorso
        Exercise("pullup", "Trazioni alla sbarra", B, bodyweight = true, gifId = "lBDjFxJ", equipment = "Corpo libero"),
        Exercise("chinup", "Trazioni presa supina", B, bodyweight = true, gifId = "T2mxWqc", equipment = "Corpo libero"),
        Exercise("lat_pulldown", "Lat machine presa prona", B, gifId = "RVwzP10", equipment = "Cavi"),
        Exercise("barbell_row", "Rematore bilanciere", B, gifId = "eZyBC3j", equipment = "Bilanciere"),
        Exercise("db_row", "Rematore con manubri", B, 2.0, gifId = "BJ0Hz5L", equipment = "Manubri"),
        Exercise("seated_row", "Pulley basso", B, gifId = "fUBheHs", equipment = "Cavi"),
        Exercise("straight_arm_pulldown", "Pullover ai cavi", B, gifId = "x69MAlq", equipment = "Cavi"),
        Exercise("lat_pulldown_supine", "Lat machine presa supina", B, gifId = "AwAIlSo", equipment = "Macchina"),
        Exercise("machine_pulldown", "Lat machine a leve (pulldown)", B, 5.0, gifId = "7F1DVzn", equipment = "Macchina"),
        Exercise("machine_row", "Rematore alla macchina (seated row)", B, 5.0, gifId = "7I6LNUG", equipment = "Macchina"),
        Exercise("machine_high_row", "High row alla macchina", B, 5.0, gifId = "nZZZy9m", equipment = "Macchina"),
        Exercise("machine_unilateral_row", "Rematore unilaterale alla macchina", B, 5.0, gifId = "oROuvrX", equipment = "Macchina"),
        Exercise("t_bar_row", "T-bar row", B, gifId = "aaXr7ld", equipment = "Macchina"),
        Exercise("machine_pullover", "Pullover machine", B, 5.0, gifId = "4U7iLb5", equipment = "Macchina"),
        Exercise("assisted_pullup", "Trazioni assistite (gravitron)", B, 5.0, gifId = "MaMuGH6", equipment = "Macchina"),
        Exercise("rope_seated_row", "Pulley basso con corda", B, gifId = "SJqRxOt", equipment = "Cavi"),
        Exercise("back_extension_machine", "Hyperextension alla macchina", B, 5.0, gifId = "rUXfn3R", equipment = "Macchina"),
        Exercise("smith_row", "Rematore al multipower", B, gifId = "5lE7XRz", equipment = "Multipower"),
        Exercise("inverted_row", "Rematore inverso", B, bodyweight = true, gifId = "uX3sUBz", equipment = "Corpo libero"),
        // Spalle
        Exercise("db_shoulder_press", "Lento avanti manubri", S, 2.0, gifId = "znQUdHY", equipment = "Manubri"),
        Exercise("military_press", "Military press", S, gifId = "Kyd9Rz5", equipment = "Bilanciere"),
        Exercise("lateral_raise", "Alzate laterali manubri", S, 1.0, gifId = "DsgkuIt", equipment = "Manubri"),
        Exercise("cable_lateral_raise", "Alzate laterali ai cavi", S, 1.25, gifId = "goJ6ezq", equipment = "Cavi"),
        Exercise("face_pull", "Face pull ai cavi", S, gifId = "wqNPGCg", equipment = "Cavi"),
        Exercise("reverse_fly", "Alzate posteriori manubri", S, 1.0, gifId = "EAs3xL9", equipment = "Manubri"),
        Exercise("front_raise", "Alzate frontali manubri", S, 1.0, gifId = "Rr7S3yg", equipment = "Manubri"),
        Exercise("machine_shoulder_press", "Shoulder press alla macchina", S, 5.0, gifId = "67n3r98", equipment = "Macchina"),
        Exercise("machine_lateral_raise", "Alzate laterali alla macchina", S, 2.5, gifId = "dRTfGZT", equipment = "Macchina"),
        Exercise("reverse_pec_deck", "Reverse pec deck (deltoidi posteriori)", S, 2.5, gifId = "myfUsKf", equipment = "Macchina"),
        Exercise("cable_reverse_fly", "Alzate posteriori ai cavi", S, 1.25, gifId = "aqvSOQE", equipment = "Cavi"),
        Exercise("smith_shoulder_press", "Lento avanti al multipower", S, gifId = "MRaFiZP", equipment = "Multipower"),
        Exercise("cable_upright_row", "Tirate al mento ai cavi", S, gifId = "cALKspW", equipment = "Cavi"),
        Exercise("upright_row", "Tirate al mento", S, gifId = "UDlhcO8", equipment = "Bilanciere"),
        Exercise("shrug", "Scrollate con manubri", S, 2.0, gifId = "NJzBsGJ", equipment = "Manubri"),
        Exercise("machine_shrug", "Scrollate alla macchina", S, 5.0, gifId = "ZZKbeMw", equipment = "Macchina"),
        // Bicipiti
        Exercise("barbell_curl", "Curl bilanciere", BI, gifId = "25GPyDY", equipment = "Bilanciere"),
        Exercise("db_curl", "Curl manubri alternato", BI, 1.0, gifId = "BU15nH4", equipment = "Manubri"),
        Exercise("hammer_curl", "Curl a martello", BI, 2.0, gifId = "slDvUAU", equipment = "Manubri"),
        Exercise("incline_curl", "Curl su panca inclinata", BI, 1.0, gifId = "RaflbWD", equipment = "Manubri"),
        Exercise("cable_curl", "Curl ai cavi", BI, gifId = "G08RZcQ", equipment = "Cavi"),
        Exercise("preacher_curl", "Curl alla panca Scott", BI, 1.0, gifId = "7D5bgLT", equipment = "Manubri"),
        Exercise("machine_curl", "Curl alla macchina", BI, 2.5, gifId = "q6y3OhV", equipment = "Macchina"),
        Exercise("machine_preacher_curl", "Curl panca Scott alla macchina", BI, 2.5, gifId = "b6hQYMb", equipment = "Macchina"),
        Exercise("rope_hammer_curl", "Curl a martello ai cavi con corda", BI, gifId = "HPlPoQA", equipment = "Cavi"),
        // Tricipiti
        Exercise("triceps_pushdown", "Pushdown ai cavi", T, gifId = "w7obpWd", equipment = "Cavi"),
        Exercise("french_press", "French press", T, gifId = "1TVoin7", equipment = "Bilanciere EZ"),
        Exercise("overhead_triceps", "Estensioni sopra la testa ai cavi", T, gifId = "2IxROQ1", equipment = "Cavi"),
        Exercise("close_grip_bench", "Panca presa stretta", T, gifId = "J6Dx1Mu", equipment = "Bilanciere"),
        Exercise("bench_dip", "Dip tra panche", T, bodyweight = true, gifId = "9ZGnq1w", equipment = "Corpo libero"),
        Exercise("triceps_kickback", "Kickback con manubrio", T, 1.0, gifId = "W6PxUkg", equipment = "Manubri"),
        Exercise("rope_pushdown", "Pushdown ai cavi con corda", T, gifId = "dU605di", equipment = "Cavi"),
        Exercise("cable_kickback", "Kickback ai cavi", T, 1.25, gifId = "HEJ6DIX", equipment = "Cavi"),
        Exercise("machine_triceps", "Triceps machine", T, 2.5, gifId = "Ser9eQp", equipment = "Macchina"),
        Exercise("machine_dip", "Dip machine", T, 5.0, gifId = "BRImeP8", equipment = "Macchina"),
        // Quadricipiti
        Exercise("squat", "Squat con bilanciere", Q, gifId = "qXTaZnJ", equipment = "Bilanciere"),
        Exercise("leg_press", "Leg press", Q, 5.0, gifId = "10Z2DXU", equipment = "Macchina"),
        Exercise("hack_squat", "Hack squat", Q, 5.0, gifId = "Qa55kX1", equipment = "Macchina"),
        Exercise("bulgarian_split", "Affondi bulgari con manubri", Q, 2.0, gifId = "qx4fgX7", equipment = "Manubri"),
        Exercise("goblet_squat", "Goblet squat", Q, 2.0, gifId = "yn8yg1r", equipment = "Manubrio"),
        Exercise("walking_lunge", "Affondi in camminata", Q, 2.0, gifId = "IZVHb27", equipment = "Manubri"),
        Exercise("step_up", "Step-up con manubri", Q, 2.0, gifId = "aXtJhlg", equipment = "Manubri"),
        Exercise("leg_extension", "Leg extension", Q, 5.0, gifId = "my33uHU", equipment = "Macchina"),
        Exercise("single_leg_press", "Leg press a una gamba", Q, 5.0, gifId = "4H86mXM", equipment = "Macchina"),
        Exercise("smith_squat", "Squat al multipower", Q, gifId = "jFtipLl", equipment = "Multipower"),
        Exercise("smith_split_squat", "Split squat al multipower", Q, gifId = "wWFspEi", equipment = "Multipower"),
        // Femorali e glutei
        Exercise("rdl", "Stacco rumeno", H, gifId = "wQ2c4XD", equipment = "Bilanciere"),
        Exercise("deadlift", "Stacco da terra", H, gifId = "ila4NZS", equipment = "Bilanciere"),
        Exercise("hip_thrust", "Hip thrust", H, 5.0, gifId = "qKBpF7I", equipment = "Bilanciere"),
        Exercise("good_morning", "Good morning", H, gifId = "XlZ4lAC", equipment = "Bilanciere"),
        Exercise("leg_curl_lying", "Leg curl sdraiato", H, 2.5, gifId = "17lJ1kr", equipment = "Macchina"),
        Exercise("leg_curl_seated", "Leg curl seduto", H, 2.5, gifId = "Zg3XY7P", equipment = "Macchina"),
        Exercise("leg_curl_kneeling", "Leg curl in ginocchio (unilaterale)", H, 2.5, gifId = "nnmCTLN", equipment = "Macchina"),
        Exercise("hip_abduction", "Abductor machine", H, 5.0, gifId = "CHpahtl", equipment = "Macchina"),
        Exercise("hip_adduction", "Adductor machine", H, 5.0, gifId = "oHsrypV", equipment = "Macchina"),
        Exercise("glute_machine", "Slanci posteriori alla macchina (glute machine)", H, 5.0, gifId = "OPqShYN", equipment = "Macchina"),
        Exercise("cable_pull_through", "Pull through ai cavi", H, gifId = "OM46QHm", equipment = "Cavi"),
        // Polpacci
        Exercise("calf_standing", "Calf raise in piedi", CA, 5.0, gifId = "6MaEjVA", equipment = "Multipower"),
        Exercise("calf_seated", "Calf raise seduto", CA, 5.0, gifId = "ipvgBnC", equipment = "Bilanciere"),
        Exercise("calf_leg_press", "Calf alla leg press", CA, 5.0, gifId = "ykHcWme", equipment = "Macchina"),
        Exercise("calf_machine_standing", "Calf machine in piedi", CA, 5.0, gifId = "ykUOVze", equipment = "Macchina"),
        Exercise("calf_machine_seated", "Calf machine seduto", CA, 5.0, gifId = "bOOdeyc", equipment = "Macchina"),
        // Addome
        Exercise("cable_crunch", "Crunch ai cavi", A, gifId = "WW95auq", equipment = "Cavi"),
        Exercise("machine_crunch", "Crunch alla macchina (abdominal machine)", A, 5.0, gifId = "eXFXCY0", equipment = "Macchina"),
        Exercise("hanging_leg_raise", "Leg raise alla sbarra", A, bodyweight = true, gifId = "I3tsCnC", equipment = "Corpo libero"),
        Exercise("plank", "Plank", A, bodyweight = true, gifId = "VBAWRPG", equipment = "Corpo libero"),
        Exercise("ab_wheel", "Ab wheel", A, bodyweight = true, gifId = "NAgVB3t", equipment = "Ruota"),
        Exercise("pallof_press", "Pallof press", A, gifId = "9pa4H5m", equipment = "Elastico / cavi"),
        Exercise("crunch", "Crunch a terra", A, bodyweight = true, gifId = "TFqbd8t", equipment = "Corpo libero"),
        Exercise("dead_bug", "Dead bug", A, bodyweight = true, gifId = "iny3m5y", equipment = "Corpo libero"),
        Exercise("russian_twist", "Russian twist", A, bodyweight = true, gifId = "XVDdcoj", equipment = "Corpo libero"),
    )
    private val map = all.associateBy { it.id }
    fun find(id: String): Exercise? = map[id]
    fun get(id: String) = map[id] ?: Exercise(id, id, MuscleGroup.OTHER)

    /** Esercizio della libreria oppure, per quelli presi dal catalogo ExerciseDB, i dati salvati nella scheda. */
    fun resolve(re: RoutineExercise): Exercise = map[re.exerciseId]
        ?: Exercise(re.exerciseId, re.name ?: re.exerciseId, MuscleGroup.of(re.group), gifId = re.gifId)

    fun byGroup(group: MuscleGroup) = all.filter { it.group == group }
}

object Programs {
    const val MASS = "mass"
    const val CUT = "cut"

    /** Carichi di partenza indicati da Fabio (kg). Dal secondo allenamento comanda lo storico. */
    val startingWeights = mapOf(
        "squat" to 80.0,
        "bench" to 40.0,
        "barbell_row" to 40.0,
    )

    private val commonGuidelines = listOf(
        "Alterna A → B → C senza badare al giorno: con 3 sedute fai A-B-C ogni settimana, con 2 prosegui la sequenza (settimana 1: A-B, settimana 2: C-A…). Lascia almeno un giorno di riposo tra due sedute.",
        "Riscaldamento: 5' di cardio leggero, poi 2-3 serie di avvicinamento sul primo multiarticolare (50% × 10, 70% × 5, 85% × 2). Non vanno registrate.",
        "Doppia progressione: resta nel range di ripetizioni indicato. Quando completi TUTTE le serie al massimo del range, la volta dopo l'app aumenta il carico (freccia ↑) e riparti dal minimo del range.",
        "Intensità: chiudi ogni serie lasciando 1-2 ripetizioni \"in canna\" (RIR 1-2). Tecnica pulita prima del carico.",
        "Recuperi: rispetta il timer, sull'orologio vibra a fine recupero. Sui multiarticolari pesanti puoi allungare di 30\".",
        "Scarico: ogni 6-8 settimane, oppure se i carichi calano per 2 sedute di fila, fai una settimana con metà delle serie e lo stesso carico.",
        "Macchine: i fondamentali con bilanciere restano la base della forza; le macchine servono dove isolano meglio (femorali, quadricipiti, polpacci, deltoidi laterali e posteriori, petto a fine seduta) e permettono di arrivare vicino al cedimento in sicurezza. Alla prima seduta su una macchina scegli un carico che ti lasci 2-3 ripetizioni di riserva: dalla seconda ci pensa la progressione.",
        "Regola sedile e leve prima della prima serie (l'asse di rotazione della macchina va allineato all'articolazione) e annota la posizione nelle note dell'esercizio.",
        "Panca 40 kg: se intendevi solo i dischi (bilanciere escluso) correggi il carico alla prima seduta, l'app lo ricorderà.",
    )

    val mass = Program(
        id = MASS,
        name = "Massa · Full Body A/B/C",
        shortName = "Massa",
        goal = "Aumento di massa muscolare (lean bulk)",
        description = "Tre allenamenti total body da 60-80'. Ogni muscolo viene stimolato 2-3 volte a settimana con 10-16 serie allenanti: la frequenza ideale quando ti alleni 2-3 volte. Range 6-12 ripetizioni sui fondamentali, 10-15 sui complementari.",
        guidelines = commonGuidelines + listOf(
            "Obiettivo: +0,2/0,35 kg di peso corporeo a settimana. Se i carichi salgono e il peso è stabile, mangia di più (vedi Nutrizione).",
        ),
        routines = listOf(
            Routine(
                "mass_a", "A · Forza", "Squat, panca e rematore pesanti + femorali alla macchina",
                listOf(
                    RoutineExercise("squat", 4, "6-8", 180),
                    RoutineExercise("bench", 4, "6-8", 150),
                    RoutineExercise("barbell_row", 4, "8-10", 120),
                    RoutineExercise("leg_curl_seated", 3, "10-12", 90, "Controlla la discesa in 2-3\""),
                    RoutineExercise("machine_shoulder_press", 3, "8-12", 90),
                    RoutineExercise("barbell_curl", 3, "10-12", 60),
                    RoutineExercise("calf_machine_standing", 3, "10-15", 60, "Pausa di 1\" in allungamento"),
                    RoutineExercise("cable_crunch", 3, "12-15", 60),
                ),
            ),
            Routine(
                "mass_b", "B · Ipertrofia", "Catena posteriore, petto alto, dorsali e isolamenti",
                listOf(
                    RoutineExercise("rdl", 4, "8-10", 150),
                    RoutineExercise("incline_db_press", 4, "8-12", 120, "Kg per manubrio"),
                    RoutineExercise("lat_pulldown", 4, "8-12", 120),
                    RoutineExercise("leg_press", 3, "10-12", 120),
                    RoutineExercise("pec_deck", 3, "12-15", 60),
                    RoutineExercise("machine_lateral_raise", 3, "12-15", 60),
                    RoutineExercise("triceps_pushdown", 3, "10-12", 60),
                ),
            ),
            Routine(
                "mass_c", "C · Volume", "Stacco, trazioni, unilaterali e macchine",
                listOf(
                    RoutineExercise("deadlift", 3, "4-6", 180),
                    RoutineExercise("pullup", 3, "6-10", 120, "Kg = zavorra (0 se a corpo libero). Se non arrivi a 6: gravitron"),
                    RoutineExercise("chest_press", 3, "8-12", 90),
                    RoutineExercise("bulgarian_split", 3, "8-10", 90, "Ripetizioni per gamba, kg per manubrio"),
                    RoutineExercise("machine_row", 3, "10-12", 90),
                    RoutineExercise("leg_extension", 2, "12-15", 60, "Ultima serie: 1\" di contrazione in alto"),
                    RoutineExercise("reverse_pec_deck", 3, "12-15", 60),
                    RoutineExercise("machine_preacher_curl", 2, "10-12", 60),
                    RoutineExercise("calf_machine_seated", 3, "12-15", 60),
                ),
            ),
        ),
    )

    val cut = Program(
        id = CUT,
        name = "Definizione · Full Body A/B/C",
        shortName = "Definizione",
        goal = "Perdere grasso mantenendo forza e massa",
        description = "Stessa struttura della fase di massa, con circa il 30% di serie in meno e range più bassi sui fondamentali. In deficit calorico lo stimolo che conserva i muscoli è il CARICO, non il volume: l'obiettivo è mantenere i pesi della fase di massa. 50-65' a seduta.",
        guidelines = commonGuidelines + listOf(
            "Non aggiungere serie o circuiti per \"bruciare\": il deficit lo crea l'alimentazione. Se i carichi calano più del 10%, aumenta i carboidrati nei giorni di allenamento.",
            "Passi: punta a 8.000-10.000 al giorno (oggi ne fai circa 5.000). È il modo più semplice per aumentare il dispendio senza togliere recupero.",
            "Facoltativo: 15-20' di camminata veloce o in salita a fine seduta o nei giorni di riposo.",
        ),
        routines = listOf(
            Routine(
                "cut_a", "A · Forza", "Mantieni i carichi su squat e panca",
                listOf(
                    RoutineExercise("squat", 3, "5-7", 180),
                    RoutineExercise("bench", 3, "5-7", 150),
                    RoutineExercise("barbell_row", 3, "6-8", 120),
                    RoutineExercise("leg_curl_seated", 2, "10-12", 90),
                    RoutineExercise("machine_shoulder_press", 2, "8-10", 90),
                    RoutineExercise("calf_machine_standing", 2, "10-15", 60),
                    RoutineExercise("hanging_leg_raise", 3, "10-15", 60),
                ),
            ),
            Routine(
                "cut_b", "B · Ipertrofia", "Catena posteriore, petto alto, dorsali",
                listOf(
                    RoutineExercise("rdl", 3, "6-8", 150),
                    RoutineExercise("incline_db_press", 3, "8-10", 120, "Kg per manubrio"),
                    RoutineExercise("lat_pulldown", 3, "8-10", 120),
                    RoutineExercise("leg_press", 2, "10-12", 90),
                    RoutineExercise("pec_deck", 2, "12-15", 60),
                    RoutineExercise("machine_lateral_raise", 3, "12-15", 60),
                    RoutineExercise("triceps_pushdown", 2, "10-12", 60),
                ),
            ),
            Routine(
                "cut_c", "C · Richiamo", "Stacco, trazioni e macchine",
                listOf(
                    RoutineExercise("deadlift", 2, "4-6", 180),
                    RoutineExercise("pullup", 3, "5-8", 120, "Kg = zavorra (0 se a corpo libero)"),
                    RoutineExercise("chest_press", 3, "8-10", 90),
                    RoutineExercise("bulgarian_split", 2, "8-10", 90, "Ripetizioni per gamba, kg per manubrio"),
                    RoutineExercise("machine_row", 2, "10-12", 90),
                    RoutineExercise("leg_extension", 2, "12-15", 60),
                    RoutineExercise("reverse_pec_deck", 2, "12-15", 60),
                ),
            ),
        ),
    )

    val all = listOf(mass, cut)
    fun get(id: String?): Program = all.firstOrNull { it.id == id } ?: mass

    /** Programma con le schede personalizzate dall'utente (se presenti). */
    fun effective(id: String?, custom: Map<String, List<Routine>>): Program {
        val base = get(id)
        val routines = custom[base.id]?.takeIf { it.isNotEmpty() } ?: return base
        return base.copy(routines = routines)
    }
}
