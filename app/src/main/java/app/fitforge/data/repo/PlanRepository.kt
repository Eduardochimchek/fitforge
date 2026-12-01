package app.fitforge.data.repo

import app.fitforge.data.db.WorkoutDao
import app.fitforge.data.db.WorkoutEntity
import app.fitforge.data.db.WorkoutItemEntity
import app.fitforge.data.prefs.UserPrefsRepository
import app.fitforge.domain.plan.ExInfo
import app.fitforge.domain.plan.GeneratedPlan
import app.fitforge.domain.plan.PlanGenerator
import app.fitforge.domain.plan.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlanRepository @Inject constructor(
    private val exercises: ExerciseRepository,
    private val workouts: WorkoutRepository,
    private val workoutDao: WorkoutDao,
    private val prefs: UserPrefsRepository,
    private val reminders: javax.inject.Provider<app.fitforge.reminders.ReminderScheduler>,
) {
    val schedule: Flow<Map<Int, Long>> = prefs.schedule

    suspend fun generate(profile: UserProfile): GeneratedPlan {
        val catalog = exercises.all.first().associate {
            it.id to ExInfo(it.id, it.name, it.equipment.code, it.homeFriendly, it.level.code, it.timeBased)
        }
        val home = prefs.settings.first().homeEquipment
        return PlanGenerator.generate(profile, home, catalog)
    }

    suspend fun apply(plan: GeneratedPlan) {
        val old = workoutDao.observeAll().first().filter { it.workout.templateId == GENERATED }
        old.forEach { workouts.delete(it.workout.id) }
        val ids = plan.workouts.map { w ->
            workouts.save(
                WorkoutEntity(
                    name = w.name,
                    description = "Gerado pelo plano automático",
                    place = w.place,
                    mode = w.mode,
                    rounds = w.rounds,
                    workSec = w.workSec,
                    restSec = w.restSec,
                    templateId = GENERATED,
                ),
                w.items.mapIndexed { i, it ->
                    WorkoutItemEntity(
                        workoutId = 0,
                        exerciseId = it.exerciseId,
                        position = i,
                        sets = it.sets,
                        reps = it.reps,
                        durationSec = it.durationSec,
                        weightKg = it.weightKg,
                        restSec = it.restSec,
                        groupKey = it.groupKey,
                    )
                },
            )
        }
        prefs.setSchedule(plan.weekdays.zip(ids).toMap())
        prefs.setWeeklyGoal(plan.workouts.size)
        reminders.get().reschedule()
    }

    suspend fun setDay(weekday: Int, workoutId: Long?) {
        val cur = prefs.schedule.first().toMutableMap()
        if (workoutId == null) cur.remove(weekday) else cur[weekday] = workoutId
        prefs.setSchedule(cur)
        reminders.get().reschedule()
    }

    companion object {
        const val GENERATED = "plano_gerado"
    }
}
