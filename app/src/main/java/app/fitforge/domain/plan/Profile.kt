package app.fitforge.domain.plan

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

enum class Goal(val label: String, val description: String) {
    EMAGRECER("Emagrecer", "Queimar gordura mantendo a força"),
    MASSA("Ganhar massa", "Ganhar músculo e força"),
    CONDICIONAMENTO("Condicionamento", "Mais fôlego, disposição e saúde"),
}

enum class Sex(val label: String) { MASCULINO("Masculino"), FEMININO("Feminino") }

enum class Experience(val label: String, val description: String, val code: String) {
    INICIANTE("Iniciante", "Treino há menos de 6 meses ou estou voltando", "iniciante"),
    INTERMEDIARIO("Intermediário", "Treino com frequência há mais de 6 meses", "intermediario"),
    AVANCADO("Avançado", "Treino há anos e conheço bem os exercícios", "avancado"),
}

enum class TrainPlace(val label: String) { CASA("Em casa"), ACADEMIA("Na academia"), AMBOS("Os dois") }

@Serializable
data class UserProfile(
    val weightKg: Double? = null,
    val heightCm: Int? = null,
    val age: Int? = null,
    val sex: Sex? = null,
    val goal: Goal = Goal.EMAGRECER,
    val experience: Experience = Experience.INICIANTE,
    val place: TrainPlace = TrainPlace.AMBOS,
    val daysPerWeek: Int = 3,
    val minutes: Int = 45,
    val weekdays: List<Int> = emptyList(),
) {
    val bmi: Double?
        get() {
            val w = weightKg ?: return null
            val h = heightCm ?: return null
            if (h <= 0) return null
            val m = h / 100.0
            return w / (m * m)
        }

    val bmr: Int?
        get() {
            val w = weightKg ?: return null
            val h = heightCm ?: return null
            val a = age ?: return null
            val s = sex ?: return null
            val base = 10 * w + 6.25 * h - 5 * a
            return (base + if (s == Sex.MASCULINO) 5 else -161).roundToInt()
        }

    val activityFactor: Double
        get() = when (daysPerWeek) {
            0, 1 -> 1.2
            2, 3 -> 1.375
            4, 5 -> 1.55
            else -> 1.725
        }

    val tdee: Int? get() = bmr?.let { (it * activityFactor).roundToInt() }

    val suggestedKcal: Int?
        get() = tdee?.let {
            when (goal) {
                Goal.EMAGRECER -> it - 500
                Goal.MASSA -> it + 300
                Goal.CONDICIONAMENTO -> it
            }
        }
}

fun bmiLabel(bmi: Double): String = when {
    bmi < 18.5 -> "abaixo do peso"
    bmi < 25 -> "peso normal"
    bmi < 30 -> "sobrepeso"
    bmi < 35 -> "obesidade grau I"
    bmi < 40 -> "obesidade grau II"
    else -> "obesidade grau III"
}

fun defaultWeekdays(days: Int): List<Int> = when (days.coerceIn(1, 7)) {
    1 -> listOf(1)
    2 -> listOf(1, 4)
    3 -> listOf(1, 3, 5)
    4 -> listOf(1, 2, 4, 5)
    5 -> listOf(1, 2, 3, 4, 5)
    6 -> listOf(1, 2, 3, 4, 5, 6)
    else -> listOf(1, 2, 3, 4, 5, 6, 7)
}
