package app.fitforge.data.backup

import android.content.Context
import android.net.Uri
import android.util.Base64
import app.fitforge.BuildConfig
import app.fitforge.data.db.BackupDao
import app.fitforge.data.db.BodyEntryEntity
import app.fitforge.data.db.ExerciseEntity
import app.fitforge.data.db.SessionEntity
import app.fitforge.data.db.SetLogEntity
import app.fitforge.data.db.WorkoutEntity
import app.fitforge.data.db.WorkoutItemEntity
import app.fitforge.data.prefs.PrefValue
import app.fitforge.data.prefs.UserPrefsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupFile(
    val app: String = "FitForge",
    val formato: Int = 1,
    val versaoApp: String,
    val exportadoEm: Long,
    val preferencias: List<PrefValue> = emptyList(),
    val favoritos: List<String> = emptyList(),
    val exerciciosProprios: List<ExerciseEntity> = emptyList(),
    val imagens: Map<String, String> = emptyMap(),
    val treinos: List<WorkoutEntity> = emptyList(),
    val itensDeTreino: List<WorkoutItemEntity> = emptyList(),
    val sessoes: List<SessionEntity> = emptyList(),
    val series: List<SetLogEntity> = emptyList(),
    val corpo: List<BodyEntryEntity> = emptyList(),
)

data class BackupSummary(
    val exportedAt: Long,
    val appVersion: String,
    val sessions: Int,
    val sets: Int,
    val workouts: Int,
    val customExercises: Int,
    val bodyEntries: Int,
    val favorites: Int,
)

fun BackupFile.summary() = BackupSummary(
    exportedAt = exportadoEm,
    appVersion = versaoApp,
    sessions = sessoes.size,
    sets = series.size,
    workouts = treinos.size,
    customExercises = exerciciosProprios.size,
    bodyEntries = corpo.size,
    favorites = favoritos.size,
)

class BackupException(message: String) : Exception(message)

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: BackupDao,
    private val prefs: UserPrefsRepository,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        prettyPrintIndent = " "
    }

    suspend fun build(): BackupFile = withContext(Dispatchers.IO) {
        val custom = dao.customExercises()
        val images = custom.flatMap { it.images }.filter { it.startsWith("file:") }.distinct().mapNotNull { uri ->
            val f = File(Uri.parse(uri).path ?: return@mapNotNull null)
            if (f.exists()) f.name to Base64.encodeToString(f.readBytes(), Base64.NO_WRAP) else null
        }.toMap()
        BackupFile(
            versaoApp = BuildConfig.VERSION_NAME,
            exportadoEm = System.currentTimeMillis(),
            preferencias = prefs.exportAll(),
            favoritos = dao.favoriteIds(),
            exerciciosProprios = custom,
            imagens = images,
            treinos = dao.workouts(),
            itensDeTreino = dao.workoutItems(),
            sessoes = dao.sessions(),
            series = dao.setLogs(),
            corpo = dao.bodyEntries(),
        )
    }

    suspend fun export(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val data = build()
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(json.encodeToString(data).toByteArray(Charsets.UTF_8))
        } ?: throw BackupException("Não consegui gravar o arquivo.")
        data.summary()
    }

    suspend fun read(uri: Uri): BackupFile = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw BackupException("Não consegui abrir o arquivo.")
        val file = runCatching { json.decodeFromString<BackupFile>(text) }
            .getOrElse { throw BackupException("Esse arquivo não é um backup do FitForge.") }
        if (file.app != "FitForge") throw BackupException("Esse arquivo não é um backup do FitForge.")
        if (file.formato > 1) throw BackupException("Backup de uma versão mais nova do app. Atualize o FitForge primeiro.")
        file
    }

    suspend fun restore(file: BackupFile) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "custom-images").apply { mkdirs() }
        file.imagens.forEach { (name, data) ->
            File(dir, File(name).name).writeBytes(Base64.decode(data, Base64.NO_WRAP))
        }
        val custom = file.exerciciosProprios.map { e ->
            e.copy(images = e.images.map { uri ->
                if (uri.startsWith("file:")) Uri.fromFile(File(dir, File(Uri.parse(uri).path ?: uri).name)).toString() else uri
            })
        }
        dao.replaceAll(
            custom = custom,
            favorites = file.favoritos,
            workouts = file.treinos,
            items = file.itensDeTreino,
            sessions = file.sessoes.filter { it.status != "em_andamento" },
            sets = file.series,
            body = file.corpo,
        )
        prefs.importAll(file.preferencias)
    }
}
