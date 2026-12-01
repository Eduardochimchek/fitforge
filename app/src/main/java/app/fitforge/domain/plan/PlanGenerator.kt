package app.fitforge.domain.plan

import app.fitforge.domain.model.PlanItem
import app.fitforge.domain.model.SessionPlan
import app.fitforge.domain.model.StepBuilder

data class ExInfo(
    val id: String,
    val name: String,
    val equipment: String,
    val homeFriendly: Boolean,
    val level: String,
    val timeBased: Boolean,
)

enum class Slot { SQUAT, HINGE, GLUTE, LUNGE, PUSH_H, PUSH_V, PULL_V, PULL_H, CORE, BICEPS, TRICEPS, SHOULDER, CALVES, HIIT, MOBILITY }

enum class DayType(val title: String) {
    FULL_A("Corpo inteiro A"),
    FULL_B("Corpo inteiro B"),
    UPPER("Superiores"),
    LOWER("Inferiores"),
    PUSH("Empurrar · peito, ombro e tríceps"),
    PULL("Puxar · costas e bíceps"),
    LEGS("Pernas e core"),
    HIIT("HIIT"),
    CIRCUIT("Circuito queima"),
    MOBILITY("Mobilidade"),
}

data class GeneratedWorkout(
    val name: String,
    val type: DayType,
    val place: String,
    val mode: String,
    val rounds: Int,
    val workSec: Int,
    val restSec: Int,
    val items: List<PlanItem>,
) {
    val minutes: Int get() = StepBuilder.estimateMinutes(SessionPlan(null, name, mode, rounds, workSec, restSec, items))
}

data class GeneratedPlan(val workouts: List<GeneratedWorkout>, val weekdays: List<Int>)

object PlanGenerator {
    private val CANDIDATES: Map<Slot, List<String>> = mapOf(
        Slot.SQUAT to listOf("Barbell_Squat", "Leg_Press", "Goblet_Squat", "Dumbbell_Squat", "x_agachamento_bulgaro", "Bodyweight_Squat", "x_agachamento_sumo", "Hack_Squat"),
        Slot.HINGE to listOf("Romanian_Deadlift", "Stiff-Legged_Dumbbell_Deadlift", "Barbell_Hip_Thrust", "Barbell_Deadlift", "Single_Leg_Glute_Bridge", "Butt_Lift_Bridge", "x_elevacao_pelvica_marchando"),
        Slot.GLUTE to listOf("Barbell_Hip_Thrust", "Single_Leg_Glute_Bridge", "Glute_Kickback", "Butt_Lift_Bridge", "x_elevacao_pelvica_marchando", "x_hidrante"),
        Slot.LUNGE to listOf("Dumbbell_Lunges", "Barbell_Lunge", "Split_Squat_with_Dumbbells", "Bodyweight_Walking_Lunge", "x_afundo_lateral", "Dumbbell_Step_Ups", "x_step_up_cadeira", "x_afundo_cruzado"),
        Slot.PUSH_H to listOf("Barbell_Bench_Press_-_Medium_Grip", "Dumbbell_Bench_Press", "Machine_Bench_Press", "Incline_Dumbbell_Press", "Pushups", "x_flexao_joelhos", "Push-Up_Wide", "x_flexao_parede"),
        Slot.PUSH_V to listOf("Dumbbell_Shoulder_Press", "Machine_Shoulder_Military_Press", "Barbell_Shoulder_Press", "Arnold_Dumbbell_Press", "x_flexao_pike", "Shoulder_Press_-_With_Bands"),
        Slot.PULL_V to listOf("Wide-Grip_Lat_Pulldown", "Pullups", "Close-Grip_Front_Lat_Pulldown", "Chin-Up", "Band_Assisted_Pull-Up", "x_negativa_barra"),
        Slot.PULL_H to listOf("Seated_Cable_Rows", "One-Arm_Dumbbell_Row", "Bent_Over_Barbell_Row", "Bent_Over_Two-Dumbbell_Row", "Inverted_Row", "x_remada_toalha", "Superman"),
        Slot.CORE to listOf("Plank", "Dead_Bug", "x_hollow_hold", "Russian_Twist", "Hanging_Leg_Raise", "Reverse_Crunch", "Crunches", "x_prancha_toque_ombro"),
        Slot.BICEPS to listOf("Barbell_Curl", "Dumbbell_Bicep_Curl", "Hammer_Curls", "Standing_Biceps_Cable_Curl"),
        Slot.TRICEPS to listOf("Triceps_Pushdown_-_Rope_Attachment", "Triceps_Pushdown", "Standing_Dumbbell_Triceps_Extension", "Tricep_Dumbbell_Kickback", "Bench_Dips", "x_flexao_diamante"),
        Slot.SHOULDER to listOf("Side_Lateral_Raise", "Face_Pull", "Lateral_Raise_-_With_Bands", "Band_Pull_Apart", "Reverse_Flyes"),
        Slot.CALVES to listOf("Standing_Calf_Raises", "Standing_Dumbbell_Calf_Raise", "x_panturrilha_unilateral", "Seated_Calf_Raise"),
        Slot.HIIT to listOf("x_polichinelo", "Mountain_Climbers", "x_burpee", "Freehand_Jump_Squat", "x_skipping_alto", "x_prancha_toque_ombro", "x_squat_thrust", "x_escalador_cruzado", "Star_Jump", "Split_Jump", "x_burpee_sem_salto", "x_corrida_estacionaria", "Rope_Jumping"),
        Slot.MOBILITY to listOf("Cat_Stretch", "x_rotacao_toracica", "Worlds_Greatest_Stretch", "x_mobilidade_90_90", "x_pombo", "x_alongamento_cobra", "Childs_Pose"),
    )

    val FREE_EQUIPMENT = setOf("nenhum", "colchonete")
    private val FILLERS = listOf(Slot.CORE, Slot.HINGE, Slot.LUNGE, Slot.SHOULDER, Slot.CALVES, Slot.CORE, Slot.SQUAT)

    private val BEGINNER_AVOID = setOf("Barbell_Deadlift", "x_burpee", "Pullups", "Chin-Up", "Hanging_Leg_Raise", "Split_Jump", "x_hollow_hold")
    private val BEGINNER_HIIT_SWAP = mapOf("x_burpee" to "x_burpee_sem_salto")

    private val LAYOUT: Map<DayType, List<Pair<Slot, Boolean>>> = mapOf(
        DayType.FULL_A to listOf(Slot.SQUAT to true, Slot.PUSH_H to true, Slot.PULL_H to true, Slot.HINGE to true, Slot.PUSH_V to false, Slot.CORE to false, Slot.PULL_V to false, Slot.CALVES to false),
        DayType.FULL_B to listOf(Slot.HINGE to true, Slot.PULL_V to true, Slot.PUSH_V to true, Slot.LUNGE to true, Slot.PUSH_H to false, Slot.CORE to false, Slot.PULL_H to false, Slot.SHOULDER to false),
        DayType.UPPER to listOf(Slot.PUSH_H to true, Slot.PULL_V to true, Slot.PUSH_V to true, Slot.PULL_H to true, Slot.SHOULDER to false, Slot.BICEPS to false, Slot.TRICEPS to false),
        DayType.LOWER to listOf(Slot.SQUAT to true, Slot.HINGE to true, Slot.LUNGE to true, Slot.GLUTE to false, Slot.CALVES to false, Slot.CORE to false),
        DayType.PUSH to listOf(Slot.PUSH_H to true, Slot.PUSH_V to true, Slot.PUSH_H to true, Slot.SHOULDER to false, Slot.TRICEPS to false, Slot.TRICEPS to false),
        DayType.PULL to listOf(Slot.PULL_V to true, Slot.PULL_H to true, Slot.PULL_H to true, Slot.SHOULDER to false, Slot.BICEPS to false, Slot.CORE to false),
        DayType.LEGS to listOf(Slot.SQUAT to true, Slot.HINGE to true, Slot.LUNGE to true, Slot.GLUTE to false, Slot.CALVES to false, Slot.CORE to false),
        DayType.CIRCUIT to listOf(Slot.SQUAT to true, Slot.PUSH_H to true, Slot.HIIT to true, Slot.LUNGE to true, Slot.PULL_H to true, Slot.HIIT to true, Slot.CORE to true),
    )

    fun split(goal: Goal, days: Int, place: TrainPlace): List<DayType> {
        val d = days.coerceIn(1, 7)
        val gym = place != TrainPlace.CASA
        return when (goal) {
            Goal.EMAGRECER -> when (d) {
                1 -> listOf(DayType.CIRCUIT)
                2 -> listOf(DayType.FULL_A, DayType.FULL_B)
                3 -> listOf(DayType.FULL_A, DayType.HIIT, DayType.FULL_B)
                4 -> listOf(DayType.UPPER, DayType.LOWER, DayType.HIIT, DayType.CIRCUIT)
                5 -> listOf(DayType.FULL_A, DayType.HIIT, DayType.FULL_B, DayType.HIIT, DayType.CIRCUIT)
                6 -> listOf(DayType.UPPER, DayType.LOWER, DayType.HIIT, DayType.UPPER, DayType.LOWER, DayType.HIIT)
                else -> listOf(DayType.UPPER, DayType.LOWER, DayType.HIIT, DayType.UPPER, DayType.LOWER, DayType.HIIT, DayType.MOBILITY)
            }
            Goal.MASSA -> if (!gym) when (d) {
                1 -> listOf(DayType.FULL_A)
                2 -> listOf(DayType.FULL_A, DayType.FULL_B)
                3 -> listOf(DayType.FULL_A, DayType.FULL_B, DayType.FULL_A)
                4 -> listOf(DayType.UPPER, DayType.LOWER, DayType.UPPER, DayType.LOWER)
                5 -> listOf(DayType.UPPER, DayType.LOWER, DayType.FULL_A, DayType.UPPER, DayType.LOWER)
                6 -> listOf(DayType.UPPER, DayType.LOWER, DayType.UPPER, DayType.LOWER, DayType.UPPER, DayType.LOWER)
                else -> listOf(DayType.UPPER, DayType.LOWER, DayType.UPPER, DayType.LOWER, DayType.UPPER, DayType.LOWER, DayType.MOBILITY)
            } else when (d) {
                1 -> listOf(DayType.FULL_A)
                2 -> listOf(DayType.FULL_A, DayType.FULL_B)
                3 -> listOf(DayType.PUSH, DayType.PULL, DayType.LEGS)
                4 -> listOf(DayType.UPPER, DayType.LOWER, DayType.UPPER, DayType.LOWER)
                5 -> listOf(DayType.PUSH, DayType.PULL, DayType.LEGS, DayType.UPPER, DayType.LOWER)
                6 -> listOf(DayType.PUSH, DayType.PULL, DayType.LEGS, DayType.PUSH, DayType.PULL, DayType.LEGS)
                else -> listOf(DayType.PUSH, DayType.PULL, DayType.LEGS, DayType.PUSH, DayType.PULL, DayType.LEGS, DayType.MOBILITY)
            }
            Goal.CONDICIONAMENTO -> when (d) {
                1 -> listOf(DayType.CIRCUIT)
                2 -> listOf(DayType.FULL_A, DayType.HIIT)
                3 -> listOf(DayType.FULL_A, DayType.HIIT, DayType.FULL_B)
                4 -> listOf(DayType.FULL_A, DayType.HIIT, DayType.FULL_B, DayType.CIRCUIT)
                5 -> listOf(DayType.FULL_A, DayType.HIIT, DayType.FULL_B, DayType.CIRCUIT, DayType.HIIT)
                6 -> listOf(DayType.FULL_A, DayType.HIIT, DayType.FULL_B, DayType.CIRCUIT, DayType.HIIT, DayType.MOBILITY)
                else -> listOf(DayType.FULL_A, DayType.HIIT, DayType.FULL_B, DayType.CIRCUIT, DayType.HIIT, DayType.FULL_A, DayType.MOBILITY)
            }
        }
    }

    private fun levelRank(code: String) = when (code) {
        "intermediario" -> 1
        "avancado" -> 2
        else -> 0
    }

    private fun available(info: ExInfo, atHome: Boolean, homeEquipment: Set<String>): Boolean =
        if (atHome) info.homeFriendly && (info.equipment in FREE_EQUIPMENT || info.equipment in homeEquipment) else true

    fun generate(
        profile: UserProfile,
        homeEquipment: Set<String>,
        catalog: Map<String, ExInfo>,
    ): GeneratedPlan {
        val types = split(profile.goal, profile.daysPerWeek, profile.place)
        val counter = mutableMapOf<DayType, Int>()
        val workouts = types.map { type ->
            val n = counter.getOrDefault(type, 0)
            counter[type] = n + 1
            val atHome = when (profile.place) {
                TrainPlace.CASA -> true
                TrainPlace.ACADEMIA -> type == DayType.MOBILITY
                TrainPlace.AMBOS -> type == DayType.HIIT || type == DayType.MOBILITY || type == DayType.CIRCUIT
            }
            val variant = n
            val base = when (type) {
                DayType.HIIT -> hiit(profile, homeEquipment, catalog, variant)
                DayType.MOBILITY -> mobility(catalog)
                DayType.CIRCUIT -> circuit(profile, atHome, homeEquipment, catalog, variant)
                else -> strength(type, profile, atHome, homeEquipment, catalog, variant)
            }
            val repeated = types.count { it == type } > 1
            base.copy(name = if (repeated) "${type.title} · ${n + 1}" else type.title)
        }
        val days = profile.weekdays.takeIf { it.size == workouts.size }?.sorted() ?: defaultWeekdays(workouts.size)
        return GeneratedPlan(workouts, days)
    }

    private fun pick(
        slot: Slot,
        variant: Int,
        used: Set<String>,
        profile: UserProfile,
        atHome: Boolean,
        homeEquipment: Set<String>,
        catalog: Map<String, ExInfo>,
    ): ExInfo? {
        val beginner = profile.experience == Experience.INICIANTE
        val userLevel = levelRank(profile.experience.code)
        val ok = CANDIDATES[slot].orEmpty()
            .map { if (beginner) BEGINNER_HIIT_SWAP[it] ?: it else it }
            .distinct()
            .mapNotNull { catalog[it] }
            .filter { it.id !in used && available(it, atHome, homeEquipment) }
        val preferred = ok.filter { levelRank(it.level) <= userLevel && !(beginner && it.id in BEGINNER_AVOID) }
        val list = preferred.ifEmpty { ok }
        if (list.isEmpty()) return null
        return list[variant % list.size]
    }

    private data class Params(val sets: Int, val reps: Int, val rest: Int, val accSets: Int, val accReps: Int, val accRest: Int, val holdSec: Int)

    private fun params(p: UserProfile): Params {
        val sets = when (p.experience) {
            Experience.INICIANTE -> 3
            Experience.INTERMEDIARIO -> 3
            Experience.AVANCADO -> 4
        }
        val hold = if (p.experience == Experience.INICIANTE) 30 else 45
        return when (p.goal) {
            Goal.EMAGRECER -> Params(sets, 12, 60, sets.coerceAtMost(3), 15, 45, hold)
            Goal.MASSA -> Params(if (p.experience == Experience.INICIANTE) 3 else 4, 10, if (p.experience == Experience.INICIANTE) 90 else 120, 3, 12, 60, hold)
            Goal.CONDICIONAMENTO -> Params(sets, 12, 45, sets.coerceAtMost(3), 15, 45, hold)
        }
    }

    private fun strength(
        type: DayType,
        profile: UserProfile,
        atHome: Boolean,
        homeEquipment: Set<String>,
        catalog: Map<String, ExInfo>,
        variant: Int,
    ): GeneratedWorkout {
        val pr = params(profile)
        val layout = LAYOUT.getValue(type)
        val used = mutableSetOf<String>()
        val items = mutableListOf<PlanItem>()
        val budget = profile.minutes
        for ((slot, main) in layout) {
            val ex = pick(slot, variant, used, profile, atHome, homeEquipment, catalog) ?: continue
            val item = PlanItem(
                exerciseId = ex.id,
                name = ex.name,
                sets = if (main) pr.sets else pr.accSets,
                reps = if (ex.timeBased) null else if (main) pr.reps else pr.accReps,
                durationSec = if (ex.timeBased) pr.holdSec else null,
                weightKg = null,
                restSec = if (main) pr.rest else pr.accRest,
            )
            val trial = items + item
            val minutes = StepBuilder.estimateMinutes(SessionPlan(null, "", "normal", 1, 0, 0, trial))
            if (items.size >= 4 && minutes > budget) break
            items += item
            used += ex.id
        }
        var f = 0
        while (items.size < 4 && f < FILLERS.size) {
            val ex = pick(FILLERS[f], variant + f, used, profile, atHome, homeEquipment, catalog)
            f++
            if (ex == null) continue
            items += PlanItem(ex.id, ex.name, pr.accSets, if (ex.timeBased) null else pr.accReps, if (ex.timeBased) pr.holdSec else null, null, pr.accRest)
            used += ex.id
        }
        val finalItems = if (atHome && profile.goal == Goal.EMAGRECER) items.map { it.copy(restSec = minOf(it.restSec, 45)) } else items
        return GeneratedWorkout(type.title, type, if (atHome) "casa" else "academia", "normal", 3, 40, 20, finalItems)
    }

    private fun circuit(
        profile: UserProfile,
        atHome: Boolean,
        homeEquipment: Set<String>,
        catalog: Map<String, ExInfo>,
        variant: Int,
    ): GeneratedWorkout {
        val used = mutableSetOf<String>()
        val items = LAYOUT.getValue(DayType.CIRCUIT).mapNotNull { (slot, _) ->
            val ex = pick(slot, variant, used, profile, atHome, homeEquipment, catalog) ?: return@mapNotNull null
            used += ex.id
            val timed = ex.timeBased || slot == Slot.HIIT
            PlanItem(ex.id, ex.name, 1, if (timed) null else 12, if (timed) 30 else null, null, 15)
        }
        val perRound = items.sumOf { (it.durationSec ?: 40) + it.restSec }
        val rounds = ((profile.minutes * 60) / (perRound + 60)).coerceIn(2, 5)
        return GeneratedWorkout(DayType.CIRCUIT.title, DayType.CIRCUIT, if (atHome) "casa" else "academia", "circuito", rounds, 40, 60, items)
    }

    private fun hiit(profile: UserProfile, homeEquipment: Set<String>, catalog: Map<String, ExInfo>, variant: Int): GeneratedWorkout {
        val used = mutableSetOf<String>()
        val beginner = profile.experience == Experience.INICIANTE
        val work = if (beginner) 30 else 40
        val rest = if (beginner) 30 else 20
        val items = (0 until 6).mapNotNull { k ->
            val ex = pick(Slot.HIIT, variant * 2, used, profile, true, homeEquipment, catalog) ?: return@mapNotNull null
            used += ex.id
            PlanItem(ex.id, ex.name, 1, null, work, null, rest)
        }
        val perRound = items.size * (work + rest)
        val rounds = ((profile.minutes.coerceAtMost(30) * 60) / perRound.coerceAtLeast(1)).coerceIn(2, 4)
        return GeneratedWorkout(DayType.HIIT.title, DayType.HIIT, "casa", "tabata", rounds, work, rest, items)
    }

    private fun mobility(catalog: Map<String, ExInfo>): GeneratedWorkout {
        val items = CANDIDATES.getValue(Slot.MOBILITY).mapNotNull { catalog[it] }.filter { it.equipment in FREE_EQUIPMENT }.map {
            PlanItem(it.id, it.name, 1, null, 45, null, 10)
        }
        return GeneratedWorkout(DayType.MOBILITY.title, DayType.MOBILITY, "casa", "circuito", 1, 45, 0, items)
    }
}
