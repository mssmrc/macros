package io.github.mssmrc.macros.dados.ia

import io.github.mssmrc.macros.dados.AlimentoRepositorio
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.dados.rede.Rede
import io.github.mssmrc.macros.dados.rede.RedeAndroid
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.ia.ComidaPorIA
import io.github.mssmrc.macros.nucleo.ia.PedidoIA
import io.github.mssmrc.macros.nucleo.ia.RotuloPorIA
import kotlinx.coroutines.flow.first
import java.io.IOException

/** IA escolhida. [chave] esta trancada pelo [Cofre]; [modelo] nulo usa o padrao do provedor. */
data class AjusteIA(val provedor: ProvedorIA = ProvedorIA.GEMINI, val chave: String? = null, val modelo: String? = null) {
    val ligada get() = chave != null
    val modeloEmUso get() = modelo ?: provedor.modelos.first()
}

enum class MotivoIA { SEM_CHAVE, CHAVE_RECUSADA, MODELO_INVALIDO, LIMITE, SEM_RESPOSTA, FORA_DO_AR }

class ErroIA(val motivo: MotivoIA) : Exception(motivo.name)

/** Envia a foto ou o texto para a IA que a pessoa configurou. Nada e enviado sem ela pedir. */
class Assistente(private val preferencias: Preferencias, private val alimentos: AlimentoRepositorio, private val cofre: Cofre = CofreAndroid, private val rede: Rede = RedeAndroid) {
    val ajuste = preferencias.ia

    suspend fun escolher(provedor: ProvedorIA) = preferencias.salvarProvedorIA(provedor)
    suspend fun salvarChave(provedor: ProvedorIA, chave: String) = preferencias.salvarChaveIA(provedor, cofre.trancar(chave.trim()))
    suspend fun apagarChave(provedor: ProvedorIA) = preferencias.salvarChaveIA(provedor, null)
    suspend fun escolherModelo(provedor: ProvedorIA, modelo: String?) = preferencias.salvarModeloIA(provedor, modelo?.trim()?.takeIf { it.isNotEmpty() && it != provedor.modelos.first() })

    /** Comida da foto (JPEG em base64) ou do texto. Lista vazia se a IA nao viu comida. */
    suspend fun comida(texto: String, fotoBase64: String?): List<ItemComida> {
        val lista = alimentos.todos.first()
        return ComidaPorIA.ler(perguntar(ComidaPorIA.pedido(lista, texto.trim(), fotoBase64 != null), fotoBase64), lista)
    }

    /** Nulo se a tabela da embalagem nao ficou legivel. */
    suspend fun rotulo(fotoBase64: String): Alimento? = RotuloPorIA.ler(perguntar(RotuloPorIA.pedido(), fotoBase64))

    /** Confere chave e modelo com um pedido minimo. */
    suspend fun testar() { perguntar(PedidoIA("Responda só com JSON.", "Responda {\"ok\":true}."), null) }

    private suspend fun perguntar(pedido: PedidoIA, foto: String?): String {
        val a = ajuste.first()
        val chave = a.chave?.let(cofre::abrir) ?: throw ErroIA(MotivoIA.SEM_CHAVE)
        val c = a.provedor.chamada(chave, a.modeloEmUso, pedido, foto)
        val r = rede.pedir("POST", c.url, c.cabecalhos, c.corpo.toString())
        if (r.codigo in 200..299) return a.provedor.texto(r) ?: throw ErroIA(MotivoIA.SEM_RESPOSTA)
        throw when {
            r.codigo == 401 || r.codigo == 403 || "API_KEY_INVALID" in r.corpo || "API key not valid" in r.corpo -> ErroIA(MotivoIA.CHAVE_RECUSADA)
            // 402: conta sem saldo na DeepSeek.
            r.codigo == 429 || r.codigo == 402 || "credit balance" in r.corpo -> ErroIA(MotivoIA.LIMITE)
            r.codigo == 404 || r.codigo == 400 -> ErroIA(MotivoIA.MODELO_INVALIDO)
            r.codigo >= 500 -> ErroIA(MotivoIA.FORA_DO_AR)
            else -> IOException("A IA respondeu ${r.codigo}")
        }
    }
}
