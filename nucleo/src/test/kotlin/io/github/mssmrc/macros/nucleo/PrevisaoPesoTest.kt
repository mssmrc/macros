package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.perfil.CalculadoraMetas
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.peso.Comparacao
import io.github.mssmrc.macros.nucleo.peso.FaltaParaRitmo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.PesoDesejado
import io.github.mssmrc.macros.nucleo.peso.PrevisaoPeso
import io.github.mssmrc.macros.nucleo.peso.Previsor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PrevisaoPesoTest {
    private val hoje = LocalDate.of(2027, 2, 1)
    private val perfil = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, objetivo = Objetivo.PERDER)

    /** Uma pesagem por semana, a ultima ha [atraso] dias, mudando [porSemana] kg, com [dias] de comida. */
    private fun prever(porSemana: Double, p: Perfil = perfil, fim: Double = 90.0, pesagens: Int = 5, atraso: Long = 0, dias: Int = 20, come: Double = 2000.0) = Previsor.prever(
        p, (0 until pesagens).map { Pesagem(hoje.minusDays(atraso + 7L * it), fim - porSemana * it) },
        (1..dias).associate { hoje.minusDays(it.toLong()) to come }, (1..dias step 2).associate { hoje.minusDays(it.toLong()) to 300 }, hoje,
    )
    private fun curva(porSemana: Double, p: Perfil = perfil, fim: Double = 90.0) = prever(porSemana, p, fim) as PrevisaoPeso.Curva

    @Test fun `segue o ritmo da balanca e desacelera aos poucos`() {
        val c = curva(-0.5)
        assertEquals(hoje.plusDays(91), c.curva.last().data)
        val semanas = c.curva.zipWithNext { a, b -> a.kg - b.kg }
        assertEquals(0.5, semanas.first(), 0.01)
        assertTrue(semanas.zipWithNext().all { (a, b) -> b < a })
        // 13 semanas a 0,5 kg dariam 6,5 kg. Com o corpo mais leve, um pouco menos.
        assertEquals(6.0, c.curva.first().kg - c.curva.last().kg, 0.3)
        assertEquals(-0.5, c.ritmo!!.kgPorSemana, 0.01)
        assertEquals(2000, c.ritmo.comidoKcal)
        assertEquals(150, c.ritmo.treinoKcal)
    }

    @Test fun `a faixa cresce com o tempo`() {
        for (c in listOf(curva(-0.5), prever(-0.5, dias = 3) as PrevisaoPeso.Curva)) {
            val larguras = c.curva.map { it.maior - it.menor }
            assertEquals(0.0, larguras.first(), 0.0)
            assertTrue(larguras.zipWithNext().all { (a, b) -> b > a })
            assertTrue("${larguras.last()}", larguras.last() in 3.0..8.0)
        }
    }

    @Test fun `antes de ter dados usa a meta e diz o que falta`() {
        val c = prever(-0.5, pesagens = 2, dias = 5) as PrevisaoPeso.Curva
        assertNull(c.ritmo)
        assertEquals(FaltaParaRitmo(2, 13, 9), c.falta)
        val r = CalculadoraMetas.calcular(perfil, c.curva.first().kg, hoje)
        assertEquals((r.metas.kcal - r.gasto) * 7 / 7700.0, c.curva[1].kg - c.curva[0].kg, 0.001)
        assertTrue(prever(-0.5, pesagens = 1, dias = 0) is PrevisaoPeso.Curva)
        // Uma semana atrasada nao derruba a previsao de quem se pesa toda semana.
        assertFalse((prever(-0.5, atraso = 6) as PrevisaoPeso.Curva).ritmo == null)
    }

    @Test fun `compara com o plano`() {
        // A meta moderada desta pessoa perde cerca de 0,34 kg por semana.
        assertEquals(Comparacao.NO_PLANO, curva(-0.4).ritmo!!.comparacao)
        assertEquals(Comparacao.POUCO_A_FRENTE, curva(-0.6).ritmo!!.comparacao)
        assertEquals(Comparacao.A_FRENTE, curva(-0.85).ritmo!!.comparacao)
        assertEquals(Comparacao.POUCO_ATRAS, curva(-0.1).ritmo!!.comparacao)
        assertEquals(Comparacao.ATRAS, curva(0.1).ritmo!!.comparacao)
        val manter = perfil.copy(objetivo = Objetivo.MANTER)
        assertEquals(Comparacao.NO_PLANO, curva(0.0, manter).ritmo!!.comparacao)
        assertEquals(Comparacao.SUBINDO, curva(0.4, manter).ritmo!!.comparacao)
        assertEquals(Comparacao.CAINDO, curva(-0.4, manter).ritmo!!.comparacao)
        assertEquals(Comparacao.A_FRENTE, curva(0.8, perfil.copy(objetivo = Objetivo.GANHAR)).ritmo!!.comparacao)
    }

    @Test fun `avisa quando a perda passa de um por cento por semana`() {
        assertFalse(curva(-0.8).ritmo!!.perdaRapida)
        assertTrue(curva(-1.0).ritmo!!.perdaRapida)
    }

    @Test fun `nunca passa do peso saudavel nem do desejado na meta`() {
        val minimo = PesoDesejado.faixaSaudavel(perfil).start
        val c = curva(-0.8, fim = minimo + 3)
        assertTrue(c.noLimite)
        assertTrue(c.curva.all { it.kg >= minimo && it.menor >= minimo })
        assertFalse(curva(-0.5).noLimite)
        val desejado = curva(-0.5, perfil.copy(pesoDesejadoKg = 87.0))
        assertEquals(87.0, desejado.pelaMeta.last().kg, 0.05)
        assertTrue(desejado.pelaMeta.all { it.kg >= 86.99 })
    }

    @Test fun `some para menores, gestantes e depois de um mes sem pesagem`() {
        assertEquals(PrevisaoPeso.NaoSeAplica, prever(-0.5, perfil.copy(nascimento = hoje.minusYears(17))))
        assertEquals(PrevisaoPeso.NaoSeAplica, prever(-0.5, perfil.copy(sexo = Sexo.FEMININO, gestanteOuLactante = true)))
        assertEquals(PrevisaoPeso.PesagemAntiga(hoje.minusDays(31)), prever(-0.5, atraso = 31))
        assertTrue(prever(-0.5, atraso = 30) is PrevisaoPeso.Curva)
        assertNull(Previsor.prever(perfil, emptyList(), emptyMap(), emptyMap(), hoje))
    }
}
