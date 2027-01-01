package io.github.mssmrc.macros.dados.drive

import io.github.mssmrc.macros.dados.rede.RedeAndroid
import io.github.mssmrc.macros.dados.rede.RespostaHttp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.add
import java.io.IOException
import java.net.URLEncoder
import java.time.Instant

/** Uma copia guardada no Drive. [instalacao] separa as copias de cada celular. */
data class CopiaDrive(val id: String, val criadaEm: Instant, val aparelho: String, val instalacao: String)

/** Uma chamada HTTP. Separada do cliente para os testes usarem um Drive de mentira. */
fun interface Http {
    suspend fun pedir(metodo: String, url: String, token: String, tipo: String?, corpo: String?): RespostaHttp
}

object HttpAndroid : Http {
    override suspend fun pedir(metodo: String, url: String, token: String, tipo: String?, corpo: String?) =
        RedeAndroid.pedir(metodo, url, buildMap { put("Authorization", "Bearer $token"); if (tipo != null) put("Content-Type", tipo) }, corpo, ESPERA_MS)

    private const val ESPERA_MS = 90_000
}

/** O passe do Google venceu ou foi cancelado. */
class PasseVencido : Exception()

/** Fala com a API do Google Drive (v3), so na pasta escondida do app (appDataFolder). */
class DriveCliente(private val http: Http = HttpAndroid) {
    @Serializable private class Arquivo(val id: String, val createdTime: String = "", val appProperties: Map<String, String> = emptyMap())
    @Serializable private class Lista(val files: List<Arquivo> = emptyList())
    @Serializable private class Usuario(val emailAddress: String? = null)
    @Serializable private class Sobre(val user: Usuario? = null)

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun email(token: String): String? =
        json.decodeFromString(Sobre.serializer(), pedir("GET", "$API/about?fields=user(emailAddress)", token)).user?.emailAddress

    /** Da mais nova para a mais antiga. */
    suspend fun listar(token: String): List<CopiaDrive> {
        val campos = URLEncoder.encode("files(id,createdTime,appProperties)", "UTF-8")
        val corpo = pedir("GET", "$API/files?spaces=appDataFolder&orderBy=createdTime%20desc&pageSize=200&fields=$campos", token)
        return json.decodeFromString(Lista.serializer(), corpo).files.map {
            CopiaDrive(it.id, Instant.parse(it.createdTime), it.appProperties[APARELHO] ?: "outro celular", it.appProperties[INSTALACAO].orEmpty())
        }
    }

    suspend fun baixar(token: String, id: String): String = pedir("GET", "$API/files/$id?alt=media", token)

    suspend fun apagar(token: String, id: String) { pedir("DELETE", "$API/files/$id", token) }

    suspend fun criar(token: String, nome: String, conteudo: String, aparelho: String, instalacao: String) {
        val dados = buildJsonObject {
            put("name", nome)
            putJsonArray("parents") { add("appDataFolder") }
            // O Drive aceita ate 124 bytes por propriedade.
            putJsonObject("appProperties") { put(APARELHO, aparelho.take(40)); put(INSTALACAO, instalacao) }
        }
        // O separador nunca aparece no conteudo: em JSON, quebras de linha dentro de textos viram \n.
        val corpo = "--$SEPARADOR\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$dados\r\n" +
            "--$SEPARADOR\r\nContent-Type: application/json\r\n\r\n$conteudo\r\n--$SEPARADOR--\r\n"
        pedir("POST", "$ENVIO/files?uploadType=multipart&fields=id", token, "multipart/related; boundary=$SEPARADOR", corpo)
    }

    private suspend fun pedir(metodo: String, url: String, token: String, tipo: String? = null, corpo: String? = null): String {
        val r = http.pedir(metodo, url, token, tipo, corpo)
        when {
            r.codigo in 200..299 -> return r.corpo
            r.codigo == 401 -> throw PasseVencido()
            "storageQuotaExceeded" in r.corpo -> throw ErroDrive(MotivoDrive.DRIVE_CHEIO)
            "accessNotConfigured" in r.corpo || "SERVICE_DISABLED" in r.corpo -> throw ErroDrive(MotivoDrive.DRIVE_DESATIVADO)
            "insufficientPermissions" in r.corpo || "ACCESS_TOKEN_SCOPE_INSUFFICIENT" in r.corpo -> throw ErroDrive(MotivoDrive.SEM_PERMISSAO)
            // Limite de uso ou falha passageira do Google: vale tentar mais tarde.
            r.codigo == 429 || r.codigo >= 500 || "ateLimitExceeded" in r.corpo -> throw IOException("Drive respondeu ${r.codigo}")
            else -> throw ErroDrive(MotivoDrive.OUTRO, IOException("Drive respondeu ${r.codigo}"))
        }
    }

    private companion object {
        const val API = "https://www.googleapis.com/drive/v3"
        const val ENVIO = "https://www.googleapis.com/upload/drive/v3"
        const val SEPARADOR = "macros-backup-separador"
        const val APARELHO = "aparelho"
        const val INSTALACAO = "instalacao"
    }
}
