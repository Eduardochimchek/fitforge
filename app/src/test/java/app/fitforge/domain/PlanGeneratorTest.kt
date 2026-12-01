package app.fitforge.domain

import app.fitforge.domain.plan.DayType
import app.fitforge.domain.plan.ExInfo
import app.fitforge.domain.plan.Experience
import app.fitforge.domain.plan.Goal
import app.fitforge.domain.plan.PlanGenerator
import app.fitforge.domain.plan.Sex
import app.fitforge.domain.plan.TrainPlace
import app.fitforge.domain.plan.UserProfile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlanGeneratorTest {
    private val catalog: Map<String, ExInfo> by lazy {
        val f = listOf("src/main/assets/exercises.json", "app/src/main/assets/exercises.json").map(::File).first { it.exists() }
        Json.parseToJsonElement(f.readText()).jsonObject["exercicios"]!!.jsonArray.associate {
            val o = it.jsonObject
            val id = o["id"]!!.jsonPrimitive.content
            id to ExInfo(
                id = id,
                name = o["nome"]!!.jsonPrimitive.content,
                equipment = o["equipamento"]!!.jsonPrimitive.content,
                homeFriendly = o["casa"]!!.jsonPrimitive.boolean,
                level = o["nivel"]!!.jsonPrimitive.content,
                timeBased = o["porTempo"]!!.jsonPrimitive.boolean,
            )
        }
    }

    private fun profile(goal: Goal, days: Int, place: TrainPlace, exp: Experience = Experience.INICIANTE, minutes: Int = 45) =
        UserProfile(90.0, 178, 35, Sex.MASCULINO, goal, exp, place, days, minutes)

    @Test
    fun geraUmTreinoPorDiaEmTodasAsCombinacoes() {
        for (goal in Goal.entries) for (place in TrainPlace.entries) for (days in 1..7) for (exp in Experience.entries) {
            val plan = PlanGenerator.generate(profile(goal, days, place, exp), setOf("nenhum"), catalog)
            assertEquals("$goal $place $days", days, plan.workouts.size)
            assertEquals(days, plan.weekdays.size)
            plan.workouts.forEach { w ->
                assertTrue("treino vazio: $goal $place $days ${w.name}", w.items.size >= 4)
                assertTrue("exercício repetido em ${w.name}", w.items.map { it.exerciseId }.toSet().size == w.items.size)
                w.items.forEach { assertTrue("${it.exerciseId} não existe", it.exerciseId in catalog) }
            }
        }
    }

    @Test
    fun emCasaSoUsaOQueTem() {
        val home = setOf("nenhum", "halteres")
        for (goal in Goal.entries) for (days in 1..6) {
            val plan = PlanGenerator.generate(profile(goal, days, TrainPlace.CASA), home, catalog)
            plan.workouts.flatMap { it.items }.forEach {
                val ex = catalog.getValue(it.exerciseId)
                assertTrue("${ex.id} (${ex.equipment}) em casa", ex.homeFriendly && (ex.equipment in home || ex.equipment in PlanGenerator.FREE_EQUIPMENT))
            }
        }
    }

    @Test
    fun respeitaOTempoDisponivelNosTreinosDeForca() {
        for (minutes in listOf(30, 45, 60)) {
            val plan = PlanGenerator.generate(profile(Goal.MASSA, 4, TrainPlace.ACADEMIA, Experience.INTERMEDIARIO, minutes), setOf("nenhum"), catalog)
            plan.workouts.filter { it.type != DayType.HIIT }.forEach {
                assertTrue("${it.name} com ${it.minutes} min para $minutes", it.minutes <= minutes * 1.35 || it.items.size <= 4)
            }
        }
    }

    @Test
    fun emagrecer3DiasTemHiitNoMeio() {
        val plan = PlanGenerator.generate(profile(Goal.EMAGRECER, 3, TrainPlace.AMBOS), setOf("nenhum"), catalog)
        assertEquals(listOf(DayType.FULL_A, DayType.HIIT, DayType.FULL_B), plan.workouts.map { it.type })
        assertEquals("casa", plan.workouts[1].place)
        assertEquals("academia", plan.workouts[0].place)
        assertEquals(listOf(1, 3, 5), plan.weekdays)
    }

    @Test
    fun usaOsDiasEscolhidosQuandoBatemComAQuantidade() {
        val p = profile(Goal.MASSA, 3, TrainPlace.ACADEMIA).copy(weekdays = listOf(6, 2, 4))
        assertEquals(listOf(2, 4, 6), PlanGenerator.generate(p, setOf("nenhum"), catalog).weekdays)
    }

    @Test
    fun calculaImcEGasto() {
        val p = profile(Goal.EMAGRECER, 3, TrainPlace.AMBOS)
        assertEquals(28.4, p.bmi!!, 0.05)
        assertEquals(1843, p.bmr)
        assertEquals(2534, p.tdee)
        assertEquals(2034, p.suggestedKcal)
    }
}
