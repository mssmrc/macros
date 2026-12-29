package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.alimento.Catalogo
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Pega erros de digitacao em taco.tsv e complementos.tsv. */
class CatalogoTest {
    private val alimentos = Catalogo.carregar()

    @Test fun `carrega todos os alimentos`() = assertTrue("${alimentos.size}", alimentos.size > 700)

    @Test fun `nao repete id nem nome`() {
        assertEquals(emptyMap<String, Int>(), alimentos.groupingBy { it.id }.eachCount().filterValues { it > 1 })
        assertEquals(emptyMap<String, Int>(), alimentos.groupingBy { it.nome.lowercase() }.eachCount().filterValues { it > 1 })
    }

    @Test fun `valores ficam em faixas possiveis`() = alimentos.forEach {
        val n = it.porCem
        assertTrue(it.nome, n.kcal in 0.0..902.0)
        assertTrue(it.nome, listOf(n.proteina, n.carbo, n.gordura, n.fibra, n.alcool).all { v -> v in 0.0..100.0 })
        assertTrue(it.nome, n.proteina + n.carbo + n.gordura + n.alcool <= 103)
        assertTrue(it.nome, it.medidas.all { m -> m.gramas in 0.5..1000.0 })
        assertTrue(it.nome, it.fonte.isNotBlank() && it.grupo.isNotBlank())
    }

    @Test fun `calorias combinam com os macros`() {
        // Fibra e metodos de analise explicam diferencas pequenas; acima disso costuma ser erro de digitacao.
        val conhecidos = setOf("taco:513")
        val estranhos = alimentos.filter {
            val n = it.porCem
            val esperado = Nutrientes.kcalDosMacros(n.proteina, n.carbo, n.gordura, n.alcool)
            it.id !in conhecidos && abs(esperado - n.kcal) > maxOf(25.0, esperado * 0.25)
        }
        assertEquals(emptyList<String>(), estranhos.map { "${it.id} ${it.nome} ${it.porCem}" })
    }
}
