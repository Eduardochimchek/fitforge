package app.fitforge.domain

import app.fitforge.domain.model.Category
import app.fitforge.domain.model.Equipment
import app.fitforge.domain.model.Exercise
import app.fitforge.domain.model.Level
import app.fitforge.domain.model.fromCode
import app.fitforge.domain.plan.Alternatives
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AlternativesTest {
    private val all: List<Exercise> by lazy {
        val f = listOf("src/main/assets/exercises.json", "app/src/main/assets/exercises.json").map(::File).first { it.exists() }
        Json.parseToJsonElement(f.readText()).jsonObject["exercicios"]!!.jsonArray.map {
            val o = it.jsonObject
            fun s(k: String) = o[k]!!.jsonPrimitive.content
            fun l(k: String) = o[k]!!.jsonArray.map { e -> e.jsonPrimitive.content }
            Exercise(
                id = s("id"), name = s("nome"), nameEn = s("nomeEn"),
                category = fromCode(s("categoria"), Category.MUSCULACAO),
                level = fromCode(s("nivel"), Level.INICIANTE),
                equipment = fromCode(s("equipamento"), Equipment.OUTRO),
                primaryMuscles = l("principais"), secondaryMuscles = l("secundarios"),
                homeFriendly = o["casa"]!!.jsonPrimitive.boolean, timeBased = o["porTempo"]!!.jsonPrimitive.boolean,
                instructions = emptyList(), images = l("imagens"), tip = null,
                translated = o["traduzido"]!!.jsonPrimitive.boolean, custom = false, videoUrl = null, favorite = false,
            )
        }
    }
    private fun ex(id: String) = all.first { it.id == id }

    @Test
    fun trocasSemEquipamentoDosHalteres() {
        assertEquals("Bodyweight_Squat", Alternatives.withoutEquipment(ex("Goblet_Squat"), all)?.id)
        assertEquals("x_flexao_pike", Alternatives.withoutEquipment(ex("Dumbbell_Shoulder_Press"), all)?.id)
        val row = Alternatives.withoutEquipment(ex("One-Arm_Dumbbell_Row"), all)
        assertNotNull(row)
        assertFalse(Alternatives.needsEquipment(row!!))
    }

    @Test
    fun toda_troca_sem_equipamento_e_realmente_sem_equipamento() {
        listOf("Goblet_Squat", "Stiff-Legged_Dumbbell_Deadlift", "Dumbbell_Lunges", "Dumbbell_Bench_Press", "Leg_Press", "Barbell_Squat").forEach { id ->
            val alt = Alternatives.withoutEquipment(ex(id), all)
            assertNotNull(id, alt)
            assertTrue("$id -> ${alt!!.id} (${alt.equipment})", !Alternatives.needsEquipment(alt))
        }
    }

    @Test
    fun alternativasComecamPeloMesmoMovimento() {
        val alts = Alternatives.forExercise(ex("Barbell_Bench_Press_-_Medium_Grip"), all).take(6).map { it.id }
        assertTrue(alts.toString(), "Dumbbell_Bench_Press" in alts && "Pushups" in alts)
    }
}
