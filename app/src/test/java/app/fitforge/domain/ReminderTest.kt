package app.fitforge.domain

import app.fitforge.reminders.nextReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class ReminderTest {
    private val tuesdayMorning = LocalDateTime.of(2026, 12, 1, 9, 0)

    @Test
    fun mesmoDiaSeAindaNaoPassouOHorario() {
        assertEquals(LocalDateTime.of(2026, 12, 1, 18, 0), nextReminder(tuesdayMorning, 18 * 60, setOf(2, 4)))
    }

    @Test
    fun pulaParaOProximoDiaEscolhido() {
        val evening = tuesdayMorning.withHour(19)
        assertEquals(LocalDateTime.of(2026, 12, 3, 18, 0), nextReminder(evening, 18 * 60, setOf(2, 4)))
    }

    @Test
    fun voltaParaASemanaSeguinte() {
        val evening = tuesdayMorning.withHour(19)
        assertEquals(LocalDateTime.of(2026, 12, 8, 18, 0), nextReminder(evening, 18 * 60, setOf(2)))
    }

    @Test
    fun semDiasNaoAgenda() {
        assertNull(nextReminder(tuesdayMorning, 18 * 60, emptySet()))
    }
}
