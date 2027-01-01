package io.github.mssmrc.macros

import io.github.mssmrc.macros.dados.Composicao
import io.github.mssmrc.macros.nucleo.diario.Ofensiva
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.peso.LeituraCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.PrevisaoPeso
import io.github.mssmrc.macros.nucleo.peso.Previsor
import io.github.mssmrc.macros.nucleo.peso.Sentido
import io.github.mssmrc.macros.ui.progresso.marcas
import io.github.mssmrc.macros.ui.progresso.resumoDaSemana
import io.github.mssmrc.macros.ui.progresso.textoComposicao
import io.github.mssmrc.macros.ui.progresso.textoCurva
import io.github.mssmrc.macros.ui.progresso.textoLeitura
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** As frases do Progresso, com os numeros que as geram. */
class TextosTest {
    private val hoje = LocalDate.of(2027, 2, 1)
    private val perfil = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, objetivo = Objetivo.PERDER)

    private fun frase(porSemana: Double, semanas: Int = 5, dias: Int = 20, p: Perfil = perfil, fim: Double = 90.0, desejado: Double? = null) = textoCurva(
        Previsor.prever(p, (0 until semanas).map { Pesagem(hoje.minusDays(7L * it), fim - porSemana * it) }, (1..dias).associate { hoje.minusDays(it.toLong()) to 2000.0 }, emptyMap(), hoje),
        desejado, hoje,
    )

    @Test fun `previsao em uma frase`() {
        val noRitmo = frase(-0.6)!!
        assertTrue(noRitmo, noRitmo.matches(Regex("No seu ritmo, cerca de 8\\d(,\\d)? kg em maio\\. Você está um pouco à frente do plano\\.")))
        assertTrue(frase(-0.6, desejado = 88.0)!!.startsWith("No seu ritmo, você chega a 88 kg por volta de março."))
        assertTrue(frase(-1.1)!!.contains("mais de 1% do peso por semana"))
        assertTrue(frase(-0.7, fim = 61.0)!!.contains("o menor peso saudável"))
        assertEquals("No seu ritmo, seu peso fica perto de 90 kg até maio. Você está no ritmo do plano.", frase(0.0, p = perfil.copy(objetivo = Objetivo.MANTER)))
    }

    @Test fun `o que falta para o ritmo real`() {
        assertTrue(frase(-0.5, 1, 0)!!.endsWith("faltam 3 pesagens semanais e 14 dias com a comida registrada."))
        assertTrue(frase(-0.5, 3)!!.endsWith("falta 1 pesagem."))
        assertTrue(frase(-0.5, 5, 13)!!.endsWith("falta 1 dia com a comida registrada."))
        assertTrue(frase(-0.5, 5, 10)!!.startsWith("Seguindo a meta, cerca de"))
        assertNull(textoCurva(PrevisaoPeso.NaoSeAplica, null, hoje))
        assertEquals("Sua última pesagem foi em 1 dez. Pese-se de novo para ver a previsão.", textoCurva(PrevisaoPeso.PesagemAntiga(LocalDate.of(2026, 12, 1)), null, hoje))
    }

    @Test fun `peso e cintura lidos juntos`() {
        assertEquals(
            "Em 4 semanas: seu peso ficou igual, mas a cintura caiu 2 cm. Você provavelmente perdeu gordura e ganhou massa magra.",
            textoLeitura(LeituraCorpo(Sentido.IGUAL, 0.1, Sentido.CAIU, -2.1, 28)),
        )
        for (p in Sentido.entries) for (c in Sentido.entries) textoLeitura(LeituraCorpo(p, 1.0, c, 3.0, 28)).let { assertTrue(it, it.endsWith(".")) }
        assertTrue(textoComposicao(Composicao(false, emptyList(), emptyList(), null)).contains("adultos"))
    }

    @Test fun `linha da semana, ofensiva e marcas do grafico`() {
        assertEquals("820 kcal abaixo da meta", resumoDaSemana(820, 2000))
        assertEquals("300 kcal acima da meta", resumoDaSemana(-300, 2000))
        assertEquals("Dentro da meta", resumoDaSemana(50, 2000))
        assertEquals("12 dias registrando. É o seu recorde.", io.github.mssmrc.macros.ui.hoje.textoOfensiva(Ofensiva(12, 12, true)))
        assertEquals(listOf(78.0, 80.0, 82.0, 84.0), marcas(77.3, 84.9))
        assertTrue(marcas(80.0, 82.2).size in 2..5)
    }
}
