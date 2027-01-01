package io.github.mssmrc.macros.dados.rede

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class RespostaHttp(val codigo: Int, val corpo: String)

/** Uma chamada HTTP. Separada para os testes usarem respostas prontas. Lanca IOException sem rede. */
fun interface Rede {
    /** [esperaMs]: quanto aguardar pela resposta antes de desistir. */
    suspend fun pedir(metodo: String, url: String, cabecalhos: Map<String, String>, corpo: String?, esperaMs: Int): RespostaHttp
}

object RedeAndroid : Rede {
    override suspend fun pedir(metodo: String, url: String, cabecalhos: Map<String, String>, corpo: String?, esperaMs: Int) = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = metodo
            c.connectTimeout = 20_000
            c.readTimeout = esperaMs
            cabecalhos.forEach(c::setRequestProperty)
            if (corpo != null) {
                c.doOutput = true
                c.outputStream.use { it.write(corpo.toByteArray()) }
            }
            val codigo = c.responseCode
            val fluxo = if (codigo < 400) c.inputStream else c.errorStream
            RespostaHttp(codigo, fluxo?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty())
        } finally {
            c.disconnect()
        }
    }
}
