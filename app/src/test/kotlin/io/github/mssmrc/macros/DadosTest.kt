package io.github.mssmrc.macros

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mssmrc.macros.dados.Aparencia
import io.github.mssmrc.macros.dados.BancoDados
import io.github.mssmrc.macros.dados.DestinoBackup
import io.github.mssmrc.macros.dados.ModoTema
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.lembretes.Agendador
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.backup.BackupInvalido
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Banco, repositorios, backup e horarios de lembrete, com um banco em memoria. */
@RunWith(AndroidJUnit4::class)
class DadosTest {
    @get:Rule val pasta = TemporaryFolder()

    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private val hoje = LocalDate.of(2026, 12, 29)
    private val bancos = mutableListOf<BancoDados>()
    private val dep by lazy { novo("a") }
    private val bolo = Alimento("meu:1", "Bolo da vó", Alimento.GRUPO_USUARIO, Nutrientes(300.0, 5.0, 50.0, 9.0), medidas = listOf(Medida("fatia", 60.0)))
    private val fatia = ItemComida.de(bolo, Porcao(2.0, bolo.medidas.first()))

    private fun novo(nome: String): Dependencias {
        val banco = BancoDados.configurar(Room.inMemoryDatabaseBuilder(contexto, BancoDados::class.java)).also { bancos += it }
        val prefs = Preferencias(PreferenceDataStoreFactory.create { pasta.root.resolve("$nome.preferences_pb") })
        return Dependencias(contexto, banco, prefs, flowOf(hoje))
    }

    @After fun fechar() = bancos.forEach { it.close() }

    private class Memoria(var texto: String = "") : DestinoBackup {
        override suspend fun gravar(conteudo: String) { texto = conteudo }
        override suspend fun ler() = texto
    }

    @Test fun `comeca com tres refeicoes e nao deixa ficar com menos`() = runBlocking {
        val refeicoes = dep.diario.refeicoes.first()
        assertEquals(listOf("Café da manhã", "Almoço", "Jantar"), refeicoes.map { it.nome })
        assertFalse(dep.diario.removerRefeicao(refeicoes.first()))

        dep.diario.salvarRefeicao(Refeicao(0, "Lanche", "16:00"))
        val almoco = refeicoes[1]
        dep.diario.adicionar(hoje, almoco.id, listOf(fatia))
        assertTrue(dep.diario.removerRefeicao(almoco))
        // Tinha historico: fica arquivada em vez de sumir.
        assertTrue(dep.diario.refeicoes.first().first { it.id == almoco.id }.arquivada)
    }

    @Test fun `registra, edita e soma as calorias`() = runBlocking {
        dep.diario.adicionar(hoje, 1, listOf(fatia))
        assertEquals(mapOf(hoje to 360.0), dep.diario.kcalPorDia(hoje.minusDays(6), hoje).first())
        dep.diario.substituir(hoje, 1, listOf(fatia.copy(porcao = Porcao(100.0, Medida.GRAMA)), fatia))
        assertEquals(660.0, dep.diario.kcalPorDia(hoje, hoje).first().getValue(hoje), 0.01)
        assertEquals(mapOf("meu:1" to 2), dep.alimentos.usos(hoje))
        assertEquals(fatia.porcao, dep.alimentos.ultimasPorcoes()["meu:1"])
        assertEquals(1, dep.diario.refeicoesRecentes(hoje).size)
    }

    @Test fun `corrigir um alimento nao muda o que ja foi registrado`() = runBlocking {
        dep.alimentos.salvar(bolo)
        dep.diario.adicionar(hoje, 1, listOf(fatia))
        dep.alimentos.salvar(bolo.copy(porCem = Nutrientes(999.0)))
        assertEquals(360.0, dep.diario.registros(hoje).first().single().item.nutrientes.kcal, 0.01)
        assertEquals(999.0, dep.alimentos.todos.first().first { it.id == "meu:1" }.porCem.kcal, 0.0)
    }

    @Test fun `meta aparece quando ha perfil e peso`() = runBlocking {
        assertNull(dep.perfil.metas.first())
        dep.perfil.salvar(Perfil(Sexo.MASCULINO, LocalDate.of(1990, 1, 1), 178.0))
        dep.perfil.pesar(hoje, 80.0)
        assertEquals(1738, dep.perfil.metas.first()!!.taxaBasal)
    }

    @Test fun `backup passa de um celular para outro`() = runBlocking {
        dep.perfil.salvar(Perfil(Sexo.FEMININO, LocalDate.of(1992, 3, 4), 165.0, 27.0))
        dep.perfil.pesar(hoje, 64.5)
        dep.alimentos.salvar(bolo)
        dep.diario.salvarRefeicao(Refeicao(0, "Ceia", "22:00"))
        dep.diario.adicionar(hoje, 2, listOf(fatia))
        dep.diario.salvarPrato("Domingo", listOf(fatia))
        dep.preferencias.salvarCor("mirtilo")
        dep.preferencias.salvarModo(ModoTema.ESCURO)
        val arquivo = Memoria()
        dep.backup.exportar(arquivo)

        val outro = novo("b")
        outro.diario.adicionar(hoje, 1, listOf(fatia, fatia))
        outro.backup.restaurar(arquivo)
        assertEquals(dep.perfil.perfil.first(), outro.perfil.perfil.first())
        assertEquals(dep.perfil.pesagens.first(), outro.perfil.pesagens.first())
        assertEquals(dep.alimentos.meus.first(), outro.alimentos.meus.first())
        assertEquals(dep.diario.refeicoes.first(), outro.diario.refeicoes.first())
        assertEquals(dep.diario.registros(hoje).first(), outro.diario.registros(hoje).first())
        assertEquals(dep.diario.pratos.first(), outro.diario.pratos.first())
        assertEquals(Aparencia(ModoTema.ESCURO, "mirtilo"), outro.preferencias.aparencia.first())
    }

    @Test fun `backup ruim nao apaga nada`() = runBlocking {
        dep.diario.adicionar(hoje, 1, listOf(fatia))
        val arquivo = Memoria()
        dep.backup.exportar(arquivo)
        val semRefeicoes = arquivo.texto.replace(Regex("\"refeicoes\":\\[.*?]"), "\"refeicoes\":[]")
        for (ruim in listOf("lixo", arquivo.texto.dropLast(5), semRefeicoes)) {
            assertThrows(BackupInvalido::class.java) { runBlocking { dep.backup.restaurar(Memoria(ruim)) } }
            assertEquals(1, dep.diario.registros(hoje).first().size)
        }
    }

    @Test fun `horarios dos lembretes`() {
        val agora = ZonedDateTime.of(2026, 12, 29, 12, 30, 0, 0, ZoneId.of("America/Sao_Paulo"))
        fun dia(h: String) = Agendador.proximoHorario(agora, Refeicao(1, "x", h)).toLocalDateTime().toString()
        assertEquals("2026-12-29T19:30", dia("19:30"))
        assertEquals("2026-12-30T12:30", dia("12:30"))
        assertEquals("2027-01-04T07:00", Agendador.proximaPesagem(agora).toLocalDateTime().toString())
    }
}
