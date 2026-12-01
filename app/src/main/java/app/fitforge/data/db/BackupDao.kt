package app.fitforge.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface BackupDao {
    @Query("SELECT * FROM exercises WHERE custom = 1")
    suspend fun customExercises(): List<ExerciseEntity>

    @Query("SELECT id FROM exercises WHERE favorite = 1 AND custom = 0")
    suspend fun favoriteIds(): List<String>

    @Query("SELECT * FROM workouts")
    suspend fun workouts(): List<WorkoutEntity>

    @Query("SELECT * FROM workout_items")
    suspend fun workoutItems(): List<WorkoutItemEntity>

    @Query("SELECT * FROM sessions WHERE status != 'em_andamento'")
    suspend fun sessions(): List<SessionEntity>

    @Query("SELECT s.* FROM set_logs s JOIN sessions se ON se.id = s.session_id WHERE se.status != 'em_andamento'")
    suspend fun setLogs(): List<SetLogEntity>

    @Query("SELECT * FROM body_entries")
    suspend fun bodyEntries(): List<BodyEntryEntity>

    @Query("DELETE FROM workouts")
    suspend fun clearWorkouts()

    @Query("DELETE FROM sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM body_entries")
    suspend fun clearBody()

    @Query("DELETE FROM exercises WHERE custom = 1")
    suspend fun clearCustom()

    @Query("UPDATE exercises SET favorite = 0")
    suspend fun clearFavorites()

    @Query("UPDATE exercises SET favorite = 1 WHERE id IN (:ids)")
    suspend fun setFavorites(ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(e: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkouts(w: List<WorkoutEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(i: List<WorkoutItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(s: List<SessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(s: List<SetLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBody(b: List<BodyEntryEntity>)

    @Transaction
    suspend fun replaceAll(
        custom: List<ExerciseEntity>,
        favorites: List<String>,
        workouts: List<WorkoutEntity>,
        items: List<WorkoutItemEntity>,
        sessions: List<SessionEntity>,
        sets: List<SetLogEntity>,
        body: List<BodyEntryEntity>,
    ) {
        clearSessions()
        clearWorkouts()
        clearBody()
        clearCustom()
        clearFavorites()
        insertExercises(custom)
        favorites.chunked(500).forEach { setFavorites(it) }
        insertWorkouts(workouts)
        insertItems(items)
        insertSessions(sessions)
        insertSets(sets)
        insertBody(body)
    }
}
