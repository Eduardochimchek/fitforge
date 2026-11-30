package app.fitforge.domain

import app.fitforge.domain.model.PlanItem
import app.fitforge.domain.model.SessionPlan
import app.fitforge.domain.model.StepBuilder
import app.fitforge.domain.model.StepKind
import org.junit.Assert.assertEquals
import org.junit.Test

class StepBuilderTest {
    private fun item(id: String, sets: Int = 3, rest: Int = 60, group: Int? = null, sec: Int? = null) =
        PlanItem(id, id, sets, if (sec == null) 10 else null, sec, null, rest, group)

    private fun plan(mode: String, vararg items: PlanItem, rounds: Int = 3, work: Int = 40, rest: Int = 20) =
        SessionPlan(null, "t", mode, rounds, work, rest, items.toList())

    @Test
    fun normalFazSeriesEmSequenciaComDescanso() {
        val steps = StepBuilder.build(plan("normal", item("a", sets = 2), item("b", sets = 1)))
        assertEquals(listOf("a0", "a1", "b0"), steps.map { "${it.itemIndex.let { i -> "ab"[i] }}${it.setIndex}" })
        assertEquals(listOf(60, 60, 60), steps.map { it.restAfterSec })
    }

    @Test
    fun biSetAlternaEDescansaSoNoFimDaRodada() {
        val steps = StepBuilder.build(plan("normal", item("a", group = 1, rest = 0), item("b", group = 1, rest = 90), item("c", sets = 1)))
        assertEquals(listOf(0, 1, 0, 1, 0, 1, 2), steps.map { it.itemIndex })
        assertEquals(listOf(0, 90, 0, 90, 0, 90, 60), steps.map { it.restAfterSec })
    }

    @Test
    fun biSetComSeriesDiferentesNaoInventaSerie() {
        val steps = StepBuilder.build(plan("normal", item("a", sets = 3, group = 1), item("b", sets = 2, group = 1, rest = 45)))
        assertEquals(listOf(0, 1, 0, 1, 0), steps.map { it.itemIndex })
        assertEquals(45, steps[1].restAfterSec)
        assertEquals(60, steps.last().restAfterSec)
    }

    @Test
    fun circuitoUsaPausaEntreVoltasNoUltimoExercicio() {
        val steps = StepBuilder.build(plan("circuito", item("a", rest = 15), item("b", rest = 15), rounds = 2, rest = 90))
        assertEquals(4, steps.size)
        assertEquals(listOf(15, 90, 15, 90), steps.map { it.restAfterSec })
        assertEquals(listOf(0, 0, 1, 1), steps.map { it.round })
    }

    @Test
    fun tabataTemPreparoEsforcoEPausaSemPausaNoFinal() {
        val steps = StepBuilder.build(plan("tabata", item("a"), item("b"), rounds = 2, work = 40, rest = 20))
        assertEquals(StepKind.PREP, steps.first().kind)
        assertEquals(4, steps.count { it.kind == StepKind.WORK })
        assertEquals(3, steps.count { it.kind == StepKind.REST })
        assertEquals(StepKind.WORK, steps.last().kind)
        val sec = steps.sumOf { it.durationSec ?: 0 }
        assertEquals(StepBuilder.PREP_SEC + 4 * 40 + 3 * 20, sec)
    }

    @Test
    fun emomTemUmIntervaloPorExercicioPorVolta() {
        val steps = StepBuilder.build(plan("emom", item("a"), item("b"), item("c"), rounds = 4, work = 60))
        assertEquals(12, steps.count { it.kind == StepKind.WORK })
        assertEquals(0, steps.count { it.kind == StepKind.REST })
    }

    @Test
    fun indicesSaoSequenciais() {
        val steps = StepBuilder.build(plan("normal", item("a", group = 1), item("b", group = 1), item("c")))
        assertEquals(steps.indices.toList(), steps.map { it.index })
    }
}
