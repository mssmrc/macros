package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.alimento.*
import io.github.mssmrc.macros.nucleo.diario.*
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.peso.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DiarioTest {
    private val terca = LocalDate.of(2026, 12, 29)
    private val arroz = Catalogo.carregar().first { it.nome == "Arroz branco, cozido" }

    @Test fun `item guarda copia dos valores`() {
        val item = ItemComida.de(arroz, Porcao(4.0, arroz.medidas.first()))
        assertEquals(100.0, item.porcao.gramas, 0.0)
        assertEquals(128.0, item.nutrientes.kcal, 0.01)
        assertEquals(-28.0, Restante.de(Metas(100, 10, 10, 10), item.nutrientes).kcal, 0.01)
    }

    @Test fun `minimo de tres refeicoes`() {
        assertFalse(RegrasRefeicao.podeRemover(RegrasRefeicao.PADRAO))
        val comLanche = RegrasRefeicao.PADRAO + Refeicao(4, "Lanche", "16:00")
        assertTrue(RegrasRefeicao.podeRemover(comLanche))
        assertEquals(listOf("Café da manhã", "Almoço", "Lanche", "Jantar"), RegrasRefeicao.doDia(comLanche, emptyList()).map { it.nome })
    }

    @Test fun `refeicao arquivada so aparece onde tem comida`() {
        val lista = RegrasRefeicao.PADRAO + Refeicao(4, "Ceia", "22:00", arquivada = true)
        val registro = Registro(1, terca, 4, ItemComida.de(arroz, Porcao(1.0, Medida.GRAMA)))
        assertEquals(3, RegrasRefeicao.doDia(lista, emptyList()).size)
        assertEquals(4, RegrasRefeicao.doDia(lista, listOf(registro)).size)
    }

    @Test fun `semana espalha o excesso em passos pequenos`() {
        val segunda = terca.minusDays(1)
        val pouco = MetaSemanal.calcular(terca, 2000, 1500, mapOf(segunda to 2300.0, terca to 500.0))
        assertEquals(segunda, pouco.inicio)
        assertEquals(-300, pouco.saldo)
        assertEquals(1950, pouco.sugestaoPorDia)
        assertEquals(2800, pouco.consumido)

        // Comeu 300 a mais em um dia com 300 de treino: esta na meta.
        assertEquals(0, MetaSemanal.calcular(terca, 2000, 1500, mapOf(segunda to 2300.0), mapOf(segunda to 300)).saldo)
        assertEquals(1700, MetaSemanal.calcular(terca, 2000, 1500, mapOf(segunda to 9000.0)).sugestaoPorDia)
        assertEquals(1900, MetaSemanal.calcular(terca, 2000, 1900, mapOf(segunda to 9000.0)).sugestaoPorDia)
        // Dia quase sem registro nao vira credito de calorias.
        assertEquals(2000, MetaSemanal.calcular(terca, 2000, 1500, mapOf(segunda to 300.0)).sugestaoPorDia)
        assertEquals(2000, MetaSemanal.calcular(segunda, 2000, 1500, mapOf(segunda.minusDays(1) to 9000.0)).sugestaoPorDia)
    }

    @Test fun `ofensiva espera o fim do dia`() {
        val dias = setOf(1L, 2, 3, 10, 11, 12, 13).map { terca.minusDays(it) }.toSet()
        assertEquals(Ofensiva(3, 4, false), Ofensiva.calcular(dias, terca))
        assertEquals(Ofensiva(4, 4, true), Ofensiva.calcular(dias + terca, terca))
        assertEquals(Ofensiva(0, 0, false), Ofensiva.calcular(emptySet(), terca))
        assertEquals(0, Ofensiva.calcular(setOf(terca.minusDays(2)), terca).atual)
    }

    @Test fun `tendencia ignora o ruido da balanca`() {
        val pesagens = (0L..27).map { Pesagem(terca.minusDays(27 - it), 80 - it * 0.1 + if (it % 2 == 0L) 0.8 else -0.8) }
        assertEquals(-0.7, TendenciaPeso.ritmoSemanal(pesagens)!!, 0.1)
        val pontos = TendenciaPeso.calcular(pesagens.shuffled())
        assertEquals(pesagens.map { it.data }, pontos.map { it.data })
        assertTrue(pontos.zipWithNext().drop(1).all { (a, b) -> kotlin.math.abs(a.tendenciaKg - b.tendenciaKg) < 0.3 })
        assertNull(TendenciaPeso.ritmoSemanal(pesagens.take(2)))
        assertNull(TendenciaPeso.ritmoSemanal(emptyList()))
    }
}
