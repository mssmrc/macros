package io.github.mssmrc.macros

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mssmrc.macros.dados.Aparencia
import io.github.mssmrc.macros.dados.BancoDados
import io.github.mssmrc.macros.dados.CopoEntidade
import io.github.mssmrc.macros.dados.DestinoBackup
import io.github.mssmrc.macros.dados.ModoTema
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.dados.exportar.FormatoExportacao
import io.github.mssmrc.macros.lembretes.Agendador
import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.receita.Receita
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.backup.BackupInvalido
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.peso.Frequencia
import io.github.mssmrc.macros.nucleo.peso.LembretePeso
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.relatorio.ResumoSemana
import io.github.mssmrc.macros.dados.MedidaEntidade
import io.github.mssmrc.macros.ui.progresso.textoResumo
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
import java.io.File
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
        dep.agua.beber(hoje, 300)
        dep.agua.ajustar(AjusteAgua(300, 2500, lembrete = true))
        dep.perfil.medir(hoje, mapOf(ParteCorpo.CINTURA to 82.5, ParteCorpo.BRACO to 31.0))
        dep.preferencias.salvarLembretePeso(LembretePeso(Frequencia.MENSAL, diaMes = 5))
        dep.alimentos.salvarReceita(Receita(0, "Bolo cortado", listOf(fatia), 2.0))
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
        assertEquals(300, outro.agua.copos(hoje).first().single().ml)
        assertEquals(AjusteAgua(300, 2500, lembrete = true), outro.agua.ajuste.first())
        assertEquals(2, outro.perfil.medidas.first().size)
        assertEquals(dep.perfil.medidas.first(), outro.perfil.medidas.first())
        assertEquals(5, outro.preferencias.lembretePeso.first()?.diaMes)
        assertEquals(dep.alimentos.receitas.first(), outro.alimentos.receitas.first())
        assertEquals(Aparencia(ModoTema.ESCURO, "mirtilo"), outro.preferencias.aparencia.first())
    }

    @Test fun `chegar ao peso oferece manter`() = runBlocking {
        dep.perfil.salvar(Perfil(Sexo.MASCULINO, LocalDate.of(1990, 1, 1), 178.0, objetivo = Objetivo.PERDER, pesoDesejadoKg = 75.0))
        dep.perfil.pesar(hoje, 80.0)
        assertNull(dep.perfil.chegada.first())
        dep.perfil.pesar(hoje, 74.8)
        val chegada = dep.perfil.chegada.first()!!
        assertTrue(chegada.kcalManter > dep.perfil.metas.first()!!.metas.kcal)
        dep.perfil.adiarManter(chegada)
        assertNull(dep.perfil.chegada.first())
        dep.perfil.manterPeso()
        assertEquals(chegada.kcalManter, dep.perfil.metas.first()!!.metas.kcal)
    }

    @Test fun `resumo da semana aparece ate ser fechado`() = runBlocking {
        dep.perfil.salvar(Perfil(Sexo.MASCULINO, LocalDate.of(1990, 1, 1), 178.0))
        dep.perfil.pesar(hoje, 80.0)
        val inicio = ResumoSemana.inicioDaSemanaPassada(hoje)
        for (i in 0L..3L) dep.diario.adicionar(inicio.plusDays(i), 1, List(5) { fatia })
        dep.agua.beber(inicio, 1000); dep.agua.beber(inicio, 800)
        val r = dep.semana.novo.first()!!
        assertEquals(1800, r.aguaMl); assertEquals(4, r.diasCompletos)
        assertEquals("Média por dia: 1.800 kcal, ${r.proteina} g de proteína e 1,8 litro de água.", textoResumo(r))
        dep.semana.marcarVisto(r)
        assertNull(dep.semana.novo.first())
        assertEquals(r, dep.semana.semanaPassada.first())
    }

    @Test fun `receita aparece na busca e some quando apagada`() = runBlocking {
        dep.alimentos.salvarReceita(Receita(0, "Bolo cortado", listOf(fatia), 2.0))
        val receita = dep.alimentos.receitas.first().single()
        assertEquals(180.0, dep.alimentos.um("receita:${receita.id}")!!.let { it.porCem.kcal * it.medidas.single().gramas / 100 }, 0.01)
        dep.alimentos.apagarReceita(receita.id)
        assertNull(dep.alimentos.um("receita:${receita.id}"))
    }

    @Test fun `prato antigo ganha o sodio da tabela`() = runBlocking {
        val pao = dep.alimentos.todos.first().first { it.nome.startsWith("Pão francês") }
        val antigo = ItemComida.de(pao.copy(porCem = pao.porCem.copy(sodio = 0.0)), Porcao(50.0, Medida.GRAMA))
        assertEquals(listOf(pao.porCem.sodio, 0.0), dep.alimentos.completarSodio(listOf(antigo, fatia)).map { it.porCem.sodio })
    }

    // O PDF so da para gerar em um Android de verdade: o PdfDocument nao existe no Robolectric.
    @Test fun `exporta planilhas`() = runBlocking {
        dep.perfil.salvar(Perfil(Sexo.MASCULINO, LocalDate.of(1990, 1, 1), 178.0))
        dep.perfil.pesar(hoje, 80.0)
        for (i in 0L..40L) dep.diario.adicionar(hoje.minusDays(i), 1, listOf(fatia, fatia))
        dep.agua.beber(hoje, 750)
        val tudo = dep.exportador.relatorio(hoje, null)
        assertEquals(41, tudo.dias.size)
        assertEquals(7, dep.exportador.relatorio(hoje, 7).dias.size)
        val planilhas = dep.exportador.gravar(tudo, FormatoExportacao.CSV).map { uri -> contexto.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }
        assertTrue("29/12/2026;720;" in planilhas[0]); assertEquals(84, planilhas[1].lines().size); assertEquals(2, planilhas.size)
        dep.perfil.medir(hoje.minusDays(90), mapOf(ParteCorpo.CINTURA to 92.0))
        val comMedidas = dep.exportador.relatorio(hoje, null)
        assertEquals(hoje.minusDays(90), comMedidas.de)
        assertEquals(3, dep.exportador.gravar(comMedidas, FormatoExportacao.CSV).size)
    }

    /** Cria um banco como o de uma versao antiga, preenche e abre com a versao de hoje. */
    private fun atualizarDe(versao: Int, preencher: (SQLiteDatabase) -> Unit): BancoDados {
        val esquema = Json.parseToJsonElement(File("schemas/${BancoDados::class.java.name}/$versao.json").readText()).jsonObject["database"]!!.jsonObject
        contexto.deleteDatabase("antigo.db")
        contexto.openOrCreateDatabase("antigo.db", 0, null).use { db ->
            esquema["entities"]!!.jsonArray.map { it.jsonObject }.forEach { e ->
                val nome = e["tableName"]!!.jsonPrimitive.content
                (listOf(e["createSql"]!!) + e["indices"]?.jsonArray.orEmpty().map { it.jsonObject["createSql"]!! }).forEach { db.execSQL(it.jsonPrimitive.content.replace("\${TABLE_NAME}", nome)) }
            }
            esquema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            preencher(db)
            db.version = versao
        }
        return BancoDados.configurar(Room.databaseBuilder(contexto, BancoDados::class.java, "antigo.db")).also { bancos += it }
    }

    /** A 0.5.0 (versao 3) so media a cintura. */
    @Test fun `cinturas antigas viram medidas`() = runBlocking {
        val banco = atualizarDe(3) { it.execSQL("INSERT INTO cinturas (data, cm) VALUES ('2026-12-30', 88.5)") }
        assertEquals(listOf(MedidaEntidade(LocalDate.of(2026, 12, 30), ParteCorpo.CINTURA, 88.5)), banco.medidas().listar())
    }

    /** O banco da 0.4.1 (versao 2) abre na versao nova sem perder nada. */
    @Test fun `atualizar do banco anterior`() = runBlocking {
        val banco = atualizarDe(2) { db ->
            db.execSQL("INSERT INTO refeicoes VALUES (1, 'Almoço', '12:00', 0, 0)")
            db.execSQL("INSERT INTO registros (data, refeicaoId, alimentoId, nome, kcal, proteina, carbo, gordura, fibra, alcool, liquido, quantidade, medida, gramasDaMedida) VALUES ('2026-12-29', 1, 'taco:1', 'Arroz', 124, 2.6, 25.8, 1, 2.7, 0, 0, 100, 'g', 1)")
        }
        assertEquals(124.0, banco.registros().listar().single().paraItem().nutrientes.kcal, 0.001)
        assertEquals(0.0, banco.registros().listar().single().porCem.sodio, 0.0)
        banco.agua().inserir(listOf(CopoEntidade(0, hoje, 200)))
        assertEquals(1, banco.agua().listar().size)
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
    }
}
