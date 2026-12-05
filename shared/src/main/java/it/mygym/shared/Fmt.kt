package it.mygym.shared

import java.util.Locale

object Fmt {
    fun kg(w: Double): String {
        val r = Math.round(w * 100) / 100.0
        return if (r == Math.floor(r)) r.toLong().toString() else r.toString().replace('.', ',')
    }

    fun clock(ms: Long): String {
        val t = (ms / 1000).coerceAtLeast(0)
        val h = t / 3600
        val m = (t % 3600) / 60
        val s = t % 60
        return if (h > 0) String.format(Locale.ITALY, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.ITALY, "%d:%02d", m, s)
    }

    /** "6-8" -> (6, 8); "10" -> (10, 10). */
    fun parseRange(reps: String): Pair<Int, Int> {
        val nums = Regex("\\d+").findAll(reps).map { it.value.toInt() }.toList()
        val low = nums.firstOrNull() ?: 8
        return low to (nums.getOrNull(1) ?: low)
    }

    fun setLabel(e: ExerciseEntry, s: SetEntry): String =
        if (e.bodyweight && s.weight == 0.0) "${s.reps} rep"
        else if (e.bodyweight) "+${kg(s.weight)} kg × ${s.reps}"
        else "${kg(s.weight)} kg × ${s.reps}"

    fun prevLabel(s: SetEntry): String =
        if (s.prevWeight != null && s.prevReps != null) "${kg(s.prevWeight)} × ${s.prevReps}" else "—"
}
