package app.fitforge.domain.model

import kotlinx.serialization.Serializable

enum class WorkoutMode(override val code: String, override val label: String, val description: String) : Coded {
    NORMAL("normal", "Séries", "Séries e repetições, com descanso entre as séries"),
    CIRCUITO("circuito", "Circuito", "Um exercício atrás do outro, repetindo as voltas"),
    TABATA("tabata", "Intervalado", "Tempo de esforço e de pausa fixos (Tabata/HIIT)"),
    EMOM("emom", "EMOM", "A cada intervalo, faça as repetições e descanse o resto"),
}

@Serializable
data class PlanItem(
    val exerciseId: String,
    val name: String,
    val sets: Int,
    val reps: Int?,
    val durationSec: Int?,
    val weightKg: Double?,
    val restSec: Int,
    val groupKey: Int? = null,
)

@Serializable
data class SessionPlan(
    val workoutId: Long?,
    val name: String,
    val mode: String,
    val rounds: Int,
    val workSec: Int,
    val restSec: Int,
    val items: List<PlanItem>,
    val place: String? = null,
) {
    val workoutMode: WorkoutMode get() = fromCode(mode, WorkoutMode.NORMAL)
}

enum class StepKind { SET, WORK, REST, PREP }

data class Step(
    val index: Int,
    val kind: StepKind,
    val itemIndex: Int,
    val setIndex: Int,
    val totalSets: Int,
    val restAfterSec: Int = 0,
    val durationSec: Int? = null,
    val round: Int = 0,
    val totalRounds: Int = 1,
) {
    val timed: Boolean get() = kind != StepKind.SET
}

object StepBuilder {
    const val PREP_SEC = 10

    fun build(plan: SessionPlan): List<Step> {
        val out = mutableListOf<Step>()
        val items = plan.items
        if (items.isEmpty()) return out
        when (plan.workoutMode) {
            WorkoutMode.NORMAL -> {
                var i = 0
                while (i < items.size) {
                    val g = items[i].groupKey
                    var j = i
                    if (g != null) while (j + 1 < items.size && items[j + 1].groupKey == g) j++
                    val block = (i..j).toList()
                    val rounds = block.maxOf { items[it].sets.coerceAtLeast(1) }
                    for (r in 0 until rounds) {
                        val inRound = block.filter { items[it].sets > r }
                        inRound.forEachIndexed { k, idx ->
                            val it = items[idx]
                            val rest = if (k == inRound.lastIndex) it.restSec else 0
                            out += Step(out.size, StepKind.SET, idx, r, it.sets, rest, it.durationSec, r, rounds)
                        }
                    }
                    i = j + 1
                }
            }
            WorkoutMode.CIRCUITO -> {
                val rounds = plan.rounds.coerceAtLeast(1)
                for (r in 0 until rounds) items.forEachIndexed { idx, it ->
                    val rest = if (idx == items.lastIndex) plan.restSec else it.restSec
                    out += Step(out.size, StepKind.SET, idx, r, rounds, rest, it.durationSec, r, rounds)
                }
            }
            WorkoutMode.TABATA -> {
                val rounds = plan.rounds.coerceAtLeast(1)
                out += Step(out.size, StepKind.PREP, 0, 0, rounds, durationSec = PREP_SEC, totalRounds = rounds)
                for (r in 0 until rounds) items.forEachIndexed { idx, _ ->
                    out += Step(out.size, StepKind.WORK, idx, r, rounds, durationSec = plan.workSec, round = r, totalRounds = rounds)
                    val last = r == rounds - 1 && idx == items.lastIndex
                    if (!last && plan.restSec > 0) {
                        val nextIdx = (idx + 1) % items.size
                        out += Step(out.size, StepKind.REST, nextIdx, r, rounds, durationSec = plan.restSec, round = r, totalRounds = rounds)
                    }
                }
            }
            WorkoutMode.EMOM -> {
                val rounds = plan.rounds.coerceAtLeast(1)
                out += Step(out.size, StepKind.PREP, 0, 0, rounds, durationSec = PREP_SEC, totalRounds = rounds)
                for (r in 0 until rounds) items.forEachIndexed { idx, _ ->
                    out += Step(out.size, StepKind.WORK, idx, r, rounds, durationSec = plan.workSec, round = r, totalRounds = rounds)
                }
            }
        }
        return out.mapIndexed { i, s -> s.copy(index = i) }
    }

    fun estimateMinutes(plan: SessionPlan): Int {
        val steps = build(plan)
        val sec = steps.sumOf { s ->
            when (s.kind) {
                StepKind.SET -> (s.durationSec ?: 40) + s.restAfterSec
                else -> s.durationSec ?: 0
            }
        }
        return ((sec + 59) / 60).coerceAtLeast(1)
    }
}
