package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.perfil.CalculadoraMetas
import io.github.mssmrc.macros.nucleo.perfil.CorrecaoMeta
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CorrecaoMetaTest {
    private val hoje = LocalDate.of(2027, 2, 1)
    private val perfil = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, 22.0, objetivo = Objetivo.PERDER)
    private val gasto = CalculadoraMetas.calcular(perfil, 80.0, hoje).gasto

    /** Pessoa que gasta [real] kcal, come [come] por dia e se pesa a cada [cada] dias por quatro semanas. */
    private fun conferir(real: Double, come: Double, p: Perfil = perfil, cada: Int = 2, dias: Int = 27, ruido: Double = 0.0) = CorrecaoMeta.conferir(
        p, 80.0,
        (0..27 step cada).map { Pesagem(hoje.minusDays(28L - it), 80.0 + (come - real) / 7700 * it + if (it / cada % 2 == 0) ruido else -ruido) },
        (1..dias).associate { hoje.minusDays(it.toLong()) to come }, hoje,
    )

    @Test fun `gasto igual ao da formula nao muda nada`() {
        val r = conferir(gasto.toDouble(), 1700.0, ruido = 0.4)
        assertTrue(r.temDados)
        assertNull(r.sugestao)
    }

    @Test fun `anda metade do caminho para os dois lados`() {
        assertEquals(150.0, conferir(gasto + 300.0, 1700.0).sugestao!!.ajusteNovo.toDouble(), 2.0)
        val menos = conferir(gasto - 300.0, 1700.0).sugestao!!
        assertEquals(-150.0, menos.ajusteNovo.toDouble(), 2.0)
        assertTrue(menos.metaNova < menos.metaAtual)
        assertEquals(menos.metaNova, CalculadoraMetas.calcular(perfil.copy(ajusteKcal = menos.ajusteNovo), 80.0, hoje).metas.kcal)
    }

    @Test fun `passo, total e piso tem limite`() {
        assertEquals(200, conferir(gasto + 2000.0, 1700.0).sugestao!!.ajusteNovo)
        assertEquals(gasto * 0.20, conferir(gasto + 2000.0, 1900.0, perfil.copy(ajusteKcal = 300)).sugestao!!.ajusteNovo.toDouble(), 1.0)
        val r = CalculadoraMetas.calcular(perfil.copy(ajusteKcal = -5000), 80.0, hoje)
        assertTrue(r.metas.kcal >= 1500)
    }

    @Test fun `poucos dados, registros pela metade e balanca nervosa nao geram sugestao`() {
        assertFalse(conferir(gasto - 400.0, 1700.0, dias = 13).temDados)
        assertFalse(conferir(gasto - 400.0, 1700.0, cada = 14).temDados)
        assertFalse(conferir(gasto - 400.0, 700.0).temDados)
        // Uma pesagem por semana so revela diferencas grandes.
        assertNull(conferir(gasto + 200.0, 1700.0, cada = 7).sugestao)
        assertNull(conferir(gasto + 250.0, 1700.0, ruido = 1.5).sugestao)
    }

    @Test fun `espera duas semanas depois da resposta`() {
        assertNull(conferir(gasto + 400.0, 1700.0, perfil.copy(correcaoEm = hoje.minusDays(13))).sugestao)
        assertNotNull(conferir(gasto + 400.0, 1700.0, perfil.copy(correcaoEm = hoje.minusDays(14))).sugestao)
    }

    @Test fun `nao mexe na meta de menor de idade nem de gestante`() {
        assertNull(conferir(gasto + 600.0, 1700.0, perfil.copy(nascimento = LocalDate.of(2012, 1, 1))).sugestao)
        assertNull(conferir(gasto + 600.0, 1700.0, perfil.copy(sexo = Sexo.FEMININO, gestanteOuLactante = true)).sugestao)
    }
}
