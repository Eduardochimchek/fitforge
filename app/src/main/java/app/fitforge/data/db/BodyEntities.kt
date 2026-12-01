package app.fitforge.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "body_entries", indices = [Index(value = ["epoch_day"], unique = true)])
@kotlinx.serialization.Serializable
data class BodyEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "weight_kg") val weightKg: Double? = null,
    @ColumnInfo(name = "waist_cm") val waistCm: Double? = null,
    @ColumnInfo(name = "hip_cm") val hipCm: Double? = null,
    @ColumnInfo(name = "chest_cm") val chestCm: Double? = null,
    @ColumnInfo(name = "arm_cm") val armCm: Double? = null,
    @ColumnInfo(name = "thigh_cm") val thighCm: Double? = null,
    val note: String? = null,
)

@Dao
interface BodyDao {
    @Query("SELECT * FROM body_entries ORDER BY epoch_day")
    fun observeAll(): Flow<List<BodyEntryEntity>>

    @Query("SELECT * FROM body_entries WHERE epoch_day = :day")
    suspend fun get(day: Long): BodyEntryEntity?

    @Upsert
    suspend fun upsert(e: BodyEntryEntity)

    @Query("DELETE FROM body_entries WHERE id = :id")
    suspend fun delete(id: Long)
}
