package app.fitforge.data.repo

import app.fitforge.data.db.WorkoutDao
import app.fitforge.data.db.WorkoutEntity
import app.fitforge.data.db.WorkoutItemEntity
import app.fitforge.data.db.WorkoutWithItems
import app.fitforge.data.images.ExerciseImageStore
import app.fitforge.di.ApplicationScope
import app.fitforge.domain.model.PlanItem
import app.fitforge.domain.model.SessionPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkoutRepository @Inject constructor(
    private val dao: WorkoutDao,
    private val exercises: ExerciseRepository,
    private val images: ExerciseImageStore,
    private val templates: TemplateRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    val all: Flow<List<WorkoutWithItems>> = dao.observeAll()

    fun observe(id: Long): Flow<WorkoutWithItems?> = dao.observe(id)

    suspend fun get(id: Long): WorkoutWithItems? = dao.get(id)

    suspend fun save(workout: WorkoutEntity, items: List<WorkoutItemEntity>): Long {
        val w = if (workout.id == 0L) workout.copy(sortOrder = dao.maxSortOrder() + 1) else workout
        val id = dao.save(w.copy(updatedAt = System.currentTimeMillis()), items)
        prefetchImages(items.map { it.exerciseId })
        return id
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun duplicate(id: Long): Long? {
        val w = dao.get(id) ?: return null
        return save(w.workout.copy(id = 0, name = w.workout.name + " (cópia)"), w.items.sortedBy { it.position })
    }

    suspend fun addFromTemplate(templateId: String): List<Long> {
        val t = templates.get(templateId) ?: return emptyList()
        return t.treinos.map { tw ->
            save(
                WorkoutEntity(
                    name = tw.nome,
                    description = t.descricao,
                    place = t.local,
                    mode = tw.modo,
                    rounds = tw.voltas,
                    workSec = tw.trabalho,
                    restSec = tw.pausa,
                    templateId = t.id,
                ),
                tw.exercicios.mapIndexed { i, e ->
                    WorkoutItemEntity(
                        workoutId = 0,
                        exerciseId = e.id,
                        position = i,
                        sets = e.series,
                        reps = if (e.tempo != null) null else e.reps,
                        durationSec = e.tempo,
                        weightKg = e.carga,
                        restSec = e.descanso,
                        groupKey = e.grupo,
                    )
                },
            )
        }
    }

    fun prefetchImages(exerciseIds: Collection<String>) {
        scope.launch {
            val urls = exercises.getMany(exerciseIds.distinct()).flatMap { it.images }
            runCatching { images.download(urls) }
        }
    }

    fun prefetchAllUsed() {
        scope.launch { prefetchImages(dao.usedExerciseIds()) }
    }

    suspend fun planFor(id: Long): SessionPlan? {
        val w = dao.get(id) ?: return null
        val items = w.items.sortedBy { it.position }
        val names = exercises.getMany(items.map { it.exerciseId }).associate { it.id to it.name }
        return SessionPlan(
            workoutId = w.workout.id,
            name = w.workout.name,
            mode = w.workout.mode,
            rounds = w.workout.rounds,
            workSec = w.workout.workSec,
            restSec = w.workout.restSec,
            items = items.filter { it.exerciseId in names }.map {
                PlanItem(it.exerciseId, names.getValue(it.exerciseId), it.sets, it.reps, it.durationSec, it.weightKg, it.restSec, it.groupKey)
            },
            place = w.workout.place,
        )
    }
}
