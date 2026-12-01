package app.fitforge.data.repo

import app.fitforge.data.db.BodyDao
import app.fitforge.data.db.BodyEntryEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BodyRepository @Inject constructor(private val dao: BodyDao) {
    val all: Flow<List<BodyEntryEntity>> = dao.observeAll()

    suspend fun get(day: LocalDate): BodyEntryEntity? = dao.get(day.toEpochDay())

    suspend fun save(entry: BodyEntryEntity) {
        val existing = dao.get(entry.epochDay)
        dao.upsert(entry.copy(id = existing?.id ?: 0))
    }

    suspend fun delete(id: Long) = dao.delete(id)
}
