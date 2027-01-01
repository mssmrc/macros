package io.github.mssmrc.macros.dados.ia

import io.github.mssmrc.macros.dados.AlimentoRepositorio
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.dados.rede.Rede
import io.github.mssmrc.macros.dados.rede.RedeAndroid
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.ia.ComidaPorIA
import io.github.mssmrc.macros.nucleo.ia.PedidoIA
import io.github.mssmrc.macros.nucleo.ia.RespostaIAInvalida
import io.github.mssmrc.macros.nucleo.ia.RotuloPorIA
import kotlinx.coroutines.flow.first
import java.io.IOException

/** [prefixo] vai no nome das preferencias gravadas: nao mude. */
enum class VagaIA(internal val prefixo: String) { PRINCIPAL("ia"), RESERVA("iaReserva") }

/**
 * IA escolhida. [chave] esta trancada pelo [Cofre]; [modelo] nulo usa o padrao do provedor.
 * [chaveEmprestada]: a reserva usa a chave que a pessoa ja salvou para esse provedor na principal.
 */
data class AjusteIA(val provedor: ProvedorIA = ProvedorIA.GEMINI, val chave: String? = null, val modelo: String? = null, val chaveEmprestada: Boolean = false) {
    val ligada get() = chave != null
    val modeloEmUso get() = modelo ?: provedor.modelos.first()
    internal fun mesmaQue(o: AjusteIA) = provedor == o.provedor && chave == o.chave && modeloEmUso == o.modeloEmUso
}

/** [falha]: por que a principal falhou na ultima leitura, quando a reserva teve de assumir. */
data class IAs(val principal: AjusteIA = AjusteIA(), val reserva: AjusteIA? = null, val falha: MotivoIA? = null) {
    /** Tentar a mesma IA, com a mesma chave e o mesmo modelo, daria no mesmo erro. */
    val reservaRepetida get() = reserva != null && reserva.ligada && reserva.mesmaQue(principal)

    /** Na ordem em que o app tenta. Vazia sem nenhuma chave. */
    val fila get() = listOfNotNull(principal, reserva.takeIf { !reservaRepetida }).filter { it.ligada }
    val ligada get() = fila.isNotEmpty()
}

enum class MotivoIA { SEM_CHAVE, CHAVE_RECUSADA, MODELO_INVALIDO, LIMITE, SEM_RESPOSTA, FORA_DO_AR, SEM_CONEXAO }

open class ErroIA(val motivo: MotivoIA) : Exception(motivo.name)

/** A principal e a reserva falharam. */
class ErroDasDuas(val falhas: List<Pair<ProvedorIA, MotivoIA>>) : ErroIA(falhas.last().second)

/** Envia a foto ou o texto para a IA que a pessoa configurou. Nada e enviado sem ela pedir. */
class Assistente(private val preferencias: Preferencias, private val alimentos: AlimentoRepositorio, private val cofre: Cofre = CofreAndroid, private val rede: Rede = RedeAndroid) {
    val ajuste = preferencias.ia

    suspend fun escolher(vaga: VagaIA, provedor: ProvedorIA?) = preferencias.salvarProvedorIA(vaga, provedor)
    suspend fun salvarChave(vaga: VagaIA, provedor: ProvedorIA, chave: String) = gravarChave(vaga, provedor, cofre.trancar(chave.trim()))
    suspend fun apagarChave(vaga: VagaIA, provedor: ProvedorIA) = gravarChave(vaga, provedor, null)
    private suspend fun gravarChave(vaga: VagaIA, provedor: ProvedorIA, cifrada: String?) {
        preferencias.salvarChaveIA(vaga, provedor, cifrada)
        preferencias.salvarFalhaIA(null)
    }
    suspend fun escolherModelo(vaga: VagaIA, provedor: ProvedorIA, modelo: String?) =
        preferencias.salvarModeloIA(vaga, provedor, modelo?.trim()?.takeIf { it.isNotEmpty() && it != provedor.modelos.first() })

    /** Comida da foto (JPEG em base64) ou do texto. Lista vazia se a IA nao viu comida. */
    suspend fun comida(texto: String, fotoBase64: String?, aoTrocar: (de: ProvedorIA, para: ProvedorIA) -> Unit = { _, _ -> }): List<ItemComida> {
        val lista = alimentos.todos.first()
        return perguntar(ComidaPorIA.pedido(lista, texto.trim(), fotoBase64 != null), fotoBase64, aoTrocar) { ComidaPorIA.ler(it, lista) }
    }

    /** Nulo se a tabela da embalagem nao ficou legivel. */
    suspend fun rotulo(fotoBase64: String, aoTrocar: (de: ProvedorIA, para: ProvedorIA) -> Unit = { _, _ -> }): Alimento? =
        perguntar(RotuloPorIA.pedido(), fotoBase64, aoTrocar, RotuloPorIA::ler)

    /** Confere chave e modelo de uma das duas com um pedido minimo. */
    suspend fun testar(vaga: VagaIA) {
        val ias = ajuste.first()
        val a = if (vaga == VagaIA.PRINCIPAL) ias.principal else ias.reserva
        chamar(a ?: throw ErroIA(MotivoIA.SEM_CHAVE), PedidoIA("Responda só com JSON.", "Responda {\"ok\":true}."), null, ESPERA_MS)
        if (vaga == VagaIA.PRINCIPAL) preferencias.salvarFalhaIA(null)
    }

    /** Pergunta a principal e, se ela falhar por qualquer motivo, a reserva. */
    private suspend fun <T> perguntar(pedido: PedidoIA, foto: String?, aoTrocar: (ProvedorIA, ProvedorIA) -> Unit, ler: (String) -> T): T {
        val fila = ajuste.first().fila
        val falhas = mutableListOf<Pair<ProvedorIA, MotivoIA>>()
        fila.forEachIndexed { i, a ->
            val temOutra = i < fila.lastIndex
            if (i > 0) aoTrocar(fila[i - 1].provedor, a.provedor)
            val motivo = try {
                val lido = ler(chamar(a, pedido, foto, if (temOutra) ESPERA_COM_RESERVA_MS else ESPERA_MS))
                preferencias.salvarFalhaIA(falhas.firstOrNull()?.second)
                return lido
            } catch (e: ErroIA) { e.motivo } catch (_: RespostaIAInvalida) { MotivoIA.SEM_RESPOSTA } catch (_: IOException) { MotivoIA.SEM_CONEXAO }
            falhas += a.provedor to motivo
        }
        // As duas sem conexao: o problema e a internet do celular.
        throw when {
            falhas.isEmpty() -> ErroIA(MotivoIA.SEM_CHAVE)
            falhas.map { it.second }.distinct().size == 1 && (falhas.size == 1 || falhas[0].second == MotivoIA.SEM_CONEXAO) -> ErroIA(falhas[0].second)
            else -> ErroDasDuas(falhas)
        }
    }

    private suspend fun chamar(a: AjusteIA, pedido: PedidoIA, foto: String?, esperaMs: Int): String {
        val chave = a.chave?.let(cofre::abrir) ?: throw ErroIA(MotivoIA.SEM_CHAVE)
        val c = a.provedor.chamada(chave, a.modeloEmUso, pedido, foto)
        val r = rede.pedir("POST", c.url, c.cabecalhos, c.corpo.toString(), esperaMs)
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

    private companion object {
        const val ESPERA_MS = 90_000
        /** Com reserva, nao vale a pena esperar tanto pela principal. */
        const val ESPERA_COM_RESERVA_MS = 40_000
    }
}
