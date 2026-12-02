package app.fitforge.data.repo

import android.content.Context
import app.fitforge.domain.model.PlanItem
import app.fitforge.domain.model.SessionPlan
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class TemplateExercise(
    val id: String,
    val series: Int = 3,
    val reps: Int? = null,
    val tempo: Int? = null,
    val carga: Double? = null,
    val descanso: Int = 60,
    val grupo: Int? = null,
)

@Serializable
data class TemplateWorkout(
    val nome: String,
    val modo: String = "normal",
    val voltas: Int = 3,
    val trabalho: Int = 40,
    val pausa: Int = 20,
    val exercicios: List<TemplateExercise>,
)

@Serializable
data class WorkoutTemplate(
    val id: String,
    val nome: String,
    val descricao: String,
    val local: String,
    val grupo: String,
    val nivel: String,
    val icone: String = "gym",
    val destaque: Boolean = false,
    val treinos: List<TemplateWorkout>,
)

@Singleton
class TemplateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
    private val exercises: ExerciseRepository,
) {
    @Volatile private var cache: List<WorkoutTemplate>? = null

    suspend fun all(): List<WorkoutTemplate> = cache ?: withContext(Dispatchers.IO) {
        val text = context.assets.open("templates.json").bufferedReader().use { it.readText() }
        json.decodeFromString<List<WorkoutTemplate>>(text).also { cache = it }
    }

    suspend fun get(id: String): WorkoutTemplate? = all().firstOrNull { it.id == id }

    suspend fun planFor(template: WorkoutTemplate, workoutIndex: Int): SessionPlan {
        val w = template.treinos[workoutIndex]
        val names = exercises.getMany(w.exercicios.map { it.id }).associate { it.id to it.name }
        return SessionPlan(
            workoutId = null,
            name = w.nome,
            mode = w.modo,
            rounds = w.voltas,
            workSec = w.trabalho,
            restSec = w.pausa,
            items = w.exercicios.map { e ->
                PlanItem(
                    exerciseId = e.id,
                    name = names[e.id] ?: e.id,
                    sets = e.series,
                    reps = if (e.tempo != null) null else e.reps,
                    durationSec = e.tempo,
                    weightKg = e.carga,
                    restSec = e.descanso,
                    groupKey = e.grupo,
                )
            },
            place = template.local,
        )
    }
}
