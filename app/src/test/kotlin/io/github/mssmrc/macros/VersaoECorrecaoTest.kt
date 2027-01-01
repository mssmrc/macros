package io.github.mssmrc.macros

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mssmrc.macros.dados.BancoDados
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.dados.versao.Versoes
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.perfil.Atividade
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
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
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/** Aviso de versao nova, com um GitHub de mentira, e a correcao da meta do banco ate o perfil. */
@RunWith(AndroidJUnit4::class)
class VersaoECorrecaoTest {
    @get:Rule val pasta = TemporaryFolder()

    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private val hoje = LocalDate.of(2027, 2, 1)
    private val agora = Instant.parse("2027-02-01T12:00:00Z")
    private val prefs by lazy { Preferencias(PreferenceDataStoreFactory.create { pasta.root.resolve("a.preferences_pb") }) }
    private val banco by lazy { BancoDados.configurar(Room.inMemoryDatabaseBuilder(contexto, BancoDados::class.java)) }
    private var leituras = 0
    private var resposta: () -> String = { """{"tag_name":"v0.10.0","name":"x"}""" }
    private val versoes by lazy { Versoes(prefs, { leituras++; resposta() }, "0.9.2") }

    @After fun fechar() = banco.close()

    @Test fun `compara versoes por numero`() {
        assertTrue(Versoes.maisNova("0.10.0", "0.9.2"))
        assertTrue(Versoes.maisNova("1.0", "0.9.9"))
        assertFalse(Versoes.maisNova("0.9.2", "0.9.2"))
        assertFalse(Versoes.maisNova("0.9", "0.9.0"))
        assertFalse(Versoes.maisNova("teste", "0.9.0"))
    }

    @Test fun `avisa uma vez por dia e respeita o agora nao`() = runBlocking {
        versoes.conferirSePassouTempo(agora)
        versoes.conferirSePassouTempo(agora.plusSeconds(3600))
        assertEquals(1, leituras)
        assertEquals("0.10.0", versoes.nova.first())
        versoes.dispensar("0.10.0")
        assertNull(versoes.nova.first())
        resposta = { """{"tag_name":"v0.11.0"}""" }
        versoes.conferirSePassouTempo(agora.plusSeconds(90_000))
        assertEquals("0.11.0", versoes.nova.first())
        // Depois de instalar, o aviso some sozinho.
        assertNull(Versoes(prefs, { "" }, "0.11.0").nova.first())
    }

    @Test fun `sem internet ou com resposta estranha nada acontece`() = runBlocking {
        resposta = { throw IOException() }
        versoes.conferirSePassouTempo(agora)
        resposta = { "<html>" }
        versoes.conferirSePassouTempo(agora)
        assertNull(versoes.nova.first())
        assertThrows(IOException::class.java) { runBlocking { versoes.conferir(agora) } }
        assertEquals(3, leituras)
    }

    @Test fun `quem perde peso mais rapido recebe meta maior e pode desfazer`() = runBlocking {
        val dep = Dependencias(contexto, banco, prefs, flowOf(hoje))
        val perfil = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, 22.0)
        dep.perfil.salvar(perfil)
        for (i in 0..28 step 2) dep.perfil.pesar(hoje.minusDays(28L - i), 80.0 - i * 0.08)
        val comida = Alimento("meu:1", "Comida", Alimento.GRUPO_USUARIO, Nutrientes(2000.0, 100.0, 250.0, 60.0), medidas = listOf(Medida("dia", 100.0)))
        for (i in 1L..20L) dep.diario.adicionar(hoje.minusDays(i), 1, listOf(ItemComida.de(comida, Porcao(1.0, comida.medidas.first()))))

        val sugestao = dep.correcao.situacao.first()!!.sugestao!!
        val antes = dep.perfil.metas.first()!!.metas.kcal
        assertEquals(antes, sugestao.metaAtual)
        assertTrue(sugestao.metaNova > antes)
        dep.correcao.aceitar(sugestao)
        assertEquals(sugestao.metaNova, dep.perfil.metas.first()!!.metas.kcal)
        assertNull(dep.correcao.situacao.first()!!.sugestao)
        // Mudou a rotina: a correcao antiga nao vale mais.
        dep.perfil.salvar(dep.perfil.perfil.first()!!.copy(atividade = Atividade.LEVE))
        assertEquals(0, dep.perfil.perfil.first()!!.ajusteKcal)
        dep.perfil.salvar(perfil)
        dep.correcao.adiar()
        assertNull(dep.correcao.situacao.first()!!.sugestao)
        assertEquals(antes, dep.perfil.metas.first()!!.metas.kcal)
    }

    @Test fun `gordura da fita so entra no perfil se a pessoa aceitar`() = runBlocking {
        val dep = Dependencias(contexto, banco, prefs, flowOf(hoje))
        dep.perfil.salvar(Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, 27.0))
        for (i in 0L..4L) {
            dep.perfil.pesar(hoje.minusDays(7 * i), 85.0)
            dep.perfil.medir(hoje.minusDays(7 * i), mapOf(ParteCorpo.CINTURA to 88.0, ParteCorpo.PESCOCO to 38.0))
        }
        assertEquals(5, dep.corpo.composicao.first()!!.pontos.size)
        val s = dep.corpo.sugestao.first()!!
        assertEquals(27.0, dep.perfil.perfil.first()!!.gorduraPct!!, 0.0)
        dep.corpo.adiar()
        assertNull(dep.corpo.sugestao.first())
        // Quatro semanas depois a pergunta pode voltar, mas as medidas ja estao velhas.
        assertNull(Dependencias(contexto, banco, prefs, flowOf(hoje.plusDays(28))).corpo.sugestao.first())
        prefs.salvarGorduraAdiada(hoje.minusDays(28))
        assertEquals(s, dep.corpo.sugestao.first())
        dep.corpo.aceitar(s)
        assertEquals(19.0, dep.perfil.perfil.first()!!.gorduraPct!!, 0.0)
        assertEquals(s.metaNova, dep.perfil.metas.first()!!.metas.kcal)
        assertNull(dep.corpo.sugestao.first())
    }
}
