package app.fitforge.domain

import app.fitforge.domain.stats.DayStatus
import app.fitforge.domain.stats.RecordKind
import app.fitforge.domain.stats.SessionData
import app.fitforge.domain.stats.SetData
import app.fitforge.domain.stats.Stats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StatsTest {
    private val monday = LocalDate.of(2026, 11, 30)

    private fun at(d: LocalDate, hour: Int = 18) = d.atTime(hour, 0).atZone(Stats.zone).toInstant().toEpochMilli()
    private fun s(id: Long, d: LocalDate, status: String = "feito") = SessionData(id, status, at(d))
    private fun set(session: Long, reps: Int?, kg: Double?, sec: Int? = null, d: LocalDate = monday) =
        SetData(session, "ex", reps, kg, sec, at(d))

    @Test
    fun streakContaSemanasSeguidasQueBateramAMeta() {
        val sessions = listOf(
            s(1, monday.minusWeeks(2)), s(2, monday.minusWeeks(2).plusDays(2)), s(3, monday.minusWeeks(2).plusDays(4)),
            s(4, monday.minusWeeks(1)), s(5, monday.minusWeeks(1).plusDays(1)), s(6, monday.minusWeeks(1).plusDays(3)),
            s(7, monday),
        )
        val st = Stats.streak(sessions, goal = 3, today = monday.plusDays(1))
        assertEquals(2, st.weeks)
        assertEquals(1, st.thisWeek)
    }

    @Test
    fun semanaAtualEntraQuandoJaBateuAMeta() {
        val sessions = listOf(s(1, monday), s(2, monday.plusDays(1)), s(3, monday.plusDays(2)))
        assertEquals(1, Stats.streak(sessions, 3, monday.plusDays(3)).weeks)
    }

    @Test
    fun semanaQueNaoBateuQuebraASequencia() {
        val sessions = listOf(
            s(1, monday.minusWeeks(2)), s(2, monday.minusWeeks(2).plusDays(1)),
            s(3, monday.minusWeeks(1)),
        )
        val st = Stats.streak(sessions, 2, monday)
        assertEquals(0, st.weeks)
        assertEquals(1, st.best)
    }

    @Test
    fun puladoNaoContaParaMetaEDoisTreinosNoMesmoDiaContamUm() {
        val sessions = listOf(s(1, monday, "pulado"), s(2, monday.plusDays(1)), s(3, monday.plusDays(1)))
        assertEquals(1, Stats.weeklyCounts(sessions)[monday])
    }

    @Test
    fun statusDoDiaPrefereFeito() {
        val m = Stats.dayStatuses(listOf(s(1, monday, "pulado"), s(2, monday, "parcial"), s(3, monday, "feito")))
        assertEquals(DayStatus.FEITO, m[monday])
    }

    @Test
    fun recordeDeCargaEForca() {
        val pr = Stats.record(listOf(set(1, 10, 40.0), set(1, 8, 45.0), set(2, 12, 40.0)))
        assertEquals(45.0, pr.maxWeight!!, 0.0)
        assertEquals(RecordKind.CARGA, Stats.beats(pr, 6, 47.5, null)!!.kind)
        assertEquals(RecordKind.FORCA, Stats.beats(pr, 12, 45.0, null)!!.kind)
        assertNull(Stats.beats(pr, 8, 45.0, null))
    }

    @Test
    fun recordeDePesoCorporalETempo() {
        val pr = Stats.record(listOf(set(1, 12, null), set(1, 15, null), set(2, null, null, 45)))
        assertEquals(RecordKind.REPS, Stats.beats(pr, 16, null, null)!!.kind)
        assertNull(Stats.beats(pr, 15, null, null))
        assertEquals(RecordKind.TEMPO, Stats.beats(pr, null, null, 50)!!.kind)
    }

    @Test
    fun semHistoricoNaoHaRecorde() {
        assertNull(Stats.beats(Stats.record(emptyList()), 10, 50.0, null))
    }

    @Test
    fun progressaoUsaMaiorCargaPorSessao() {
        val (label, pts) = Stats.progression(listOf(set(1, 10, 40.0), set(1, 8, 42.5), set(2, 10, 45.0, d = monday.plusDays(2))))
        assertEquals("Carga máxima (kg)", label)
        assertEquals(listOf(42.5, 45.0), pts.map { it.value })
    }

    @Test
    fun mediaMovelUsaSoOsUltimos7Dias() {
        val pts = listOf(
            monday to 90.0,
            monday.plusDays(1) to 92.0,
            monday.plusDays(6) to 88.0,
            monday.plusDays(7) to 86.0,
        )
        val ma = Stats.movingAverage(pts)
        assertEquals(90.0, ma[0], 0.001)
        assertEquals(91.0, ma[1], 0.001)
        assertEquals(90.0, ma[2], 0.001)
        assertEquals((92.0 + 88.0 + 86.0) / 3, ma[3], 0.001)
    }

    @Test
    fun mediaMovelComRegistrosEspacadosViraOProprioValor() {
        val pts = listOf(monday to 90.0, monday.plusDays(10) to 89.0)
        assertEquals(listOf(90.0, 89.0), Stats.movingAverage(pts))
    }

    @Test
    fun mudarAMetaNaoApagaSemanasPassadas() {
        val sessions = listOf(
            s(1, monday.minusWeeks(2)), s(2, monday.minusWeeks(2).plusDays(2)), s(3, monday.minusWeeks(2).plusDays(4)),
            s(4, monday.minusWeeks(1)), s(5, monday.minusWeeks(1).plusDays(2)), s(6, monday.minusWeeks(1).plusDays(4)),
        )
        val hist = mapOf(0L to 3, monday.toEpochDay() to 4)
        assertEquals(2, Stats.streak(sessions, goal = 4, today = monday.plusDays(1), history = hist).weeks)
        assertEquals(0, Stats.streak(sessions, goal = 4, today = monday.plusDays(1)).weeks)
    }
}
