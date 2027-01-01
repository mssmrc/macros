package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.diario.Ideia
import io.github.mssmrc.macros.nucleo.diario.IdeiasDoDia
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.Restante
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.peso.Frequencia
import io.github.mssmrc.macros.nucleo.peso.LembretePeso
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.relatorio.ResumoSemana
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Lembrete de pesagem, resumo da semana e ideias para o que ainda cabe. */
class SemanaTest {
    private val metas = Metas(2000, 130, 200, 70)

    private fun proximo(l: LembretePeso, dia: String, hora: Int = 12) =
        l.proximo(ZonedDateTime.of(LocalDate.parse(dia).atTime(hora, 0), ZoneId.of("America/Sao_Paulo"))).toLocalDateTime().toString()

    @Test fun `lembrete semanal, quinzenal e mensal`() {
        val sexta = LembretePeso(Frequencia.SEMANAL, diaSemana = 5)
        assertEquals("2027-01-08T07:00", proximo(sexta, "2027-01-01"))
        assertEquals("2027-01-01T07:00", proximo(sexta, "2027-01-01", 6))

        val quinzena = LembretePeso(Frequencia.QUINZENAL, diaSemana = 1, inicio = LocalDate.of(2027, 1, 1))
        assertEquals("2027-01-04T07:00", proximo(quinzena, "2027-01-01"))
        assertEquals("2027-01-18T07:00", proximo(quinzena, "2027-01-04"))
        assertEquals("2027-01-18T07:00", proximo(quinzena, "2027-01-11"))

        val fimDoMes = LembretePeso(Frequencia.MENSAL, diaMes = 31, horario = "08:30")
        assertEquals("2027-01-31T08:30", proximo(fimDoMes, "2027-01-01"))
        assertEquals("2027-02-28T08:30", proximo(fimDoMes, "2027-01-31"))
        assertEquals("2027-03-31T08:30", proximo(fimDoMes, "2027-02-28"))
    }

    @Test fun `resumo da semana passada`() {
        val inicio = ResumoSemana.inicioDaSemanaPassada(LocalDate.of(2027, 1, 4))
        assertEquals(LocalDate.of(2026, 12, 28), inicio)
        assertEquals(inicio, ResumoSemana.inicioDaSemanaPassada(LocalDate.of(2027, 1, 10)))

        // O quarto dia, com 300 kcal, e registro pela metade e fica fora da media.
        val kcal = mapOf(inicio to 2000.0, inicio.plusDays(1) to 2200.0, inicio.plusDays(2) to 1900.0, inicio.plusDays(3) to 300.0)
        val proteina = kcal.mapValues { 120.0 }
        val pesagens = listOf(Pesagem(inicio.minusDays(20), 82.0), Pesagem(inicio.plusDays(5), 80.0))
        val r = ResumoSemana.calcular(inicio, metas, kcal, proteina, mapOf(inicio to 100), mapOf(inicio to 1500, inicio.plusDays(1) to 2500), pesagens)!!
        assertEquals(listOf(3, 2000, 120, 2000), listOf(r.diasCompletos, r.kcal, r.proteina, r.aguaMl))
        assertTrue(r.peso!!.kg < -1.5)

        assertNull(ResumoSemana.calcular(inicio, metas, kcal - inicio, proteina, emptyMap(), emptyMap(), pesagens))
        val semExtras = ResumoSemana.calcular(inicio, metas, kcal, proteina, emptyMap(), emptyMap(), pesagens.take(1))!!
        assertNull(semExtras.aguaMl); assertNull(semExtras.peso)
    }

    private fun comida(nome: String, kcal: Double, p: Double, c: Double, g: Double, alcool: Double = 0.0) =
        Ideia(nome, listOf(ItemComida(nome, nome, Nutrientes(kcal, p, c, g, alcool = alcool), false, Porcao(100.0, Medida.GRAMA))))

    @Test fun `ideias completam o que falta e cabem nas calorias`() {
        val frango = comida("Frango", 160.0, 32.0, 0.0, 3.0)
        val arroz = comida("Arroz", 130.0, 2.5, 28.0, 0.3)
        val opcoes = listOf(arroz, comida("Pizza", 800.0, 30.0, 90.0, 35.0), comida("Café", 2.0, 0.0, 0.0, 0.0), comida("Manteiga", 360.0, 0.0, 0.0, 41.0), comida("Vinho", 90.0, 0.0, 3.0, 0.0, 10.0), frango, frango)

        // Faltam proteina e um pouco de carboidrato; a gordura ja passou.
        val falta = Restante(400.0, 50.0, 30.0, -5.0)
        assertEquals(listOf("Frango", "Arroz"), IdeiasDoDia.escolher(metas, falta, opcoes).map { it.nome })

        // Com a proteina completa, o carboidrato vem primeiro.
        val soCarbo = Restante(400.0, 0.0, 90.0, 5.0)
        assertEquals("Arroz", IdeiasDoDia.escolher(metas, soCarbo, opcoes).first().nome)

        val cheio = Restante(-100.0, -5.0, -10.0, 0.0)
        assertEquals(emptyList<Ideia>(), IdeiasDoDia.escolher(metas, cheio, opcoes))
    }
}
