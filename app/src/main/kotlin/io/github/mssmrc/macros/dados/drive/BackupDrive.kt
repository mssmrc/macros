package io.github.mssmrc.macros.dados.drive

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import io.github.mssmrc.macros.dados.BackupRepositorio
import io.github.mssmrc.macros.dados.DestinoBackup
import io.github.mssmrc.macros.dados.Preferencias
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

data class EstadoDrive(
    val ligado: Boolean = false,
    val email: String? = null,
    val ultimaCopia: Instant? = null,
    /** O acesso caiu e so volta quando a pessoa entrar de novo. */
    val pausado: Boolean = false,
)

/** Precisa abrir uma tela do Google antes de continuar. */
class PrecisaEntrar(val tela: PendingIntent) : Exception()

/**
 * Backup na pasta escondida do app no Drive da pessoa. O app continua inteiro sem ele:
 * se o acesso cair, so o backup fica parado ([EstadoDrive.pausado]).
 */
class BackupDrive(
    private val conta: ContaGoogle,
    private val drive: DriveCliente,
    private val backup: BackupRepositorio,
    private val preferencias: Preferencias,
    private val agendar: (ligado: Boolean) -> Unit,
) {
    val estado = preferencias.drive
    private val umPorVez = Mutex()

    /** Liga o backup e devolve as copias que ja existem. Lanca [PrecisaEntrar] quando falta a tela do Google. */
    suspend fun entrar(): List<CopiaDrive> = comPasse(::ligar)

    /** Continua [entrar] com a resposta da tela do Google. */
    suspend fun concluirEntrada(dados: Intent?): List<CopiaDrive> = ligar(conta.lerResposta(dados))

    private suspend fun ligar(token: String): List<CopiaDrive> {
        val copias = drive.listar(token)
        preferencias.ligarDrive(drive.email(token))
        agendar(true)
        return copias
    }

    suspend fun copias(): List<CopiaDrive> = comPasse(drive::listar)

    /** Falso quando ainda nao ha nada para guardar (cadastro nao terminado). */
    suspend fun fazerBackup(): Boolean {
        if (preferencias.perfil.first() == null) return false
        val instalacao = preferencias.instalacao()
        umPorVez.withLock {
            comPasse { token ->
                backup.exportar(object : DestinoBackup {
                    override suspend fun gravar(conteudo: String) =
                        drive.criar(token, "macros-${LocalDate.now()}.json", conteudo, Build.MODEL.orEmpty(), instalacao)
                    override suspend fun ler() = throw UnsupportedOperationException()
                })
                preferencias.salvarCopiaNoDrive(Instant.now())
                apagarAntigas(token, instalacao)
            }
        }
        return true
    }

    suspend fun restaurar(copia: CopiaDrive) = comPasse { token ->
        backup.restaurar(object : DestinoBackup {
            override suspend fun gravar(conteudo: String) = throw UnsupportedOperationException()
            override suspend fun ler() = drive.baixar(token, copia.id)
        })
    }

    /** Para o backup e tira o acesso do app. As copias continuam no Drive. */
    suspend fun sair() {
        val email = estado.first().email
        agendar(false)
        preferencias.desligarDrive()
        // Sem internet o Google nao fica sabendo, mas neste celular o app ja parou de usar a conta.
        if (email != null) try { conta.sair(email) } catch (_: IOException) {} catch (_: ErroDrive) {}
    }

    /** So mexe nas copias deste celular: as de outro podem ser a unica chance de recuperar os dados. */
    private suspend fun apagarAntigas(token: String, instalacao: String) = try {
        drive.listar(token).filter { it.instalacao == instalacao }.drop(COPIAS).forEach { drive.apagar(token, it.id) }
    } catch (_: IOException) {
        // A copia nova ja esta salva; a limpeza fica para a proxima vez.
    } catch (_: ErroDrive) {
    }

    private suspend fun <T> comPasse(tarefa: suspend (String) -> T): T = try {
        val token = passe()
        try { tarefa(token) } catch (_: PasseVencido) {
            conta.descartar(token)
            try { tarefa(passe()) } catch (_: PasseVencido) { throw ErroDrive(MotivoDrive.SEM_PERMISSAO) }
        }
    } catch (e: PrecisaEntrar) {
        preferencias.pausarDrive()
        throw e
    } catch (e: ErroDrive) {
        if (e.motivo == MotivoDrive.SEM_PERMISSAO) preferencias.pausarDrive()
        throw e
    }

    private suspend fun passe(): String = when (val a = conta.acesso()) {
        is Acesso.Liberado -> a.token
        is Acesso.PedirPermissao -> throw PrecisaEntrar(a.tela)
    }

    companion object {
        /** Copias guardadas por celular. */
        const val COPIAS = 10
    }
}
