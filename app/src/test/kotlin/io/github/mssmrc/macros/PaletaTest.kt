package io.github.mssmrc.macros

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.mssmrc.macros.ui.tema.CoresApp
import io.github.mssmrc.macros.ui.tema.Paleta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Garante que toda paleta, inclusive as novas, continua legivel nos modos claro e escuro. */
class PaletaTest {
    private fun contraste(a: Color, b: Color): Float {
        val (claro, escuro) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (claro + 0.05f) / (escuro + 0.05f)
    }

    @Test fun `textos tem contraste de pelo menos 4,5`() {
        val ruins = Paleta.entries.flatMap { p ->
            listOf(false, true).flatMap { escuro ->
                val c = CoresApp.de(p, escuro)
                listOf(
                    "texto no fundo" to contraste(c.texto, c.fundo),
                    "texto no cartao" to contraste(c.texto, c.cartao),
                    "texto suave no fundo" to contraste(c.textoSuave, c.fundo),
                    "texto suave no cartao" to contraste(c.textoSuave, c.cartao),
                    "texto na faixa suave" to contraste(c.texto, c.suave),
                    "texto do botao" to contraste(c.noBotao, c.botao),
                    "botao de texto no fundo" to contraste(c.botao, c.fundo),
                    "texto no destaque" to contraste(c.noDestaque, c.destaque),
                    "branco no cabecalho" to contraste(Color.White, c.cabecalho),
                    "erro no fundo" to contraste(c.erro, c.fundo),
                ).filter { it.second < 4.5f }.map { "${p.nome}, escuro=$escuro: ${it.first} ${it.second}" }
            }
        }
        assertTrue(ruins.joinToString("\n"), ruins.isEmpty())
    }

    @Test fun `ids nao se repetem`() = assertEquals(Paleta.entries.size, Paleta.entries.map { it.id }.toSet().size)
}
