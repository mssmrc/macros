package io.github.mssmrc.macros

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mssmrc.macros.dados.BancoDados
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.dados.ia.Cofre
import io.github.mssmrc.macros.dados.ia.ErroIA
import io.github.mssmrc.macros.dados.ia.MotivoIA
import io.github.mssmrc.macros.dados.ia.ErroDasDuas
import io.github.mssmrc.macros.dados.ia.ProvedorIA
import io.github.mssmrc.macros.dados.ia.VagaIA
import io.github.mssmrc.macros.dados.rede.Rede
import io.github.mssmrc.macros.dados.rede.RespostaHttp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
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
import java.io.IOException
import java.time.LocalDate

/** Pedidos e respostas de cada IA e da base de produtos, com uma rede de mentira. */
@RunWith(AndroidJUnit4::class)
class IaTest {
    @get:Rule val pasta = TemporaryFolder()
    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private val banco = BancoDados.configurar(Room.inMemoryDatabaseBuilder(contexto, BancoDados::class.java))

    private object CofreDeTeste : Cofre {
        override fun trancar(texto: String) = texto.reversed()
        override fun abrir(trancado: String) = trancado.reversed()
    }

    private class RedeDeTeste(var resposta: RespostaHttp = RespostaHttp(200, "")) : Rede {
        var url = ""; var cabecalhos = emptyMap<String, String>(); var corpo = ""
        val esperas = mutableListOf<Int>()
        val porUrl = mutableMapOf<String, RespostaHttp>()
        var falhar: (String) -> IOException? = { null }
        override suspend fun pedir(metodo: String, url: String, cabecalhos: Map<String, String>, corpo: String?, esperaMs: Int): RespostaHttp {
            esperas += esperaMs; falhar(url)?.let { throw it }
            porUrl.entries.firstOrNull { it.key in url }?.let { return it.value }
            this.url = url; this.cabecalhos = cabecalhos; this.corpo = corpo.orEmpty()
            return resposta
        }
    }

    private val rede = RedeDeTeste()
    private val prefs = Preferencias(
        PreferenceDataStoreFactory.create { pasta.root.resolve("p.preferences_pb") }, PreferenceDataStoreFactory.create { pasta.root.resolve("c.preferences_pb") },
    )
    private val dep = Dependencias(contexto, banco, prefs, flowOf(LocalDate.of(2027, 1, 1)), cofre = CofreDeTeste, rede = rede)

    @After fun fechar() = banco.close()

    private fun motivo(acao: suspend () -> Unit) = assertThrows(ErroIA::class.java) { runBlocking { acao() } }.motivo
    private operator fun JsonElement.get(c: String) = jsonObject.getValue(c)
    private operator fun JsonElement.get(i: Int) = jsonArray[i]
    private val JsonElement.t get() = jsonPrimitive.content
    private fun texto(t: String) = JsonPrimitive(t).toString()

    private val comida = """{"itens":[{"numero":1,"nome":"x","gramas":90}]}"""

    @Test fun `cada IA recebe a foto no formato dela e devolve comida`() = runBlocking {
        val respostas = mapOf(
            ProvedorIA.GEMINI to """{"candidates":[{"content":{"parts":[{"text":"pensando","thought":true},{"text":${texto(comida)}}]}}]}""",
            ProvedorIA.DEEPSEEK to """{"choices":[{"message":{"content":${texto(comida)}}}]}""",
            ProvedorIA.GPT to """{"choices":[{"message":{"content":${texto(comida)}}}]}""",
            ProvedorIA.CLAUDE to """{"stop_reason":"end_turn","content":[{"type":"thinking","thinking":""},{"type":"text","text":${texto(comida)}}]}""",
        )
        for (p in ProvedorIA.entries) {
            dep.assistente.escolher(VagaIA.PRINCIPAL, p)
            dep.assistente.salvarChave(VagaIA.PRINCIPAL, p, " chave-$p ")
            rede.resposta = RespostaHttp(200, respostas.getValue(p))
            assertEquals(90.0, dep.assistente.comida("com feijão", "Zm90bw==").single().porcao.gramas, 0.0)
            assertTrue(rede.cabecalhos.values.any { it.removePrefix("Bearer ") == "chave-$p" })
            assertFalse("chave-$p" in rede.url)
            assertTrue("com feijão" in rede.corpo && "Zm90bw==" in rede.corpo)
        }
        dep.assistente.escolher(VagaIA.PRINCIPAL, ProvedorIA.GEMINI); rede.resposta = RespostaHttp(200, respostas.getValue(ProvedorIA.GEMINI))
        dep.assistente.comida("um ovo", null)
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent", rede.url)
        val corpo = Json.parseToJsonElement(rede.corpo)
        assertEquals("application/json", corpo["generationConfig"]["responseMimeType"].t)
        assertTrue("um ovo" in corpo["contents"][0]["parts"][0]["text"].t)
    }

    @Test fun `chave fica trancada e fora do backup`() = runBlocking {
        dep.assistente.salvarChave(VagaIA.PRINCIPAL, ProvedorIA.GEMINI, "segredo123")
        assertEquals("321oderges", prefs.ia.first().principal.chave)
        assertTrue(prefs.exportar().none { "iaChave" in it.key })
        dep.assistente.apagarChave(VagaIA.PRINCIPAL, ProvedorIA.GEMINI)
        assertFalse(prefs.ia.first().ligada)
        assertEquals(MotivoIA.SEM_CHAVE, motivo { dep.assistente.testar(VagaIA.PRINCIPAL) })
    }

    @Test fun `erros viram motivos claros`() = runBlocking {
        dep.assistente.salvarChave(VagaIA.PRINCIPAL, ProvedorIA.GEMINI, "k")
        fun com(codigo: Int, corpo: String = "{}") = motivo { rede.resposta = RespostaHttp(codigo, corpo); dep.assistente.testar(VagaIA.PRINCIPAL) }
        assertEquals(MotivoIA.CHAVE_RECUSADA, com(401))
        assertEquals(MotivoIA.CHAVE_RECUSADA, com(400, """{"error":{"message":"API key not valid. Please pass a valid API key."}}"""))
        assertEquals(MotivoIA.LIMITE, com(429)); assertEquals(MotivoIA.LIMITE, com(402))
        assertEquals(MotivoIA.MODELO_INVALIDO, com(404)); assertEquals(MotivoIA.FORA_DO_AR, com(503))
        assertEquals(MotivoIA.SEM_RESPOSTA, com(200, """{"promptFeedback":{"blockReason":"SAFETY"}}"""))
    }

    @Test fun `quando a principal falha, a reserva responde`() = runBlocking {
        val ia = dep.assistente
        val ok = RespostaHttp(200, """{"choices":[{"message":{"content":${texto(comida)}}}]}""")
        ia.salvarChave(VagaIA.PRINCIPAL, ProvedorIA.GEMINI, "g")
        ia.escolher(VagaIA.RESERVA, ProvedorIA.DEEPSEEK); ia.salvarChave(VagaIA.RESERVA, ProvedorIA.DEEPSEEK, "d")
        val trocas = mutableListOf<String>()
        suspend fun ler() = ia.comida("um ovo", null) { de, para -> trocas += "$de-$para" }.single().porcao.gramas

        // Erro do servico, demora e resposta sem sentido levam para a reserva.
        rede.resposta = ok
        for (ruim in listOf(RespostaHttp(503, "{}"), RespostaHttp(429, "{}"), RespostaHttp(401, "{}"), RespostaHttp(200, """{"candidates":[{"content":{"parts":[{"text":"oi"}]}}]}"""))) {
            rede.porUrl["googleapis"] = ruim
            assertEquals(90.0, ler(), 0.0)
        }
        assertEquals("Bearer d", rede.cabecalhos["Authorization"])
        rede.porUrl.clear(); rede.falhar = { if ("googleapis" in it) IOException("demorou") else null }; rede.esperas.clear()
        assertEquals(90.0, ler(), 0.0)
        assertEquals(List(5) { "GEMINI-DEEPSEEK" }, trocas)
        assertTrue(rede.esperas[0] < rede.esperas[1])
        assertEquals(MotivoIA.SEM_CONEXAO, prefs.ia.first().falha)

        // As duas falham: a pessoa ve os dois motivos, menos quando falta internet.
        rede.porUrl["deepseek"] = RespostaHttp(402, "{}")
        val erro = assertThrows(ErroDasDuas::class.java) { runBlocking { ler() } }
        assertEquals(listOf(ProvedorIA.GEMINI to MotivoIA.SEM_CONEXAO, ProvedorIA.DEEPSEEK to MotivoIA.LIMITE), erro.falhas)
        rede.falhar = { IOException("sem rede") }
        assertEquals(MotivoIA.SEM_CONEXAO, assertThrows(ErroIA::class.java) { runBlocking { ler() } }.also { assertFalse(it is ErroDasDuas) }.motivo)

        // Principal sem chave: a reserva responde direto.
        rede.falhar = { null }; rede.porUrl.clear(); trocas.clear()
        ia.apagarChave(VagaIA.PRINCIPAL, ProvedorIA.GEMINI)
        assertEquals(90.0, ler(), 0.0)
        assertTrue(trocas.isEmpty() && prefs.ia.first().falha == null)
    }

    @Test fun `reserva aproveita a chave salva e nao repete a principal`() = runBlocking {
        val ia = dep.assistente
        ia.salvarChave(VagaIA.PRINCIPAL, ProvedorIA.GEMINI, "g")
        assertNull(prefs.ia.first().reserva)
        ia.escolher(VagaIA.RESERVA, ProvedorIA.GEMINI)
        prefs.ia.first().let { assertTrue(it.reserva!!.chaveEmprestada && it.reservaRepetida); assertEquals(1, it.fila.size) }
        ia.escolherModelo(VagaIA.RESERVA, ProvedorIA.GEMINI, ProvedorIA.GEMINI.modelos.last())
        prefs.ia.first().let { assertEquals(2, it.fila.size); assertNull(it.principal.modelo) }
        ia.salvarChave(VagaIA.RESERVA, ProvedorIA.GEMINI, "outra")
        assertEquals(listOf("g", "artuo"), prefs.ia.first().fila.map { it.chave })
        assertTrue(prefs.exportar().none { "Chave" in it.key })
        ia.escolher(VagaIA.RESERVA, null)
        assertEquals(1, prefs.ia.first().fila.size)
    }

    @Test fun `codigo de barras pergunta so o codigo`() = runBlocking {
        rede.resposta = RespostaHttp(200, """{"product":{"product_name":"Aveia","nutriments":{"energy-kcal_100g":379,"proteins_100g":14}}}""")
        assertEquals("meu:ean-7891000100103", dep.produtos.buscar("7891000100103")!!.alimento.id)
        assertTrue(rede.url.startsWith("https://world.openfoodfacts.org/api/v2/product/7891000100103.json?fields="))
        rede.resposta = RespostaHttp(404, """{"status":0}""")
        assertNull(dep.produtos.buscar("7891000100103"))
    }
}
