package io.github.mssmrc.macros.ui.ajustes

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.ArquivoLocal
import io.github.mssmrc.macros.dados.drive.CopiaDrive
import io.github.mssmrc.macros.dados.drive.ErroDrive
import io.github.mssmrc.macros.dados.drive.EstadoDrive
import io.github.mssmrc.macros.dados.drive.MotivoDrive
import io.github.mssmrc.macros.dados.drive.PrecisaEntrar
import io.github.mssmrc.macros.nucleo.backup.BackupInvalido
import io.github.mssmrc.macros.ui.comoEstado
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class BackupModelo(private val dep: Dependencias) : ViewModel() {
    val ultimo = dep.preferencias.ultimoBackup.comoEstado(this, null)
    val drive = dep.drive.estado.comoEstado(this, EstadoDrive())
    val temPerfil = dep.perfil.perfil.map { it != null }.comoEstado(this, false)
    val mensagem = MutableStateFlow<String?>(null)
    val ocupado = MutableStateFlow(false)

    /** Copias para a pessoa escolher. Nulo quando a lista esta fechada. */
    val copias = MutableStateFlow<List<CopiaDrive>?>(null)

    /** Tela do Google que precisa abrir agora. */
    val telaGoogle = MutableStateFlow<PendingIntent?>(null)

    fun exportar(contexto: Context, uri: Uri) = tentar("Backup salvo.", ERRO_ARQUIVO) { dep.backup.exportar(ArquivoLocal(contexto.applicationContext, uri)) }

    fun restaurar(contexto: Context, uri: Uri) = tentar("Backup restaurado.", ERRO_ARQUIVO) {
        ateOFim { dep.backup.restaurar(ArquivoLocal(contexto.applicationContext, uri)) }
    }

    /** Alguns aparelhos simplificados vem sem o seletor de arquivos do Android. */
    fun abrirSeletor(abrir: () -> Unit) = try {
        abrir()
    } catch (e: ActivityNotFoundException) {
        mensagem.value = "Este celular não tem um app de arquivos. Instale o app Files, do Google, e tente de novo."
    }

    fun entrar() = tentar(null, ERRO_REDE) { aoEntrar(dep.drive.entrar()) }

    fun respostaDoGoogle(dados: Intent?) = tentar(null, ERRO_REDE) { aoEntrar(dep.drive.concluirEntrada(dados)) }

    /**
     * Celular novo costuma ter copia antiga no Drive: oferece antes de qualquer outra coisa.
     * Quem ja tem dados aqui e so voltou a entrar segue direto para uma copia nova.
     */
    private suspend fun aoEntrar(existentes: List<CopiaDrive>) {
        val daqui = dep.preferencias.instalacao()
        val temPerfil = dep.perfil.perfil.first() != null
        if (existentes.isNotEmpty() && (!temPerfil || existentes.none { it.instalacao == daqui })) {
            copias.value = existentes
            mensagem.value = "Conta conectada. Encontramos backup no seu Drive."
        } else if (temPerfil) {
            dep.drive.fazerBackup()
            mensagem.value = "Conta conectada e backup salvo no seu Drive."
        } else {
            mensagem.value = "Conta conectada. Ainda não há backup no seu Drive: volte e faça o cadastro."
        }
    }

    fun salvarNoDrive() = tentar("Backup salvo no seu Drive.", ERRO_REDE) { dep.drive.fazerBackup() }

    fun verCopias() = tentar(null, ERRO_REDE) {
        copias.value = dep.drive.copias().ifEmpty { mensagem.value = "Ainda não há backup no seu Drive."; null }
    }

    fun restaurar(copia: CopiaDrive) = tentar("Backup restaurado.", ERRO_REDE) {
        copias.value = null
        ateOFim { dep.drive.restaurar(copia) }
    }

    /** No primeiro uso esta tela fecha assim que o perfil volta; sem isto, os lembretes nao seriam religados. */
    private suspend fun ateOFim(restaurar: suspend () -> Unit) = withContext(NonCancellable) {
        restaurar()
        dep.lembretes.reagendar()
    }

    fun sair() = tentar("Você saiu da conta Google. As cópias continuam no seu Drive.", ERRO_REDE) { dep.drive.sair() }

    private fun tentar(sucesso: String?, semAcesso: String, tarefa: suspend () -> Unit) {
        if (ocupado.value) return
        ocupado.value = true
        mensagem.value = null
        viewModelScope.launch {
            try {
                tarefa()
                sucesso?.let { mensagem.value = it }
            } catch (e: PrecisaEntrar) {
                telaGoogle.value = e.tela
            } catch (e: ErroDrive) {
                mensagem.value = texto(e.motivo)
            } catch (e: BackupInvalido) {
                mensagem.value = e.message
            } catch (e: IOException) {
                mensagem.value = semAcesso
            } catch (e: SecurityException) {
                mensagem.value = "O Android não permitiu o acesso. Tente de novo."
            } finally {
                ocupado.value = false
            }
        }
    }

    private companion object {
        const val ERRO_ARQUIVO = "Não foi possível acessar o arquivo. Tente outro local."
        const val ERRO_REDE = "Sem conexão com o Google. Confira a internet e tente de novo."

        fun texto(m: MotivoDrive) = when (m) {
            MotivoDrive.SEM_PERMISSAO -> "O Google não liberou o acesso ao Drive. Entre de novo e aceite a permissão."
            MotivoDrive.CANCELADO -> "A entrada não foi concluída. Você pode tentar de novo quando quiser."
            MotivoDrive.APP_SEM_CADASTRO -> "O Google ainda não reconhece este app. O cadastro no Google Cloud pode estar incompleto ou levar alguns minutos para valer."
            MotivoDrive.DRIVE_DESATIVADO -> "O acesso ao Drive ainda não foi ativado no Google Cloud deste app."
            MotivoDrive.DRIVE_CHEIO -> "Seu Google Drive está cheio. Libere espaço e tente de novo."
            MotivoDrive.SEM_GOOGLE_PLAY -> "Este celular não tem o Google Play Services atualizado. Use o backup em arquivo."
            MotivoDrive.OUTRO -> "O Google recusou o pedido. Tente de novo mais tarde."
        }
    }
}
