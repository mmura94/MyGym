package it.mygym.app.content

import it.mygym.shared.Programs
import kotlinx.serialization.Serializable
import java.util.Calendar
import kotlin.math.roundToInt

// ------------------------------------------------------------------ Profilo

@Serializable
data class UserProfile(
    val name: String = "Fabio",
    val male: Boolean = true,
    val birthYear: Int = 1994,
    val heightCm: Int = 168,
    val weightKg: Double = 70.0,
    val waistCm: Int? = null,
    /** 0 = sedentario, 1 = leggermente attivo, 2 = attivo. */
    val activity: Int = 1,
    val trainingDays: Int = 3,
    val trainingTime: TrainingTime = TrainingTime.AFTERNOON,
    val excludedFoods: List<String> = listOf("Pomodoro"),
    val weightUpdatedAt: Long = 0,
) {
    val age: Int get() = (Calendar.getInstance().get(Calendar.YEAR) - birthYear).coerceIn(14, 99)
    val bmi: Double get() = weightKg / ((heightCm / 100.0) * (heightCm / 100.0))
}

@Serializable
enum class TrainingTime(val label: String) { MORNING("Mattina"), AFTERNOON("Pomeriggio"), EVENING("Sera") }

object Activity {
    val levels = listOf(
        Triple("Sedentario", "Seduto quasi tutto il giorno, meno di 5.000 passi", 1.3),
        Triple("Leggermente attivo", "Lavoro d'ufficio, 5.000-8.000 passi, pesi 2-3 volte", 1.45),
        Triple("Attivo", "Spesso in piedi o oltre 10.000 passi, sport in più", 1.6),
    )
}

// ------------------------------------------------------------------- Calcoli

data class Targets(
    val bmr: Int,
    val tdee: Int,
    val kcalTrain: Int,
    val kcalRest: Int,
    val protein: Int,
    val fat: Int,
    val carbsTrain: Int,
    val carbsRest: Int,
) {
    fun kcal(training: Boolean) = if (training) kcalTrain else kcalRest
    fun carbs(training: Boolean) = if (training) carbsTrain else carbsRest
}

object NutritionCalc {
    private fun r50(x: Double) = ((x / 50).roundToInt() * 50)

    /** Mifflin-St Jeor. */
    fun bmr(p: UserProfile): Double =
        10 * p.weightKg + 6.25 * p.heightCm - 5 * p.age + if (p.male) 5 else -161

    fun targets(p: UserProfile, programId: String): Targets {
        val bmr = bmr(p)
        val tdee = bmr * Activity.levels[p.activity.coerceIn(0, 2)].third
        val cut = programId == Programs.CUT
        val kcalTrain = r50(tdee + if (cut) -250 else 350)
        val kcalRest = r50(tdee + if (cut) -450 else 100)
        val protein = (p.weightKg * if (cut) 2.2 else 2.0).roundToInt()
        val fat = (p.weightKg * if (cut) 0.8 else 1.0).roundToInt()
        fun carbs(kcal: Int) = ((kcal - protein * 4 - fat * 9) / 4.0).roundToInt().coerceAtLeast(80)
        return Targets(bmr.roundToInt(), tdee.roundToInt(), kcalTrain, kcalRest, protein, fat, carbs(kcalTrain), carbs(kcalRest))
    }
}

// ------------------------------------------------------- Metodo a porzioni

enum class Macro(val label: String, val short: String, val portion: String) {
    PROTEIN("Proteine", "P", "1 porzione ≈ 25 g di proteine"),
    CARBS("Carboidrati", "C", "1 porzione ≈ 40 g di carboidrati"),
    FAT("Grassi", "G", "1 porzione ≈ 10 g di grassi"),
}

/** Alimento con la quantità che vale una porzione. [unit] per quelli che non si pesano. */
data class Food(val name: String, val grams: Int, val unit: String? = null, val note: String? = null) {
    fun amount(portions: Double): String {
        if (unit != null) return if (portions == 1.0) unit else "$unit × ${fmtPortions(portions)}"
        val step = if (grams <= 20) 5 else 10
        val g = ((grams * portions / step).roundToInt() * step).coerceAtLeast(step)
        return "$g g"
    }
}

fun fmtPortions(x: Double): String = when {
    x == 0.0 -> "0"
    x % 1.0 == 0.0 -> x.toInt().toString()
    x % 1.0 == 0.5 -> if (x < 1) "½" else "${x.toInt()}½"
    else -> String.format("%.1f", x).replace('.', ',')
}

object Foods {
    val protein = listOf(
        Food("Petto di pollo o tacchino", 110),
        Food("Manzo magro o vitello", 120),
        Food("Pesce bianco (merluzzo, orata, branzino)", 140),
        Food("Salmone o sgombro", 125, note = "ricchi di omega-3: contano anche ½ porzione di grassi"),
        Food("Tonno al naturale sgocciolato", 100),
        Food("Gamberi o calamari", 150),
        Food("Bresaola", 75),
        Food("Uova", 0, unit = "2 uova intere + 2 albumi"),
        Food("Yogurt greco 0%", 250),
        Food("Skyr", 230),
        Food("Fiocchi di latte", 220),
        Food("Ricotta vaccina", 250, note = "contiene anche ½ porzione di grassi"),
        Food("Tofu", 200),
        Food("Lenticchie, ceci o fagioli secchi", 100, note = "valgono anche 1 porzione di carboidrati"),
        Food("Proteine whey", 30, note = "1 misurino: comode per chiudere la quota proteica"),
    )
    val carbs = listOf(
        Food("Pasta, riso, farro, orzo (crudi)", 55),
        Food("Pane integrale o di semola", 80),
        Food("Fiocchi d'avena", 60),
        Food("Patate", 250),
        Food("Patate dolci", 200),
        Food("Cous cous o quinoa (crudi)", 55),
        Food("Gnocchi di patate", 130),
        Food("Gallette di riso o mais", 45, note = "circa 5 gallette"),
        Food("Corn flakes o cereali soffiati", 45),
        Food("Frutta", 0, unit = "1 banana grande o 2 frutti medi"),
        Food("Miele o marmellata", 50, note = "solo prima dell'allenamento"),
    )
    val fat = listOf(
        Food("Olio extravergine d'oliva", 10, note = "1 cucchiaio"),
        Food("Noci, mandorle o nocciole", 18),
        Food("Avocado", 70),
        Food("Burro di arachidi 100%", 20),
        Food("Parmigiano o Grana", 35, note = "dà anche mezza porzione di proteine"),
        Food("Cioccolato fondente 85%", 20),
        Food("Semi di chia, lino o zucca", 25),
    )
    val vegetables = listOf(
        "Zucchine", "Broccoli", "Cavolfiore", "Spinaci", "Insalata e rucola", "Finocchi", "Peperoni",
        "Melanzane", "Carote", "Fagiolini", "Carciofi", "Asparagi", "Funghi", "Cetrioli", "Bietole", "Cavolo nero",
    )
    fun of(m: Macro) = when (m) { Macro.PROTEIN -> protein; Macro.CARBS -> carbs; Macro.FAT -> fat }
}

/** Un pasto della giornata: porzioni e alimenti di esempio (in ordine di preferenza). */
data class MealSlot(
    val time: String,
    val name: String,
    val p: Double,
    val c: Double,
    val f: Double,
    val note: String?,
    val proteinChoices: List<String>,
    val carbChoices: List<String>,
    val fatChoices: List<String>,
    val withVeg: Boolean,
) {
    /** Esempio concreto in grammi, saltando gli alimenti esclusi dal profilo. */
    fun example(excluded: List<String>): List<String> {
        fun ok(name: String) = excluded.none { it.isNotBlank() && name.contains(it.trim(), ignoreCase = true) }
        fun pick(choices: List<String>, list: List<Food>, portions: Double): String? {
            if (portions <= 0.0) return null
            val food = choices.mapNotNull { c -> list.firstOrNull { it.name.startsWith(c) } }.firstOrNull { ok(it.name) }
                ?: list.firstOrNull { ok(it.name) } ?: return null
            return "${food.name} ${food.amount(portions)}"
        }
        return listOfNotNull(
            pick(carbChoices, Foods.carbs, c),
            pick(proteinChoices, Foods.protein, p),
            pick(fatChoices, Foods.fat, f),
            if (withVeg) "Verdure a volontà (${Foods.vegetables.filter(::ok).take(3).joinToString(", ").lowercase()}…)" else null,
        )
    }
}

data class DayPlan(val training: Boolean, val meals: List<MealSlot>) {
    val p get() = meals.sumOf { it.p }
    val c get() = meals.sumOf { it.c }
    val f get() = meals.sumOf { it.f }
}

object MealPlanner {
    private fun half(x: Double) = (x * 2).roundToInt() / 2.0

    private data class Tpl(
        val time: String, val name: String, val ps: Double, val cs: Double, val fs: Double, val note: String?,
        val prot: List<String>, val carb: List<String>, val fat: List<String>, val veg: Boolean,
    )

    /** Ripartisce le porzioni del giorno nei 5 pasti, attorno all'orario di allenamento. */
    fun plan(t: Targets, profile: UserProfile, training: Boolean): DayPlan {
        val pTot = t.protein / 25.0
        val cTot = t.carbs(training) / 40.0
        // Circa 0,28 g di grassi per ogni grammo di proteine arrivano già da carne, pesce, uova e latticini.
        val fTot = ((t.fat - t.protein * 0.28) / 10.0).coerceAtLeast(2.0)

        val breakfast = Tpl("7:30", "Colazione", .18, .22, .3, null, listOf("Yogurt greco", "Skyr"), listOf("Fiocchi d'avena", "Pane"), listOf("Noci", "Burro di arachidi"), false)
        val snack = Tpl("10:30", "Spuntino", .17, .11, 0.0, null, listOf("Bresaola", "Proteine whey"), listOf("Pane", "Frutta"), emptyList(), false)
        val lunch = Tpl("13:00", "Pranzo", .27, .22, .35, null, listOf("Petto di pollo", "Tonno"), listOf("Pasta", "Cous cous"), listOf("Olio"), true)
        val dinner = Tpl("20:00", "Cena", .28, .23, .35, null, listOf("Pesce bianco", "Salmone"), listOf("Patate", "Pane"), listOf("Olio"), true)
        val pre = "60-90 minuti prima: carboidrati facili, pochi grassi e poche fibre"

        val tpls: List<Tpl> = if (training) when (profile.trainingTime) {
            TrainingTime.MORNING -> listOf(
                Tpl("7:00", "Pre-allenamento", .1, .2, 0.0, "Leggero e veloce da digerire, 45-60 minuti prima", listOf("Proteine whey"), listOf("Frutta", "Gallette"), emptyList(), false),
                Tpl("10:00", "Colazione post-allenamento", .25, .3, .25, "Il pasto più ricco di carboidrati: ricarica le energie", listOf("Yogurt greco", "Uova"), listOf("Fiocchi d'avena", "Pane"), listOf("Noci"), false),
                lunch.copy(ps = .25, cs = .22),
                snack.copy(time = "16:30", name = "Merenda", cs = .08, fs = .1, fat = listOf("Noci")),
                dinner.copy(ps = .25, cs = .2, fs = .3),
            )
            TrainingTime.AFTERNOON -> listOf(
                breakfast, snack, lunch,
                Tpl("16:30", "Pre-allenamento", .08, .22, 0.0, pre, listOf("Bresaola", "Proteine whey"), listOf("Pane", "Gallette"), emptyList(), false),
                dinner.copy(name = "Cena post-allenamento", note = "Entro 2 ore dalla fine: carboidrati e proteine per il recupero", carb = listOf("Pasta", "Pane")),
            )
            TrainingTime.EVENING -> listOf(
                breakfast, snack, lunch,
                Tpl("17:30", "Pre-allenamento", .1, .22, 0.0, pre, listOf("Bresaola", "Proteine whey"), listOf("Pane", "Gallette"), emptyList(), false),
                dinner.copy(time = "21:30", name = "Cena post-allenamento", fs = .25, note = "Anche se è tardi non saltarla: carboidrati e proteine per il recupero", carb = listOf("Pasta", "Patate")),
            )
        } else listOf(
            breakfast.copy(cs = .27, fs = .25, prot = listOf("Uova", "Yogurt greco"), carb = listOf("Pane", "Fiocchi d'avena"), fat = listOf("Avocado", "Noci")),
            snack.copy(cs = .13),
            lunch.copy(ps = .25, cs = .27, fs = .25, prot = listOf("Lenticchie", "Petto di pollo"), carb = listOf("Pasta", "Cous cous")),
            Tpl("16:30", "Merenda", .17, .06, .25, null, listOf("Skyr", "Ricotta"), listOf("Gallette", "Frutta"), listOf("Noci", "Cioccolato"), false),
            dinner.copy(ps = .25, cs = .27, fs = .25, prot = listOf("Salmone", "Manzo"), carb = listOf("Patate", "Pane")),
        )

        val meals = tpls.map { x ->
            MealSlot(x.time, x.name, half(pTot * x.ps), half(cTot * x.cs), half(fTot * x.fs), x.note, x.prot, x.carb, x.fat, x.veg)
        }
        return DayPlan(training, meals)
    }
}

// --------------------------------------------------------------- Linee guida

data class GuideSection(val title: String, val items: List<String>)

object NutritionGuide {
    fun intro(programId: String, name: String): String {
        val who = name.ifBlank { "Ciao" }
        return if (programId == Programs.CUT)
            "$who, in definizione l'obiettivo è perdere grasso tenendo forza e muscoli. Mangi un po' meno di quanto consumi, le proteine salgono e i carboidrati restano concentrati attorno all'allenamento."
        else
            "$who, in massa l'obiettivo è costruire muscolo limitando il grasso. Mangi poco più di quanto consumi, con più carboidrati nei giorni di allenamento, quando servono davvero."
    }

    val howTo = GuideSection(
        "Come funziona",
        listOf(
            "Ogni pasto è fatto di porzioni: P proteine, C carboidrati, G grassi. Scegli tu gli alimenti dalla tabella delle porzioni, così puoi variare ogni giorno.",
            "Le verdure sono libere a pranzo e a cena: almeno 200-300 g per pasto, crude o cotte.",
            "I pesi sono sempre a crudo e al netto degli scarti. Le prime 2 settimane pesa tutto, poi andrai a occhio.",
            "Mezza porzione è metà della quantità in tabella.",
        ),
    )

    fun adjust(programId: String) = GuideSection(
        "Come regolarti",
        if (programId == Programs.CUT) listOf(
            "Pesati una volta a settimana, al mattino a digiuno. Obiettivo: -0,4/-0,7 kg a settimana.",
            "Se per 2 settimane il peso non scende, togli 1 porzione di carboidrati nei giorni di riposo.",
            "Se scendi più di 1 kg a settimana o i carichi calano, aggiungi 1 porzione di carboidrati nei giorni di allenamento.",
            "Ogni 6-8 settimane fai 7-10 giorni alle calorie di mantenimento per recuperare.",
        ) else listOf(
            "Pesati una volta a settimana, al mattino a digiuno. Obiettivo: +0,25/+0,35 kg a settimana.",
            "Se per 2 settimane il peso è fermo, aggiungi 1 porzione di carboidrati nei giorni di allenamento.",
            "Se sali più di 0,5 kg a settimana, togli 1 porzione di carboidrati nei giorni di riposo.",
            "Ricontrolla la vita ogni 2 settimane: se cresce più di 1 cm al mese stai accumulando troppo grasso.",
        ),
    )

    val timing = GuideSection(
        "Attorno all'allenamento",
        listOf(
            "Prima: carboidrati facili da digerire 60-90 minuti prima, con poche fibre e pochi grassi.",
            "Durante: acqua. Se superi i 75 minuti, una banana o una bevanda con carboidrati.",
            "Dopo: entro 2 ore un pasto con carboidrati e proteine. Non serve lo shake subito.",
            "Proteine distribuite in 4-5 pasti da 25-40 g: rendono di più di 2 pasti abbondanti.",
        ),
    )

    val weekly = GuideSection(
        "Frequenze settimanali",
        listOf(
            "Pesce 3-4 volte, di cui almeno 2 pesce azzurro o salmone.",
            "Legumi 3-4 volte, anche al posto di carne o pesce.",
            "Carne bianca 3-4 volte, carne rossa al massimo 2.",
            "Uova 3-4 volte. Salumi magri (bresaola, crudo sgrassato) al massimo 2.",
            "Yogurt o latticini freschi ogni giorno, formaggi stagionati al massimo 2 volte.",
            "Frutta 2-3 al giorno, verdura a ogni pasto principale.",
        ),
    )

    val supplements = GuideSection(
        "Integratori",
        listOf(
            "Creatina monoidrata: 3-5 g ogni giorno, anche nei giorni di riposo, a qualsiasi ora. Non servono fasi di carico.",
            "Proteine whey: un misurino vale 1 porzione di proteine. Usale quando non arrivi alla quota con il cibo.",
            "Vitamina D solo se un esame del sangue mostra valori bassi.",
        ),
    )

    val lifestyle = GuideSection(
        "Le altre regole",
        listOf(
            "Acqua: circa 35 ml per kg di peso al giorno, più mezzo litro per ogni ora di allenamento.",
            "Un pasto libero a settimana, senza compensare saltando pasti il giorno dopo.",
            "Alcol al massimo 1-2 bicchieri a settimana: rallenta il recupero.",
            "Dormi 7-9 ore: il muscolo cresce mentre recuperi.",
            "Giorno di calcetto: aggiungi 1 porzione di carboidrati e 1 di proteine.",
        ),
    )
}
