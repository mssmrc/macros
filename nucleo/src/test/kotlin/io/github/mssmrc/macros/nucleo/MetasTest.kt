package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.perfil.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MetasTest {
    private val hoje = LocalDate.of(2026, 12, 29)
    private val homem = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 1, 1), 178.0, objetivo = Objetivo.PERDER)
    private val mulher = Perfil(Sexo.FEMININO, LocalDate.of(1990, 1, 1), 162.0, objetivo = Objetivo.PERDER)

    @Test fun `taxa basal pelas duas formulas`() {
        // Mifflin: 10*80 + 6,25*178 - 5*36 + 5
        assertEquals(1737.5, CalculadoraMetas.taxaBasal(homem, 80.0, hoje), 0.01)
        // Cunningham: 370 + 21,6 * 64
        assertEquals(1752.4, CalculadoraMetas.taxaBasal(homem.copy(gorduraPct = 20.0), 80.0, hoje), 0.01)
    }

    @Test fun `macros somam as calorias da meta`() {
        for (peso in 45..160 step 5) for (o in Objetivo.entries) for (p in listOf(homem, mulher)) for (a in Atividade.entries) {
            val m = CalculadoraMetas.calcular(p.copy(objetivo = o, atividade = a), peso.toDouble(), hoje).metas
            val soma = m.proteina * 4 + m.carbo * 4 + m.gordura * 9
            assertTrue("$peso $o $m soma $soma", m.kcal - soma in 0..4)
            assertTrue("$peso $o $m", m.carbo > 0 && m.gordura > 0 && m.proteina > 0)
        }
    }

    @Test fun `objetivos ficam em ordem`() {
        val k = Objetivo.entries.associateWith { CalculadoraMetas.calcular(homem.copy(objetivo = it), 80.0, hoje).metas.kcal }
        assertTrue(k.getValue(Objetivo.PERDER) < k.getValue(Objetivo.MANTER))
        assertTrue(k.getValue(Objetivo.MANTER) < k.getValue(Objetivo.GANHAR))
    }

    @Test fun `ritmo muda a meta dentro dos limites`() {
        fun meta(p: Perfil, peso: Double, r: Ritmo) = CalculadoraMetas.calcular(p.copy(ritmo = r), peso, hoje)
        for (peso in 45..200 step 5) for (o in Objetivo.entries) for (p in listOf(homem, mulher)) for (a in Atividade.entries) {
            val (leve, moderado, rapido) = Ritmo.entries.map { meta(p.copy(objetivo = o, atividade = a), peso.toDouble(), it) }
            val m = listOf(leve, moderado, rapido).map { it.metas.kcal }
            assertEquals("$peso $o", if (o == Objetivo.PERDER) m.sortedDescending() else m.sorted(), m)
            assertTrue("$peso $o $rapido", rapido.metas.kcal >= rapido.piso - 5 && (rapido.gasto - rapido.metas.kcal) * 7 / 7700.0 <= peso * 0.01 + 0.01)
        }
        assertEquals(listOf(0.90, 0.83, 0.75), Ritmo.entries.map { meta(homem.copy(atividade = Atividade.MODERADO), 80.0, it).let { r -> Math.round(r.metas.kcal * 100.0 / r.gasto) / 100.0 } })
        // Menor e gestante nao escolhem ritmo, nem um guardado de antes vale.
        val jovem = homem.copy(nascimento = LocalDate.of(2010, 1, 1), objetivo = Objetivo.GANHAR)
        assertEquals(meta(jovem, 60.0, Ritmo.MODERADO).metas, meta(jovem, 60.0, Ritmo.RAPIDO).metas)
        assertEquals(Ritmo.MODERADO, homem.copy(ritmo = Ritmo.RAPIDO).let { it.comNovosDados(it.copy(objetivo = Objetivo.GANHAR)) }.ritmo)
    }

    private fun semDeficit(p: Perfil, peso: Double, aviso: Aviso) {
        val r = CalculadoraMetas.calcular(p, peso, hoje)
        assertTrue("$r", aviso in r.avisos)
        assertEquals(Objetivo.MANTER, r.objetivo)
        assertTrue("$r", r.metas.kcal >= r.gasto - 5)
    }

    @Test fun `menor, gestante e abaixo do peso nunca recebem deficit`() {
        semDeficit(homem.copy(nascimento = LocalDate.of(2010, 1, 1)), 70.0, Aviso.MENOR_DE_IDADE)
        semDeficit(mulher.copy(gestanteOuLactante = true), 65.0, Aviso.GESTANTE_OU_LACTANTE)
        semDeficit(mulher, 47.0, Aviso.ABAIXO_DO_PESO)
        // Correcao para baixo, de quando pesava mais, deixa de valer.
        semDeficit(mulher.copy(ajusteKcal = -600), 47.0, Aviso.ABAIXO_DO_PESO)
        assertEquals(CalculadoraMetas.calcular(mulher, 47.0, hoje).metas, CalculadoraMetas.calcular(mulher.copy(ajusteKcal = -600), 47.0, hoje).metas)
    }

    @Test fun `nao passa do piso nem do ritmo maximo`() {
        val baixa = CalculadoraMetas.calcular(mulher.copy(alturaCm = 150.0), 52.0, hoje)
        assertEquals(1200, baixa.metas.kcal)
        assertTrue(Aviso.PISO_DE_CALORIAS in baixa.avisos)

        val r = CalculadoraMetas.calcular(homem.copy(ajusteKcal = 4000, atividade = Atividade.MODERADO, objetivo = Objetivo.PERDER), 90.0, hoje)
        assertTrue(Aviso.RITMO_LIMITADO in r.avisos)
        assertTrue((r.gasto - r.metas.kcal) * 7 / 7700.0 <= 90 * 0.01 + 0.01)
    }

    @Test fun `piso nunca passa do gasto`() {
        val idosa = mulher.copy(nascimento = LocalDate.of(1940, 1, 1), alturaCm = 145.0)
        val r = CalculadoraMetas.calcular(idosa, 42.0, hoje)
        assertTrue("$r", r.metas.kcal <= r.gasto + 5)
    }

    @Test fun `excesso de gordura nao infla a proteina`() {
        val r = CalculadoraMetas.calcular(homem.copy(gorduraPct = 40.0), 140.0, hoje)
        assertEquals(210, r.metas.proteina)
        assertEquals(80.0, CalculadoraMetas.pesoReferencia(homem, 80.0), 0.0)
    }

    @Test fun `gordura pelas medidas`() {
        assertEquals(16.44, GorduraCorporal.porMedidas(Sexo.MASCULINO, 178.0, 85.0, 38.0)!!, 0.01)
        assertEquals(29.43, GorduraCorporal.porMedidas(Sexo.FEMININO, 165.0, 74.0, 32.0, 100.0)!!, 0.01)
        assertNull(GorduraCorporal.porMedidas(Sexo.MASCULINO, 178.0, 30.0, 38.0))
        assertNull(GorduraCorporal.porMedidas(Sexo.FEMININO, 165.0, 74.0, 32.0))
    }

    @Test fun `treino entra como carboidrato`() =
        assertEquals(Metas(2200, 150, 250, 60), Metas(2000, 150, 200, 60).comExtra(200))
}
