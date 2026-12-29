package io.github.mssmrc.macros.dados.drive

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await
import java.io.IOException

sealed interface Acesso {
    data class Liberado(val token: String) : Acesso

    /** O Google precisa mostrar uma tela: primeira entrada ou permissao retirada. */
    data class PedirPermissao(val tela: PendingIntent) : Acesso
}

enum class MotivoDrive { SEM_PERMISSAO, CANCELADO, APP_SEM_CADASTRO, DRIVE_DESATIVADO, DRIVE_CHEIO, SEM_GOOGLE_PLAY, OUTRO }

class ErroDrive(val motivo: MotivoDrive, causa: Throwable? = null) : Exception(motivo.name, causa)

/** Entrada com a conta Google. O app recebe so um passe de uma hora; a senha nunca passa por aqui. */
interface ContaGoogle {
    suspend fun acesso(): Acesso
    /** Le a resposta da tela aberta por [Acesso.PedirPermissao] e devolve o passe. */
    fun lerResposta(dados: Intent?): String
    suspend fun descartar(token: String)
    suspend fun sair(email: String)
}

/**
 * Usa o Google Play Services. O Google reconhece o app pelo nome do pacote e pela assinatura,
 * cadastrados no Google Cloud (docs/google-drive.md), por isso nao ha chave no codigo.
 */
class ContaGooglePlay(contexto: Context) : ContaGoogle {
    private val cliente = Identity.getAuthorizationClient(contexto)
    private val escopos = listOf(Scope(ESCOPO))

    override suspend fun acesso(): Acesso = traduzirErros {
        val r = cliente.authorize(AuthorizationRequest.builder().setRequestedScopes(escopos).build()).await()
        val tela = r.pendingIntent
        if (r.hasResolution() && tela != null) Acesso.PedirPermissao(tela) else Acesso.Liberado(token(r))
    }

    override fun lerResposta(dados: Intent?): String = try {
        token(cliente.getAuthorizationResultFromIntent(dados))
    } catch (e: ApiException) {
        throw traduzir(e)
    }

    override suspend fun descartar(token: String) = traduzirErros<Unit> {
        cliente.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
    }

    override suspend fun sair(email: String) = traduzirErros<Unit> {
        cliente.revokeAccess(RevokeAccessRequest.builder().setAccount(Account(email, "com.google")).setScopes(escopos).build()).await()
    }

    private fun token(r: AuthorizationResult): String =
        r.accessToken?.takeIf { ESCOPO in r.grantedScopes } ?: throw ErroDrive(MotivoDrive.SEM_PERMISSAO)

    private suspend fun <T> traduzirErros(tarefa: suspend () -> T): T = try { tarefa() } catch (e: ApiException) { throw traduzir(e) }

    private fun traduzir(e: ApiException): Exception = when {
        // 28444: o Google nao achou este pacote com esta assinatura.
        e.statusCode == CommonStatusCodes.DEVELOPER_ERROR || "28444" in e.message.orEmpty() -> ErroDrive(MotivoDrive.APP_SEM_CADASTRO, e)
        e.statusCode == CommonStatusCodes.NETWORK_ERROR || e.statusCode == CommonStatusCodes.TIMEOUT -> IOException(e)
        e.statusCode == CommonStatusCodes.CANCELED -> ErroDrive(MotivoDrive.CANCELADO, e)
        e.statusCode in SEM_PLAY -> ErroDrive(MotivoDrive.SEM_GOOGLE_PLAY, e)
        else -> ErroDrive(MotivoDrive.OUTRO, e)
    }

    private companion object {
        /** So a pasta escondida do proprio app. O app nao enxerga os outros arquivos do Drive. */
        const val ESCOPO = "https://www.googleapis.com/auth/drive.appdata"
        val SEM_PLAY = setOf(
            ConnectionResult.SERVICE_MISSING, ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED,
            ConnectionResult.SERVICE_DISABLED, ConnectionResult.SERVICE_INVALID, CommonStatusCodes.API_NOT_CONNECTED,
        )
    }
}
