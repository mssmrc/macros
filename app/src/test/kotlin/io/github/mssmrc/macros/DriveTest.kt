package io.github.mssmrc.macros

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mssmrc.macros.dados.BancoDados
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.dados.drive.Acesso
import io.github.mssmrc.macros.dados.drive.BackupDrive
import io.github.mssmrc.macros.dados.drive.ContaGoogle
import io.github.mssmrc.macros.dados.drive.DriveCliente
import io.github.mssmrc.macros.dados.drive.ErroDrive
import io.github.mssmrc.macros.dados.drive.Http
import io.github.mssmrc.macros.dados.drive.MotivoDrive
import io.github.mssmrc.macros.dados.drive.PrecisaEntrar
import io.github.mssmrc.macros.dados.drive.RespostaHttp
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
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
import java.time.Instant
import java.time.LocalDate

/** Backup no Drive contra um Google de mentira: entrada, copia, celular novo e acesso que cai. */
@RunWith(AndroidJUnit4::class)
class DriveTest {
    @get:Rule val pasta = TemporaryFolder()

    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private val hoje = LocalDate.of(2026, 12, 29)
    private val bancos = mutableListOf<BancoDados>()
    private val perfil = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0)

    /** Guarda os arquivos na memoria e responde como a API v3. */
    private class DriveFalso : Http {
        class Arquivo(val id: String, val criado: Instant, val propriedades: String, val conteudo: String)
        val arquivos = mutableListOf<Arquivo>()
        val passesVencidos = mutableSetOf<String>()
        var falha: RespostaHttp? = null
        private var serie = 0

        override suspend fun pedir(metodo: String, url: String, token: String, tipo: String?, corpo: String?): RespostaHttp {
            if (token in passesVencidos) return RespostaHttp(401, "{}")
            falha?.let { return it }
            val id = url.substringAfter("/files/", "").substringBefore('?')
            return RespostaHttp(200, when {
                "/about" in url -> """{"user":{"emailAddress":"pessoa@exemplo.com"}}"""
                metodo == "POST" -> {
                    val (dados, conteudo) = corpo!!.split("--" + tipo!!.substringAfter("boundary=")).filter { "Content-Type" in it }.map { it.substringAfter("\r\n\r\n").removeSuffix("\r\n") }
                    val o = Json.parseToJsonElement(dados).jsonObject
                    assertTrue("appDataFolder" in o.getValue("parents").toString())
                    arquivos.add(0, Arquivo("id${++serie}", Instant.parse("2026-12-01T00:00:00Z").plusSeconds(serie * 86_400L), o.getValue("appProperties").toString(), conteudo))
                    """{"id":"id$serie"}"""
                }
                metodo == "DELETE" -> { arquivos.removeAll { it.id == id }; "" }
                id.isNotEmpty() -> arquivos.first { it.id == id }.conteudo
                else -> arquivos.joinToString(",", """{"files":[""", "]}") { """{"id":"${it.id}","createdTime":"${it.criado}","appProperties":${it.propriedades}}""" }
            })
        }
    }

    private class ContaFalsa(private val contexto: Context) : ContaGoogle {
        var liberado = true
        var passe = "passe1"
        var saiu: String? = null
        override suspend fun acesso() = if (liberado) Acesso.Liberado(passe) else
            Acesso.PedirPermissao(PendingIntent.getActivity(contexto, 0, Intent(), PendingIntent.FLAG_IMMUTABLE))
        override fun lerResposta(dados: Intent?): String { liberado = true; return passe }
        override suspend fun descartar(token: String) { passe = "passe2" }
        override suspend fun sair(email: String) { saiu = email }
    }

    private inner class Celular(nome: String, http: Http) {
        val conta = ContaFalsa(contexto)
        private val banco = BancoDados.configurar(Room.inMemoryDatabaseBuilder(contexto, BancoDados::class.java)).also { bancos += it }
        val dep = Dependencias(
            contexto, banco, Preferencias(PreferenceDataStoreFactory.create { pasta.root.resolve("$nome.preferences_pb") }), flowOf(hoje), conta, DriveCliente(http),
        )
        var agendado: Boolean? = null
        val drive = BackupDrive(conta, DriveCliente(http), dep.backup, dep.preferencias) { agendado = it }
    }

    @After fun fechar() = bancos.forEach { it.close() }

    @Test fun `celular novo recupera os dados so com a conta`() = runBlocking {
        val google = DriveFalso()
        val antigo = Celular("a", google)
        antigo.dep.perfil.salvar(perfil)
        antigo.dep.perfil.pesar(hoje, 80.4)
        assertTrue(antigo.drive.entrar().isEmpty())
        assertTrue(antigo.drive.fazerBackup())
        val estado = antigo.drive.estado.first()
        assertEquals("pessoa@exemplo.com", estado.email)
        assertTrue(estado.ligado && !estado.pausado && estado.ultimaCopia != null && antigo.agendado == true)

        val novo = Celular("b", google)
        novo.conta.liberado = false
        assertThrows(PrecisaEntrar::class.java) { runBlocking { novo.drive.entrar() } }
        assertFalse(novo.drive.estado.first().ligado)
        val copia = novo.drive.concluirEntrada(null).single()
        novo.drive.restaurar(copia)
        assertEquals(perfil, novo.dep.perfil.perfil.first())
        assertEquals(80.4, novo.dep.perfil.pesagens.first().single().kg, 0.0)
    }

    @Test fun `sem cadastro nao cria copia vazia`() = runBlocking {
        val google = DriveFalso()
        val c = Celular("a", google)
        c.drive.entrar()
        assertFalse(c.drive.fazerBackup())
        assertTrue(google.arquivos.isEmpty())
    }

    @Test fun `guarda as ultimas copias sem apagar as de outro celular`() = runBlocking {
        val google = DriveFalso()
        val antigo = Celular("a", google).also { it.dep.perfil.salvar(perfil); it.drive.fazerBackup() }
        val novo = Celular("b", google).also { it.dep.perfil.salvar(perfil) }
        repeat(BackupDrive.COPIAS + 3) { novo.drive.fazerBackup() }
        assertEquals(BackupDrive.COPIAS + 1, google.arquivos.size)
        val copias = novo.drive.copias()
        assertEquals("id${BackupDrive.COPIAS + 4}", copias.first().id)
        assertEquals(antigo.dep.preferencias.instalacao(), copias.last().instalacao)
    }

    @Test fun `passe vencido e trocado sem incomodar`() = runBlocking {
        val google = DriveFalso().apply { passesVencidos += "passe1" }
        val c = Celular("a", google).also { it.dep.perfil.salvar(perfil) }
        assertTrue(c.drive.fazerBackup())
        assertEquals(1, google.arquivos.size)
    }

    @Test fun `quando o acesso cai so o backup para`() = runBlocking {
        val c = Celular("a", DriveFalso()).also { it.dep.perfil.salvar(perfil); it.drive.entrar() }
        c.conta.liberado = false
        assertThrows(PrecisaEntrar::class.java) { runBlocking { c.drive.fazerBackup() } }
        assertTrue(c.drive.estado.first().pausado)
        assertEquals(perfil, c.dep.perfil.perfil.first())
        c.drive.concluirEntrada(null)
        assertFalse(c.drive.estado.first().pausado)
    }

    @Test fun `falhas viram o motivo certo`() = runBlocking {
        val google = DriveFalso()
        val c = Celular("a", google).also { it.dep.perfil.salvar(perfil); it.drive.entrar() }
        fun motivo(codigo: Int, corpo: String): MotivoDrive {
            google.falha = RespostaHttp(codigo, corpo)
            return assertThrows(ErroDrive::class.java) { runBlocking { c.drive.fazerBackup() } }.motivo
        }
        assertEquals(MotivoDrive.DRIVE_CHEIO, motivo(403, """{"reason":"storageQuotaExceeded"}"""))
        assertEquals(MotivoDrive.DRIVE_DESATIVADO, motivo(403, """{"reason":"accessNotConfigured"}"""))
        assertFalse(c.drive.estado.first().pausado)
        google.falha = RespostaHttp(503, "")
        assertThrows(IOException::class.java) { runBlocking { c.drive.fazerBackup() } }
        assertNull(c.drive.estado.first().ultimaCopia)
    }

    @Test fun `sair tira o acesso e mantem as copias`() = runBlocking {
        val google = DriveFalso()
        val c = Celular("a", google).also { it.dep.perfil.salvar(perfil); it.drive.entrar(); it.drive.fazerBackup() }
        c.drive.sair()
        assertEquals("pessoa@exemplo.com", c.conta.saiu)
        assertFalse(c.drive.estado.first().ligado)
        assertEquals(false, c.agendado)
        assertEquals(1, google.arquivos.size)
    }
}
