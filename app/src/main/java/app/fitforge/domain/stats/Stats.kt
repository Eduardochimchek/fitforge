package app.fitforge.domain.stats

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class SetData(
    val sessionId: Long,
    val exerciseId: String,
    val reps: Int?,
    val weightKg: Double?,
    val durationSec: Int?,
    val completedAt: Long,
)

data class SessionData(val id: Long, val status: String, val startedAt: Long)

enum class DayStatus { FEITO, PARCIAL, PULADO }

enum class RecordKind(val label: String) {
    CARGA("Maior carga"),
    FORCA("Melhor força estimada"),
    REPS("Mais repetições"),
    TEMPO("Mais tempo"),
}

data class PersonalRecord(
    val maxWeight: Double? = null,
    val maxWeightReps: Int? = null,
    val best1rm: Double? = null,
    val maxReps: Int? = null,
    val maxDuration: Int? = null,
    val maxWeightAt: Long? = null,
)

data class NewRecord(val kind: RecordKind, val value: String)

object Stats {
    val zone: ZoneId get() = ZoneId.systemDefault()

    fun day(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun e1rm(weight: Double, reps: Int): Double = if (reps <= 1) weight else weight * (1 + reps / 30.0)

    private fun counts(status: String) = status == "feito" || status == "parcial"

    fun dayStatuses(sessions: List<SessionData>): Map<LocalDate, DayStatus> =
        sessions.groupBy { day(it.startedAt) }.mapValues { (_, list) ->
            when {
                list.any { it.status == "feito" } -> DayStatus.FEITO
                list.any { it.status == "parcial" } -> DayStatus.PARCIAL
                else -> DayStatus.PULADO
            }
        }

    fun weeklyCounts(sessions: List<SessionData>): Map<LocalDate, Int> =
        sessions.filter { counts(it.status) }
            .groupBy { weekStart(day(it.startedAt)) }
            .mapValues { (_, l) -> l.map { day(it.startedAt) }.distinct().size }

    data class Streak(val weeks: Int, val thisWeek: Int, val goal: Int, val best: Int)

    fun goalAt(history: Map<Long, Int>, current: Int, week: LocalDate): Int {
        if (history.isEmpty()) return current
        val key = week.toEpochDay()
        return history.filterKeys { it <= key }.maxByOrNull { it.key }?.value ?: history.minBy { it.key }.value
    }

    fun streak(
        sessions: List<SessionData>,
        goal: Int,
        today: LocalDate = LocalDate.now(),
        history: Map<Long, Int> = emptyMap(),
    ): Streak {
        val counts = weeklyCounts(sessions)
        val current = weekStart(today)
        val goalFor = { w: LocalDate -> if (w == current) goal else goalAt(history, goal, w) }
        val thisWeek = counts[current] ?: 0
        var weeks = if (thisWeek >= goal) 1 else 0
        var w = current.minusWeeks(1)
        while ((counts[w] ?: 0) >= goalFor(w)) {
            weeks++
            w = w.minusWeeks(1)
        }
        var best = 0
        var run = 0
        val first = counts.keys.minOrNull()
        if (first != null) {
            var x: LocalDate = first
            while (!x.isAfter(current)) {
                if ((counts[x] ?: 0) >= goalFor(x)) {
                    run++
                    best = maxOf(best, run)
                } else if (x != current) {
                    run = 0
                }
                x = x.plusWeeks(1)
            }
        }
        return Streak(weeks, thisWeek, goal, maxOf(best, weeks))
    }

    fun lastWeeks(today: LocalDate, n: Int): List<LocalDate> {
        val cur = weekStart(today)
        return (n - 1 downTo 0).map { cur.minusWeeks(it.toLong()) }
    }

    fun weeklyVolume(sets: List<SetData>, weeks: List<LocalDate>): List<Double> {
        val byWeek = sets.groupBy { weekStart(day(it.completedAt)) }
        return weeks.map { w -> byWeek[w].orEmpty().sumOf { (it.reps ?: 0) * (it.weightKg ?: 0.0) } }
    }

    fun record(sets: List<SetData>): PersonalRecord {
        if (sets.isEmpty()) return PersonalRecord()
        val weighted = sets.filter { (it.weightKg ?: 0.0) > 0 }
        val top = weighted.maxWithOrNull(compareBy<SetData> { it.weightKg!! }.thenBy { it.reps ?: 0 })
        val best1rm = weighted.filter { (it.reps ?: 0) > 0 }.maxOfOrNull { e1rm(it.weightKg!!, it.reps!!) }
        val bodyweight = sets.filter { (it.weightKg ?: 0.0) <= 0 }
        return PersonalRecord(
            maxWeight = top?.weightKg,
            maxWeightReps = top?.reps,
            best1rm = best1rm,
            maxReps = bodyweight.mapNotNull { it.reps }.maxOrNull(),
            maxDuration = sets.mapNotNull { it.durationSec }.maxOrNull(),
            maxWeightAt = top?.completedAt,
        )
    }

    fun beats(previous: PersonalRecord, reps: Int?, weightKg: Double?, durationSec: Int?): NewRecord? {
        val w = weightKg ?: 0.0
        if (w > 0) {
            val pw = previous.maxWeight
            if (pw != null && w > pw) return NewRecord(RecordKind.CARGA, fmt(w) + " kg")
            val p1 = previous.best1rm
            if (p1 != null && reps != null && reps > 0 && e1rm(w, reps) > p1 + 0.01) {
                return NewRecord(RecordKind.FORCA, "${fmt(w)} kg × $reps")
            }
            return null
        }
        val pr = previous.maxReps
        if (reps != null && pr != null && reps > pr) return NewRecord(RecordKind.REPS, "$reps reps")
        val pd = previous.maxDuration
        if (durationSec != null && pd != null && durationSec > pd) return NewRecord(RecordKind.TEMPO, "${durationSec}s")
        return null
    }

    data class ProgressPoint(val day: LocalDate, val value: Double)

    fun progression(sets: List<SetData>): Pair<String, List<ProgressPoint>> {
        val weighted = sets.any { (it.weightKg ?: 0.0) > 0 }
        val timed = !weighted && sets.all { it.reps == null && it.durationSec != null }
        val bySession = sets.groupBy { it.sessionId }.values.map { list ->
            val d = day(list.minOf { it.completedAt })
            val v = when {
                weighted -> list.maxOf { it.weightKg ?: 0.0 }
                timed -> list.maxOf { (it.durationSec ?: 0).toDouble() }
                else -> list.maxOf { (it.reps ?: 0).toDouble() }
            }
            ProgressPoint(d, v)
        }.sortedBy { it.day }
        val label = when {
            weighted -> "Carga máxima (kg)"
            timed -> "Maior tempo (s)"
            else -> "Mais repetições"
        }
        return label to bySession
    }

    fun movingAverage(points: List<Pair<LocalDate, Double>>, days: Int = 7): List<Double> {
        val sorted = points.sortedBy { it.first }
        return sorted.map { (d, _) ->
            val from = d.minusDays((days - 1).toLong())
            val window = sorted.filter { !it.first.isBefore(from) && !it.first.isAfter(d) }
            window.sumOf { it.second } / window.size
        }
    }

    fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", v)
}
