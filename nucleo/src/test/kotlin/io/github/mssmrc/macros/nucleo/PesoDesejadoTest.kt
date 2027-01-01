package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.perfil.*
import io.github.mssmrc.macros.nucleo.peso.PesoDesejado
import io.github.mssmrc.macros.nucleo.peso.Previsao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class PesoDesejadoTest {
    private val hoje = LocalDate.of(2027, 1, 1)
    private val homem = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 1, 1), 178.0, objetivo = Objetivo.PERDER)
    private val mulher = Perfil(Sexo.FEMININO, LocalDate.of(1990, 1, 1), 162.0, objetivo = Objetivo.PERDER)

    @Test fun `sugestao pelo IMC e pela gordura`() {
        assertEquals(79.0, PesoDesejado.sugestao(homem, 95.0, hoje)!!, 0.0) // IMC 24,9
        assertEquals(69.5, PesoDesejado.sugestao(homem, 78.0, hoje)!!, 0.0) // ja na faixa: IMC 22
        // 80 kg com 22%: 62,4 kg magros. Em 74,4 kg, sao 61 kg magros e 18% de gordura.
        assertEquals(74.5, PesoDesejado.sugestao(homem.copy(gorduraPct = 22.0), 80.0, hoje)!!, 0.0)
        // Musculoso: pode passar do IMC 24,9.
        assertTrue(PesoDesejado.sugestao(homem.copy(gorduraPct = 22.0), 100.0, hoje)!! > PesoDesejado.faixaSaudavel(homem).endInclusive)
        assertNull(PesoDesejado.sugestao(homem.copy(gorduraPct = 12.0), 80.0, hoje))
        assertEquals(57.5, PesoDesejado.sugestao(mulher.copy(objetivo = Objetivo.GANHAR), 47.0, hoje)!!, 0.0)
        assertNull(PesoDesejado.sugestao(homem.copy(objetivo = Objetivo.GANHAR), 80.0, hoje))
    }

    @Test fun `sugestao nunca sai dos limites`() {
        for (peso in 40..200 step 3) for (g in listOf(null, 8.0, 15.0, 25.0, 35.0, 50.0)) for (p in listOf(homem, mulher)) for (o in Objetivo.entries) {
            val perfil = p.copy(gorduraPct = g, objetivo = o)
            val s = PesoDesejado.sugestao(perfil, peso.toDouble(), hoje) ?: continue
            assertTrue("$peso $g $o $s", s in PesoDesejado.limites(perfil, peso.toDouble(), hoje)!! && perfil.imc(s) >= 18.4)
        }
    }

    @Test fun `quem nao pode ter deficit nao recebe peso desejado`() {
        assertNull(PesoDesejado.limites(homem.copy(nascimento = LocalDate.of(2011, 1, 1)), 80.0, hoje))
        assertNull(PesoDesejado.limites(mulher.copy(gestanteOuLactante = true), 80.0, hoje))
        assertNull(PesoDesejado.limites(homem.copy(objetivo = Objetivo.MANTER), 80.0, hoje))
        assertNull(PesoDesejado.limites(mulher, 48.0, hoje))
        assertNull(PesoDesejado.rumo(mulher.copy(gestanteOuLactante = true, pesoDesejadoKg = 60.0), 80.0, hoje).desejado)
    }

    @Test fun `prazo fica mais lento conforme o peso cai`() {
        val inicio = CalculadoraMetas.calcular(homem, 90.0, hoje)
        val semReajuste = 10 * 7700.0 / (inicio.gasto - inicio.metas.kcal)
        val p = PesoDesejado.previsao(homem, 90.0, 80.0, hoje) as Previsao.Chega
        val dias = ChronoUnit.DAYS.between(hoje, p.data)
        assertTrue("$dias dias, $semReajuste sem reajuste", dias > semReajuste && dias < semReajuste * 1.15)
        assertTrue("$p", dias in (p.semanas - 1) * 7L..p.semanas * 7L)
        assertEquals(CalculadoraMetas.calcular(homem.copy(objetivo = Objetivo.MANTER), 80.0, p.data).gasto.toDouble(), p.manutencaoKcal.toDouble(), 5.0)
        assertTrue(PesoDesejado.previsao(homem.copy(objetivo = Objetivo.GANHAR), 70.0, 75.0, hoje) is Previsao.Chega)
    }

    @Test fun `ritmo muda o prazo`() {
        for ((o, alvo) in listOf(Objetivo.PERDER to 80.0, Objetivo.GANHAR to 95.0)) {
            val semanas = Ritmo.entries.map { (PesoDesejado.previsao(homem.copy(objetivo = o, ritmo = it, atividade = Atividade.LEVE), 90.0, alvo, hoje) as Previsao.Chega).semanas }
            assertTrue("$semanas", semanas[0] > semanas[1] && semanas[1] > semanas[2])
        }
    }

    @Test fun `meta manual perto do gasto nao chega`() {
        val gasto = CalculadoraMetas.calcular(homem, 90.0, hoje).gasto
        assertEquals(Previsao.NaoChega, PesoDesejado.previsao(homem.copy(metaManual = Metas(gasto - 200, 150, 200, 60)), 90.0, 60.0, hoje))
        assertEquals(Previsao.NaoChega, PesoDesejado.previsao(homem.copy(metaManual = Metas(gasto + 200, 150, 200, 60)), 90.0, 85.0, hoje))
        assertEquals(Previsao.Chegou, PesoDesejado.previsao(homem, 79.9, 80.0, hoje))
    }

    @Test fun `mudar o objetivo apaga o peso desejado`() {
        val p = homem.copy(pesoDesejadoKg = 75.0)
        assertEquals(75.0, p.comNovosDados(p.copy(alturaCm = 180.0)).pesoDesejadoKg!!, 0.0)
        assertNull(p.comNovosDados(p.copy(objetivo = Objetivo.GANHAR)).pesoDesejadoKg)
    }
}
