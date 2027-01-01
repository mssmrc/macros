package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.peso.ComposicaoCorpo
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.Sentido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ComposicaoCorpoTest {
    private val hoje = LocalDate.of(2027, 2, 1)
    private val homem = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, 25.0, objetivo = Objetivo.PERDER)
    private fun semanas(n: Int) = (0 until n).map { hoje.minusDays(7L * (n - 1 - it)) }
    private fun pesagens(de: Double, ate: Double, n: Int = 5) = semanas(n).mapIndexed { i, d -> Pesagem(d, de + (ate - de) * i / (n - 1)) }
    private fun medidas(parte: ParteCorpo, de: Double, ate: Double, n: Int = 5) = semanas(n).mapIndexed { i, d -> MedidaCorpo(d, parte, de + (ate - de) * i / (n - 1)) }

    @Test fun `divide o peso em gordura e massa magra`() {
        val pontos = ComposicaoCorpo.pontos(homem, pesagens(85.0, 85.0), medidas(ParteCorpo.CINTURA, 92.0, 88.0) + medidas(ParteCorpo.PESCOCO, 38.0, 38.0))
        assertEquals(5, pontos.size)
        assertEquals(18.7, pontos.last().gorduraPct, 0.1)
        assertEquals(85.0, pontos.last().gorduraKg + pontos.last().magraKg, 0.001)
        assertTrue(pontos.last().magraKg > pontos.first().magraKg)
    }

    @Test fun `precisa das medidas da formula e de um peso por perto`() {
        val cintura = medidas(ParteCorpo.CINTURA, 76.0, 76.0)
        assertTrue(ComposicaoCorpo.pontos(homem, pesagens(85.0, 85.0), cintura).isEmpty())
        // Pescoco medido uma vez vale por duas semanas.
        assertEquals(3, ComposicaoCorpo.pontos(homem, pesagens(85.0, 85.0), cintura + MedidaCorpo(hoje, ParteCorpo.PESCOCO, 32.0)).size)
        val mulher = homem.copy(sexo = Sexo.FEMININO, alturaCm = 165.0)
        val semQuadril = cintura + medidas(ParteCorpo.PESCOCO, 32.0, 32.0)
        assertTrue(ComposicaoCorpo.pontos(mulher, pesagens(65.0, 65.0), semQuadril).isEmpty())
        assertEquals(30.4, ComposicaoCorpo.pontos(mulher, pesagens(65.0, 65.0), semQuadril + medidas(ParteCorpo.QUADRIL, 100.0, 100.0)).last().gorduraPct, 0.1)
        assertTrue(ComposicaoCorpo.pontos(homem, listOf(Pesagem(hoje.minusDays(90), 85.0)), cintura + medidas(ParteCorpo.PESCOCO, 38.0, 38.0)).isEmpty())
    }

    @Test fun `peso igual e cintura menor`() {
        val l = ComposicaoCorpo.leitura(pesagens(80.0, 80.1), medidas(ParteCorpo.CINTURA, 90.0, 87.0))!!
        assertEquals(Sentido.IGUAL, l.peso)
        assertEquals(Sentido.CAIU, l.cintura)
        assertEquals(-3.0, l.cinturaCm, 0.01)
    }

    @Test fun `diferenca pequena nao vira conclusao`() {
        assertEquals(Sentido.IGUAL, ComposicaoCorpo.leitura(pesagens(80.0, 80.0, 4), medidas(ParteCorpo.CINTURA, 90.0, 88.5, 4))!!.cintura)
        assertEquals(Sentido.CAIU, ComposicaoCorpo.leitura(pesagens(80.0, 78.0), medidas(ParteCorpo.CINTURA, 90.0, 89.5))!!.peso)
    }

    @Test fun `so le com quatro semanas de medidas e de peso`() {
        assertNull(ComposicaoCorpo.leitura(pesagens(80.0, 80.0), medidas(ParteCorpo.CINTURA, 90.0, 85.0, 3)))
        assertNull(ComposicaoCorpo.leitura(listOf(Pesagem(hoje, 80.0)), medidas(ParteCorpo.CINTURA, 90.0, 85.0)))
    }

    @Test fun `sugere a gordura nova so quando a mudanca se mantem e muda a meta`() {
        fun sugestao(p: Perfil, de: Double = 88.0, ate: Double = 88.0, n: Int = 5) = ComposicaoCorpo.sugestao(
            p, ComposicaoCorpo.pontos(p, pesagens(85.0, 85.0), medidas(ParteCorpo.CINTURA, de, ate, n) + medidas(ParteCorpo.PESCOCO, 38.0, 38.0, n)), 85.0, hoje,
        )
        val s = sugestao(homem)!!
        assertEquals(19.0, s.nova, 0.0)
        assertTrue(s.metaNova >= s.metaAtual + 50)
        assertNull(sugestao(homem, n = 3))
        assertNull(sugestao(homem.copy(gorduraPct = 20.0)))
        // Comecou igual ao perfil e so mudou agora: ainda nao se manteve.
        assertNull(sugestao(homem, 97.0, 88.0))
        assertNull(sugestao(homem.copy(ajusteKcal = 100)))
        assertNull(sugestao(homem.copy(metaManual = Metas(2000, 150, 200, 60))))
        assertNull(sugestao(homem.copy(nascimento = hoje.minusYears(16))))
        assertNotNull(sugestao(homem.copy(gorduraPct = 30.0)))
    }
}
