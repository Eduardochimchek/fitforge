package app.fitforge.data.repo

import app.fitforge.data.db.SessionDao
import app.fitforge.data.db.SessionEntity
import app.fitforge.data.db.SetLogEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

object SessionStatus {
    const val EM_ANDAMENTO = "em_andamento"
    const val FEITO = "feito"
    const val PARCIAL = "parcial"
    const val PULADO = "pulado"
}

@Singleton
class SessionRepository @Inject constructor(private val dao: SessionDao) {
    val history: Flow<List<SessionEntity>> = dao.observeHistory()
    val allSets: Flow<List<SetLogEntity>> = dao.observeAllSets()

    fun observe(id: Long) = dao.observe(id)
    fun observeSets(id: Long) = dao.observeSetsOf(id)
    fun observeLastWorkoutId() = dao.observeLastWorkoutId()
    fun observeDoneSince(since: Long) = dao.observeDoneSince(since)

    suspend fun get(id: Long) = dao.get(id)
    suspend fun update(s: SessionEntity) = dao.update(s)
    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun skip(workoutId: Long?, workoutName: String, reason: String?) {
        val now = System.currentTimeMillis()
        dao.insert(
            SessionEntity(
                workoutId = workoutId,
                workoutName = workoutName,
                status = SessionStatus.PULADO,
                startedAt = now,
                endedAt = now,
                skipReason = reason?.takeIf { it.isNotBlank() },
            ),
        )
    }

    suspend fun setsForExercises(ids: List<String>, excludeSession: Long) = dao.setsForExercises(ids, excludeSession)

    suspend fun previousSets(exerciseId: String, excludeSession: Long): List<SetLogEntity> {
        val sid = dao.lastSessionWith(exerciseId, excludeSession) ?: return emptyList()
        return dao.setsOfExercise(sid, exerciseId)
    }
}
