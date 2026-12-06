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
        Food("Fette biscottate", 50, note = "circa 6 fette"),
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

/** Un'alternativa per un pasto: un alimento per gruppo, indicato con l'inizio del nome in [Foods]. */
data class MealOption(val label: String, val protein: String, val carb: String, val fat: String)

/** Alternativa già calcolata in grammi, pronta da mostrare. */
data class MealChoice(val label: String, val lines: List<String>)

/** Un pasto della giornata: porzioni e alternative tra cui scegliere. */
data class MealSlot(
    val time: String,
    val name: String,
    val p: Double,
    val c: Double,
    val f: Double,
    val note: String?,
    val options: List<MealOption>,
    val withVeg: Boolean,
) {
    /** Alternative concrete in grammi, senza quelle che usano alimenti esclusi dal profilo. */
    fun choices(excluded: List<String>): List<MealChoice> {
        fun ok(name: String) = excluded.none { it.isNotBlank() && name.contains(it.trim(), ignoreCase = true) }
        fun find(list: List<Food>, prefix: String) = list.firstOrNull { it.name.startsWith(prefix) }
        fun line(food: Food?, portions: Double) = if (portions > 0.0 && food != null) "${food.name} ${food.amount(portions)}" else null
        val veg = Foods.vegetables.filter(::ok)
        fun vegLine(i: Int): String? {
            if (!withVeg || veg.isEmpty()) return null
            val some = List(minOf(3, veg.size)) { veg[(i * 3 + it) % veg.size] }
            return "Verdure a volontà (${some.joinToString(", ").lowercase()}…)"
        }

        val result = options.mapIndexedNotNull { i, o ->
            val used = listOf(find(Foods.carbs, o.carb) to c, find(Foods.protein, o.protein) to p, find(Foods.fat, o.fat) to f)
            if (used.any { (food, portions) -> portions > 0.0 && (food == null || !ok(food.name)) }) return@mapIndexedNotNull null
            MealChoice(o.label, used.mapNotNull { (food, portions) -> line(food, portions) } + listOfNotNull(vegLine(i)))
        }
        if (result.isNotEmpty()) return result
        // Tutte le alternative contengono alimenti esclusi: ripiega sui primi alimenti ammessi.
        return listOf(
            MealChoice(
                "Esempio",
                listOfNotNull(
                    line(Foods.carbs.firstOrNull { ok(it.name) }, c),
                    line(Foods.protein.firstOrNull { ok(it.name) }, p),
                    line(Foods.fat.firstOrNull { ok(it.name) }, f),
                    vegLine(0),
                ),
            ),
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
        val opts: List<MealOption>, val veg: Boolean,
    )

    /** Porta in testa l'alternativa [n], così giorni diversi propongono per prima una scelta diversa. */
    private fun List<MealOption>.from(n: Int) = drop(n) + take(n)

    private val breakfastOptions = listOf(
        MealOption("Yogurt e avena", "Yogurt greco", "Fiocchi d'avena", "Noci"),
        MealOption("Uova e pane", "Uova", "Pane", "Avocado"),
        MealOption("Skyr e cereali", "Skyr", "Corn flakes", "Cioccolato"),
        MealOption("Porridge proteico", "Proteine whey", "Fiocchi d'avena", "Burro di arachidi"),
        MealOption("Ricotta e fette", "Ricotta", "Fette biscottate", "Noci"),
        MealOption("Fiocchi di latte e pane", "Fiocchi di latte", "Pane", "Burro di arachidi"),
    )
    private val snackOptions = listOf(
        MealOption("Panino con bresaola", "Bresaola", "Pane", "Noci"),
        MealOption("Yogurt e frutta", "Yogurt greco", "Frutta", "Noci"),
        MealOption("Shake e frutta", "Proteine whey", "Frutta", "Burro di arachidi"),
        MealOption("Skyr e gallette", "Skyr", "Gallette", "Cioccolato"),
        MealOption("Tonno e gallette", "Tonno", "Gallette", "Avocado"),
    )
    private val lunchOptions = listOf(
        MealOption("Pollo e pasta o riso", "Petto di pollo", "Pasta", "Olio"),
        MealOption("Tonno e cous cous", "Tonno", "Cous cous", "Olio"),
        MealOption("Legumi e cereali", "Lenticchie", "Pasta", "Olio"),
        MealOption("Manzo e patate", "Manzo", "Patate", "Olio"),
        MealOption("Uova e pane", "Uova", "Pane", "Avocado"),
        MealOption("Bresaola e pane", "Bresaola", "Pane", "Parmigiano"),
    )
    private val dinnerOptions = listOf(
        MealOption("Pesce e patate", "Pesce bianco", "Patate", "Olio"),
        MealOption("Salmone e riso", "Salmone", "Pasta", "Olio"),
        MealOption("Pollo e pane", "Petto di pollo", "Pane", "Olio"),
        MealOption("Manzo e patate dolci", "Manzo", "Patate dolci", "Olio"),
        MealOption("Frittata e pane", "Uova", "Pane", "Parmigiano"),
        MealOption("Gamberi e cous cous", "Gamberi", "Cous cous", "Olio"),
        MealOption("Tofu e riso", "Tofu", "Pasta", "Semi"),
    )
    private val preWorkoutOptions = listOf(
        MealOption("Panino con bresaola", "Bresaola", "Pane", "Noci"),
        MealOption("Shake e banana", "Proteine whey", "Frutta", "Noci"),
        MealOption("Yogurt e miele", "Yogurt greco", "Miele", "Noci"),
        MealOption("Skyr e gallette", "Skyr", "Gallette", "Noci"),
        MealOption("Fiocchi di latte e fette", "Fiocchi di latte", "Fette biscottate", "Noci"),
    )
    private val afternoonSnackOptions = listOf(
        MealOption("Skyr e gallette", "Skyr", "Gallette", "Noci"),
        MealOption("Ricotta e frutta", "Ricotta", "Frutta", "Cioccolato"),
        MealOption("Yogurt e frutta", "Yogurt greco", "Frutta", "Noci"),
        MealOption("Fiocchi di latte e pane", "Fiocchi di latte", "Pane", "Avocado"),
        MealOption("Shake e gallette", "Proteine whey", "Gallette", "Burro di arachidi"),
    )

    /** Ripartisce le porzioni del giorno nei 5 pasti, attorno all'orario di allenamento. */
    fun plan(t: Targets, profile: UserProfile, training: Boolean): DayPlan {
        val pTot = t.protein / 25.0
        val cTot = t.carbs(training) / 40.0
        // Circa 0,28 g di grassi per ogni grammo di proteine arrivano già da carne, pesce, uova e latticini.
        val fTot = ((t.fat - t.protein * 0.28) / 10.0).coerceAtLeast(2.0)

        val breakfast = Tpl("7:30", "Colazione", .18, .22, .3, null, breakfastOptions, false)
        val snack = Tpl("10:30", "Spuntino", .17, .11, 0.0, null, snackOptions, false)
        val lunch = Tpl("13:00", "Pranzo", .27, .22, .35, null, lunchOptions, true)
        val dinner = Tpl("20:00", "Cena", .28, .23, .35, null, dinnerOptions, true)
        val pre = "60-90 minuti prima: carboidrati facili, pochi grassi e poche fibre"

        val tpls: List<Tpl> = if (training) when (profile.trainingTime) {
            TrainingTime.MORNING -> listOf(
                Tpl("7:00", "Pre-allenamento", .1, .2, 0.0, "Leggero e veloce da digerire, 45-60 minuti prima", preWorkoutOptions.from(1), false),
                Tpl("10:00", "Colazione post-allenamento", .25, .3, .25, "Il pasto più ricco di carboidrati: ricarica le energie", breakfastOptions, false),
                lunch.copy(ps = .25, cs = .22),
                snack.copy(time = "16:30", name = "Merenda", cs = .08, fs = .1, opts = afternoonSnackOptions),
                dinner.copy(ps = .25, cs = .2, fs = .3),
            )
            TrainingTime.AFTERNOON -> listOf(
                breakfast, snack, lunch,
                Tpl("16:30", "Pre-allenamento", .08, .22, 0.0, pre, preWorkoutOptions, false),
                dinner.copy(name = "Cena post-allenamento", note = "Entro 2 ore dalla fine: carboidrati e proteine per il recupero", opts = dinnerOptions.from(1)),
            )
            TrainingTime.EVENING -> listOf(
                breakfast, snack, lunch,
                Tpl("17:30", "Pre-allenamento", .1, .22, 0.0, pre, preWorkoutOptions, false),
                dinner.copy(time = "21:30", name = "Cena post-allenamento", fs = .25, note = "Anche se è tardi non saltarla: carboidrati e proteine per il recupero", opts = dinnerOptions.from(1)),
            )
        } else listOf(
            breakfast.copy(cs = .27, fs = .25, opts = breakfastOptions.from(1)),
            snack.copy(cs = .13, opts = snackOptions.from(1)),
            lunch.copy(ps = .25, cs = .27, fs = .25, opts = lunchOptions.from(2)),
            Tpl("16:30", "Merenda", .17, .06, .25, null, afternoonSnackOptions, false),
            dinner.copy(ps = .25, cs = .27, fs = .25, opts = dinnerOptions.from(1)),
        )

        val meals = tpls.map { x ->
            MealSlot(x.time, x.name, half(pTot * x.ps), half(cTot * x.cs), half(fTot * x.fs), x.note, x.opts, x.veg)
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
            "Ogni pasto è fatto di porzioni: P proteine, C carboidrati, G grassi.",
            "Per ogni pasto trovi più alternative già calcolate in grammi: tocca quella che preferisci. Puoi anche comporre il tuo pasto dalla tabella delle porzioni.",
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
