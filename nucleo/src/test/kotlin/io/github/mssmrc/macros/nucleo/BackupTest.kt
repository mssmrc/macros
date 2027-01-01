package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.alimento.*
import io.github.mssmrc.macros.nucleo.backup.*
import io.github.mssmrc.macros.nucleo.diario.*
import io.github.mssmrc.macros.nucleo.perfil.*
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupTest {
    private val dia = LocalDate.of(2026, 12, 29)
    private val bolo = Alimento("meu:1", "Bolo da vó", Alimento.GRUPO_USUARIO, Nutrientes(300.0, 5.0, 50.0, 9.0), medidas = listOf(Medida("fatia", 60.0)))
    private val item = ItemComida.de(bolo, Porcao(1.5, bolo.medidas.first()))
    private val completo = Backup(
        criadoEm = "2026-12-29T16:00:00Z",
        perfil = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, 20.0, Atividade.LEVE, Objetivo.PERDER),
        refeicoes = RegrasRefeicao.PADRAO,
        registros = listOf(Registro(7, dia, 2, item)),
        pesagens = listOf(Pesagem(dia, 80.4)),
        meusAlimentos = listOf(bolo),
        pratosFavoritos = listOf(PratoFavorito(1, "Café de domingo", listOf(item))),
        preferencias = mapOf("cor" to "abacate"),
    )

    @Test fun `ida e volta sem perder nada`() = assertEquals(completo, ArquivoBackup.ler(ArquivoBackup.gravar(completo)))

    @Test fun `ignora campos que ainda nao conhece`() {
        val texto = ArquivoBackup.gravar(completo).replaceFirst("{", "{\"campoNovo\":1,")
        assertEquals(completo, ArquivoBackup.ler(texto))
    }

    @Test fun `le a cintura dos backups da 0-5-0`() {
        val texto = ArquivoBackup.gravar(completo).replaceFirst("{", "{\"cinturas\":[{\"data\":\"2026-12-29\",\"cm\":88.5}],").replace(Regex(",\"cinturas\":\\[]"), "")
        assertEquals(listOf(MedidaCorpo(dia, ParteCorpo.CINTURA, 88.5)), ArquivoBackup.ler(texto).todasAsMedidas)
    }

    @Test fun `recusa arquivo errado com mensagem clara`() {
        val bom = ArquivoBackup.gravar(completo)
        val ruins = listOf("", "oi", "[]", "{}", "{\"app\":\"outro\",\"versao\":1}", bom.dropLast(20),
            bom.replace("\"versao\":1", "\"versao\":99"), bom.replace("2026-12-29\"", "2026-99-29\""), bom.replace("\"PERDER\"", "\"VOAR\""))
        ruins.forEach { r ->
            val erro = assertThrows(r.take(40), BackupInvalido::class.java) { ArquivoBackup.ler(r) }
            assertTrue(erro.message!!.isNotBlank())
        }
    }
}
