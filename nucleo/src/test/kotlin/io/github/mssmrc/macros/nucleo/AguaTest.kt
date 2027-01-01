package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.agua.LembreteAgua
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZonedDateTime

class AguaTest {
    private val ajuste = AjusteAgua(250, 2000, lembrete = true)
    private fun atrasado(ml: Int, hora: String, a: AjusteAgua = ajuste) = LembreteAgua.atrasado(ml, a, LocalTime.parse(hora))

    @Test fun `so avisa quem esta atras`() {
        assertEquals(1000, LembreteAgua.esperadoMl(2000, LocalTime.of(15, 0)))
        assertTrue(atrasado(0, "10:00")); assertFalse(atrasado(250, "10:00"))
        assertTrue(atrasado(250, "13:05")); assertFalse(atrasado(750, "13:05"))
        assertFalse(atrasado(2000, "19:00")); assertTrue(atrasado(1000, "19:00"))
        assertFalse(atrasado(0, "23:30")); assertFalse(atrasado(0, "06:00"))
        assertFalse(atrasado(0, "19:00", ajuste.copy(lembrete = false)))
        // Garrafa grande como copo nao cala o lembrete.
        assertTrue(atrasado(0, "13:00", ajuste.copy(copoMl = 1500)))
    }

    @Test fun `proximo horario`() {
        fun de(h: String) = LembreteAgua.proximo(ZonedDateTime.parse("2027-01-01T$h:00-03:00[America/Sao_Paulo]")).toLocalDateTime().toString()
        assertEquals(listOf("2027-01-01T10:00", "2027-01-01T13:00", "2027-01-02T10:00"), listOf("07:30", "10:00", "19:00").map(::de))
    }
}
