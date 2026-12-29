package io.github.mssmrc.macros.dados.versao

import io.github.mssmrc.macros.BuildConfig
import io.github.mssmrc.macros.dados.Preferencias
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import java.time.Instant

/** O que o app lembra sobre versoes. [dispensada] e a que a pessoa mandou nao mostrar mais. */
data class EstadoVersao(val ultima: String? = null, val conferidaEm: Instant? = null, val dispensada: String? = null)

/** Baixa um texto da internet. Separado para os testes. Lanca IOException sem rede ou sem resposta boa. */
fun interface Pagina { suspend fun ler(url: String): String }

object PaginaAndroid : Pagina {
    override suspend fun ler(url: String): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            if (c.responseCode != 200) throw IOException("Resposta ${c.responseCode}")
            c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            c.disconnect()
        }
    }
}

/**
 * Descobre se ha versao nova nos lancamentos do GitHub. O app so avisa: quem baixa e instala e a pessoa.
 * Como publicar uma versao esta em docs/manutencao.md.
 */
class Versoes(private val preferencias: Preferencias, private val pagina: Pagina = PaginaAndroid, private val instalada: String = BuildConfig.VERSION_NAME) {
    @Serializable private class Lancamento(val tag_name: String)

    private val json = Json { ignoreUnknownKeys = true }

    /** Versao nova que ainda deve ser mostrada, como "0.5.0". */
    val nova: Flow<String?> = preferencias.versao.map { e -> e.ultima?.takeIf { maisNova(it, instalada) && it != e.dispensada } }

    /** Uma vez por dia, sem incomodar se a internet falhar. */
    suspend fun conferirSePassouTempo(agora: Instant = Instant.now()) {
        val antes = preferencias.versao.first().conferidaEm
        if (antes != null && Duration.between(antes, agora).abs() < ESPERA) return
        try { conferir(agora) } catch (_: IOException) { }
    }

    /** Devolve a versao nova, ou nulo se a instalada ja e a ultima. */
    suspend fun conferir(agora: Instant = Instant.now()): String? {
        val ultima = try {
            json.decodeFromString(Lancamento.serializer(), pagina.ler(CONSULTA)).tag_name.removePrefix("v")
        } catch (e: IllegalArgumentException) {
            throw IOException(e)
        }
        preferencias.salvarVersao(ultima, agora)
        return ultima.takeIf { maisNova(it, instalada) }
    }

    suspend fun dispensar(versao: String) = preferencias.dispensarVersao(versao)

    companion object {
        private const val REPOSITORIO = "mssmrc/macros"
        private const val CONSULTA = "https://api.github.com/repos/$REPOSITORIO/releases/latest"

        /** Sempre aponta para o APK mais novo: e tambem o link para mandar a quem vai instalar. */
        const val BAIXAR = "https://github.com/$REPOSITORIO/releases/latest/download/macros.apk"
        private val ESPERA = Duration.ofHours(20)

        /** Compara numero a numero: 0.10.0 e mais nova que 0.9.2. Texto fora do padrao nunca e. */
        internal fun maisNova(a: String, b: String): Boolean {
            fun partes(v: String): List<Int>? = v.split('.').map { it.toIntOrNull() ?: return null }
            val x = partes(a) ?: return false
            val y = partes(b) ?: return false
            for (i in 0 until maxOf(x.size, y.size)) (x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }).let { if (it != 0) return it > 0 }
            return false
        }
    }
}
