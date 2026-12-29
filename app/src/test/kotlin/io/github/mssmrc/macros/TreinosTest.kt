package io.github.mssmrc.macros

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mssmrc.macros.dados.BancoDados
import io.github.mssmrc.macros.dados.DestinoBackup
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.dados.treinos.FalhaLeitura
import io.github.mssmrc.macros.dados.treinos.FonteTreinos
import io.github.mssmrc.macros.dados.treinos.HealthConnect
import io.github.mssmrc.macros.dados.treinos.SituacaoFonte
import io.github.mssmrc.macros.dados.treinos.TreinoRepositorio
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.treino.TipoTreino
import io.github.mssmrc.macros.nucleo.treino.Treino
import io.github.mssmrc.macros.ui.ajustes.textoProblema
import io.github.mssmrc.macros.ui.hoje.textoSaldo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDate

/** Leitura do relogio com um Health Connect de mentira, e a passagem do banco da versao 1 para a 2. */
@RunWith(AndroidJUnit4::class)
class TreinosTest {
    @get:Rule val pasta = TemporaryFolder()

    private class Relogio : FonteTreinos {
        var treinos = emptyList<Treino>()
        var situacao = SituacaoFonte.PRONTA
        var falha = false
        var leituras = 0
        override val permissoes = emptySet<String>()
        override suspend fun situacao() = situacao
        override suspend fun leEmSegundoPlano() = false
        override suspend fun ler(de: Instant, ate: Instant, basalPorMinuto: Double): List<Treino> {
            leituras++
            if (falha) throw FalhaLeitura(IllegalStateException())
            return treinos
        }
    }

    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private val hoje = LocalDate.of(2026, 12, 29)
    private val agora = Instant.parse("2026-12-29T22:00:00Z")
    private val relogio = Relogio()
    private val bancos = mutableListOf<BancoDados>()
    private val dep by lazy { novo("a") }
    private var agendado: Boolean? = null

    /** O mesmo repositorio do app, mas sem ligar o trabalho em segundo plano de verdade. */
    private val treinos by lazy { dep.let { TreinoRepositorio(bancos.first(), it.perfil, it.preferencias, relogio) { ligado -> agendado = ligado } } }

    private fun novo(nome: String): Dependencias {
        val banco = BancoDados.configurar(Room.inMemoryDatabaseBuilder(contexto, BancoDados::class.java)).also { bancos += it }
        val prefs = Preferencias(PreferenceDataStoreFactory.create { pasta.root.resolve("$nome.preferences_pb") })
        return Dependencias(contexto, banco, prefs, flowOf(hoje))
    }

    @After fun fechar() = bancos.forEach { it.close() }

    private fun corrida(id: String, horasAtras: Long, kcal: Double? = 400.0, origem: String = "zepp") =
        Treino(id, hoje, agora.minusSeconds(horasAtras * 3600).toEpochMilli(), "CORRIDA", 40, kcal, origem)

    private suspend fun contadas(d: Dependencias = dep) = d.treinos.contados(hoje, hoje).first().associate { it.treino.id to it.contadas }

    @Test fun `ler de novo nao duplica, respeita o ignorado e tira o que sumiu do relogio`() = runBlocking {
        relogio.treinos = listOf(corrida("a", 5), corrida("b", 2, 200.0))
        assertEquals(2, treinos.sincronizar(7, agora))
        dep.treinos.ignorar("a", true)
        relogio.treinos = listOf(corrida("a", 5), corrida("b", 2, 300.0), corrida("c", 1, 100.0))
        assertEquals(1, treinos.sincronizar(7, agora))
        assertEquals(mapOf("a" to 0, "b" to 150, "c" to 50), contadas())
        dep.treinos.adicionar(hoje, TipoTreino.YOGA, 60, 100.0)
        relogio.treinos = listOf(corrida("c", 1, 100.0))
        treinos.sincronizar(7, agora)
        assertEquals(mapOf(hoje to 100), dep.treinos.kcalPorDia(hoje, hoje).first())
    }

    @Test fun `treino antigo fica guardado quando a leitura e curta`() = runBlocking {
        relogio.treinos = listOf(corrida("antigo", 24 * 20))
        treinos.sincronizar(TreinoRepositorio.DIAS_COMPLETO, agora)
        relogio.treinos = emptyList()
        treinos.sincronizar(7, agora)
        assertEquals(setOf("antigo"), contadas().keys)
    }

    @Test fun `ao abrir le uma vez a cada cinco minutos e nunca derruba o app`() = runBlocking {
        treinos.sincronizarSePassouTempo(agora)
        treinos.sincronizarSePassouTempo(agora.plusSeconds(60))
        assertEquals(1, relogio.leituras)
        assertEquals(false, agendado)
        relogio.falha = true
        treinos.sincronizarSePassouTempo(agora.plusSeconds(600))
        assertEquals(2, relogio.leituras)
        assertThrows(FalhaLeitura::class.java) { runBlocking { treinos.sincronizar(7, agora) } }
        relogio.situacao = SituacaoFonte.SEM_PERMISSAO
        assertEquals(0, treinos.sincronizar(7, agora))
        assertEquals(3, relogio.leituras)
    }

    @Test fun `parte e app escolhido mudam a conta e vao no backup`() = runBlocking {
        dep.perfil.salvar(Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, 22.0))
        dep.perfil.pesar(hoje, 80.0)
        relogio.treinos = listOf(corrida("a", 5), corrida("b", 2, 200.0, "strava"))
        treinos.sincronizar(7, agora)
        assertEquals(listOf("strava", "zepp"), dep.treinos.origens.first())
        dep.preferencias.salvarParteTreino(75)
        dep.preferencias.salvarOrigemTreino("zepp")
        assertEquals(mapOf("a" to 300, "b" to 0), contadas())

        val arquivo = object : DestinoBackup {
            var texto = ""
            override suspend fun gravar(conteudo: String) { texto = conteudo }
            override suspend fun ler() = texto
        }
        dep.backup.exportar(arquivo)
        val outro = novo("b")
        outro.backup.restaurar(arquivo)
        assertEquals(mapOf("a" to 300, "b" to 0), contadas(outro))
        // Backup feito antes da versao 0.3.0 nao tem treinos e continua abrindo.
        arquivo.texto = Regex(",\"treinos\":\\[.*?]").replace(arquivo.texto, "")
        assertTrue("treinos\":" !in arquivo.texto)
        outro.backup.restaurar(arquivo)
        assertTrue(contadas(outro).isEmpty())
    }

    @Test fun `relogio que so informa o total tem o repouso descontado`() {
        assertEquals(300.0, HealthConnect.gastoAlemDoRepouso(300.0, 320.0, 40, 1.2)!!, 0.01)
        assertEquals(352.0, HealthConnect.gastoAlemDoRepouso(null, 400.0, 40, 1.2)!!, 0.01)
        assertNull(HealthConnect.gastoAlemDoRepouso(0.0, 20.0, 40, 1.2))
        assertNull(HealthConnect.gastoAlemDoRepouso(null, null, 40, 1.2))
        assertEquals(TipoTreino.MUSCULACAO, HealthConnect.tipo(ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING))
        assertEquals(TipoTreino.OUTRO, HealthConnect.tipo(-1))
    }

    @Test fun `quem vem da versao 1 do banco mantem os dados`() = runBlocking {
        val arquivo = contexto.getDatabasePath("antigo.db").apply { parentFile?.mkdirs(); delete() }
        val esquema = Json.parseToJsonElement(File("schemas/${BancoDados::class.java.name}/1.json").readText()).jsonObject.getValue("database").jsonObject
        SQLiteDatabase.openOrCreateDatabase(arquivo, null).use { db ->
            esquema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { t ->
                val nome = t.getValue("tableName").jsonPrimitive.content
                fun criar(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", nome))
                criar(t.getValue("createSql").jsonPrimitive.content)
                t["indices"]?.jsonArray?.forEach { criar(it.jsonObject.getValue("createSql").jsonPrimitive.content) }
            }
            esquema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("INSERT INTO refeicoes (id, nome, horario, lembrete, arquivada) VALUES (7, 'Merenda', '15:00', 0, 0)")
            db.version = 1
        }
        val banco = BancoDados.configurar(Room.databaseBuilder(contexto, BancoDados::class.java, "antigo.db")).also { bancos += it }
        assertTrue(banco.refeicoes().observar().first().any { it.nome == "Merenda" })
        assertTrue(banco.treinos().listar().isEmpty())
    }

    @Test fun `relato de problema leva versao e aparelho`() =
        assertEquals("Problema no app Macros\n\nNão abre\n\nVersão ${BuildConfig.VERSION_NAME}, Samsung A54, Android 14", textoProblema(" Não abre ", "Samsung A54, Android 14"))

    @Test fun `treino aparece como desconto do que comeu`() {
        assertEquals("Comeu 2.000 − 200 dos treinos = saldo de 1.800 kcal", textoSaldo(2000.0, 200))
        assertEquals("Comeu 0 − 184 dos treinos = saldo de −184 kcal", textoSaldo(0.0, 184))
    }
}
