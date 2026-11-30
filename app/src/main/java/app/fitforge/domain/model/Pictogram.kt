package app.fitforge.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Pictogram(
    val frames: List<List<List<Float>>>,
    val props: List<List<Float>> = emptyList(),
    val scale: Float = 1f,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun parse(s: String?): Pictogram? = s?.let { runCatching { json.decodeFromString<Pictogram>(it) }.getOrNull() }
    }
}
