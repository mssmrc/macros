package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.treino.CalculadoraTreinos
import io.github.mssmrc.macros.nucleo.treino.TipoTreino
import io.github.mssmrc.macros.nucleo.treino.Treino
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TreinoTest {
    private val hoje = LocalDate.of(2026, 12, 29)
    private fun treino(id: String, inicioMin: Int, minutos: Int, kcal: Double?, origem: String = "zepp", ignorado: Boolean = false) =
        Treino(id, hoje, inicioMin * 60_000L, "CORRIDA", minutos, kcal, origem, ignorado)
    private fun contar(vararg t: Treino, so: String? = null) = CalculadoraTreinos.contar(t.toList(), 80.0, 0.5, so).associate { it.treino.id to it.contadas }

    @Test fun `conta metade das calorias do relogio`() = assertEquals(mapOf("a" to 210), contar(treino("a", 0, 40, 420.0)))

    @Test fun `sem caloria medida estima e desconta o repouso`() {
        // (8,5 - 1) x 80 kg x 0,5 h = 300 kcal
        assertEquals(300.0, CalculadoraTreinos.estimar(TipoTreino.CORRIDA, 30, 80.0), 0.01)
        assertEquals(mapOf("a" to 150), contar(treino("a", 0, 30, null)))
    }

    @Test fun `mesmo treino em dois apps conta uma vez`() {
        val r = CalculadoraTreinos.contar(listOf(treino("a", 0, 60, 500.0), treino("b", 5, 50, null, "strava")), 80.0, 0.5)
        assertEquals(250, r.sumOf { it.contadas })
        assertTrue(r.first { it.treino.id == "b" }.repetido)
        // Um depois do outro sao dois treinos.
        assertEquals(mapOf("a" to 250, "b" to 100), contar(treino("a", 0, 60, 500.0), treino("b", 70, 30, 200.0, "strava")))
    }

    @Test fun `ignorado e app nao escolhido ficam fora, digitado sempre conta`() {
        val lista = arrayOf(treino("a", 0, 60, 500.0, ignorado = true), treino("b", 100, 30, 200.0, "strava"), treino("c", 0, 60, 100.0, Treino.MANUAL))
        assertEquals(mapOf("a" to 0, "b" to 100, "c" to 50), contar(*lista))
        assertEquals(mapOf("a" to 0, "b" to 0, "c" to 50), contar(*lista, so = "zepp"))
    }
}
