package app.fitforge.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "workouts")
@kotlinx.serialization.Serializable
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    val place: String = "casa",
    val mode: String = "normal",
    val rounds: Int = 3,
    @ColumnInfo(name = "work_sec") val workSec: Int = 40,
    @ColumnInfo(name = "rest_sec") val restSec: Int = 20,
    @ColumnInfo(name = "template_id") val templateId: String? = null,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    val archived: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "workout_items",
    foreignKeys = [ForeignKey(
        entity = WorkoutEntity::class,
        parentColumns = ["id"],
        childColumns = ["workout_id"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("workout_id")],
)
@kotlinx.serialization.Serializable
data class WorkoutItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "workout_id") val workoutId: Long,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val position: Int,
    val sets: Int = 3,
    val reps: Int? = 12,
    @ColumnInfo(name = "duration_sec") val durationSec: Int? = null,
    @ColumnInfo(name = "weight_kg") val weightKg: Double? = null,
    @ColumnInfo(name = "rest_sec") val restSec: Int = 60,
    @ColumnInfo(name = "group_key") val groupKey: Int? = null,
    val notes: String? = null,
)

data class WorkoutWithItems(
    @Embedded val workout: WorkoutEntity,
    @Relation(parentColumn = "id", entityColumn = "workout_id")
    val items: List<WorkoutItemEntity>,
)

@Entity(tableName = "sessions", indices = [Index("status"), Index("started_at")])
@kotlinx.serialization.Serializable
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "workout_id") val workoutId: Long? = null,
    @ColumnInfo(name = "workout_name") val workoutName: String,
    val status: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long? = null,
    @ColumnInfo(name = "duration_sec") val durationSec: Int = 0,
    @ColumnInfo(name = "skip_reason") val skipReason: String? = null,
    val notes: String? = null,
    @ColumnInfo(name = "plan_json") val planJson: String? = null,
    @ColumnInfo(name = "state_json") val stateJson: String? = null,
)

@Entity(
    tableName = "set_logs",
    foreignKeys = [ForeignKey(
        entity = SessionEntity::class,
        parentColumns = ["id"],
        childColumns = ["session_id"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("session_id"), Index("exercise_id")],
)
@kotlinx.serialization.Serializable
data class SetLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    @ColumnInfo(name = "exercise_name") val exerciseName: String,
    @ColumnInfo(name = "item_index") val itemIndex: Int,
    @ColumnInfo(name = "set_index") val setIndex: Int,
    @ColumnInfo(name = "step_index") val stepIndex: Int,
    val reps: Int? = null,
    @ColumnInfo(name = "weight_kg") val weightKg: Double? = null,
    @ColumnInfo(name = "duration_sec") val durationSec: Int? = null,
    @ColumnInfo(name = "completed_at") val completedAt: Long = System.currentTimeMillis(),
)
