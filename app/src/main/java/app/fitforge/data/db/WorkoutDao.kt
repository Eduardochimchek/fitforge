package app.fitforge.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
    @Transaction
    @Query("SELECT * FROM workouts WHERE archived = 0 ORDER BY sort_order, id")
    fun observeAll(): Flow<List<WorkoutWithItems>>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    fun observe(id: Long): Flow<WorkoutWithItems?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun get(id: Long): WorkoutWithItems?

    @Query("SELECT DISTINCT exercise_id FROM workout_items")
    suspend fun usedExerciseIds(): List<String>

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM workouts")
    suspend fun maxSortOrder(): Int

    @Insert
    suspend fun insert(w: WorkoutEntity): Long

    @Update
    suspend fun update(w: WorkoutEntity)

    @Insert
    suspend fun insertItems(items: List<WorkoutItemEntity>)

    @Query("DELETE FROM workout_items WHERE workout_id = :workoutId")
    suspend fun deleteItems(workoutId: Long)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun delete(id: Long)

    @Transaction
    suspend fun save(w: WorkoutEntity, items: List<WorkoutItemEntity>): Long {
        val id = if (w.id == 0L) insert(w) else w.id.also { update(w) }
        deleteItems(id)
        insertItems(items.mapIndexed { i, it -> it.copy(id = 0, workoutId = id, position = i) })
        return id
    }
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(s: SessionEntity): Long

    @Update
    suspend fun update(s: SessionEntity)

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun get(id: Long): SessionEntity?

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observe(id: Long): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE status = 'em_andamento' ORDER BY started_at DESC LIMIT 1")
    suspend fun inProgress(): SessionEntity?

    @Query("UPDATE sessions SET plan_json = :plan WHERE id = :id")
    suspend fun updatePlan(id: Long, plan: String)

    @Query("UPDATE sessions SET state_json = :state WHERE id = :id")
    suspend fun updateState(id: Long, state: String)

    @Query("SELECT * FROM sessions WHERE status != 'em_andamento' ORDER BY started_at DESC")
    fun observeHistory(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM set_logs ORDER BY completed_at")
    fun observeAllSets(): Flow<List<SetLogEntity>>

    @Query(
        """
        SELECT s.* FROM set_logs s JOIN sessions se ON se.id = s.session_id
        WHERE s.exercise_id IN (:exerciseIds) AND se.status IN ('feito', 'parcial') AND se.id != :excludeSession
        """,
    )
    suspend fun setsForExercises(exerciseIds: List<String>, excludeSession: Long): List<SetLogEntity>

    @Query(
        """
        SELECT s.* FROM set_logs s JOIN sessions se ON se.id = s.session_id
        WHERE se.status IN ('feito', 'parcial') ORDER BY s.completed_at
        """,
    )
    fun observeValidSets(): Flow<List<SetLogEntity>>

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertSet(s: SetLogEntity): Long

    @Query("DELETE FROM set_logs WHERE session_id = :sessionId AND step_index = :stepIndex")
    suspend fun deleteStep(sessionId: Long, stepIndex: Int)

    @Query("SELECT * FROM set_logs WHERE session_id = :sessionId ORDER BY completed_at")
    suspend fun setsOf(sessionId: Long): List<SetLogEntity>

    @Query("SELECT * FROM set_logs WHERE session_id = :sessionId ORDER BY item_index, set_index")
    fun observeSetsOf(sessionId: Long): Flow<List<SetLogEntity>>

    @Query(
        """
        SELECT se.id FROM sessions se JOIN set_logs s ON s.session_id = se.id
        WHERE s.exercise_id = :exerciseId AND se.status IN ('feito', 'parcial') AND se.id != :excludeSession
        ORDER BY se.started_at DESC LIMIT 1
        """,
    )
    suspend fun lastSessionWith(exerciseId: String, excludeSession: Long): Long?

    @Query("SELECT * FROM set_logs WHERE session_id = :sessionId AND exercise_id = :exerciseId ORDER BY set_index")
    suspend fun setsOfExercise(sessionId: Long, exerciseId: String): List<SetLogEntity>

    @Query(
        """
        SELECT workout_id FROM sessions WHERE workout_id IS NOT NULL AND status IN ('feito', 'parcial', 'pulado')
        ORDER BY started_at DESC LIMIT 1
        """,
    )
    fun observeLastWorkoutId(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM sessions WHERE status IN ('feito', 'parcial') AND started_at >= :since")
    fun observeDoneSince(since: Long): Flow<Int>
}
