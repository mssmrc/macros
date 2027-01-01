package io.github.mssmrc.macros.ui.leitura

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.ia.IAs
import io.github.mssmrc.macros.dados.ia.ErroIA
import io.github.mssmrc.macros.dados.ia.Fotos
import io.github.mssmrc.macros.dados.ia.MotivoIA
import io.github.mssmrc.macros.dados.ia.ErroDasDuas
import io.github.mssmrc.macros.dados.ia.ProvedorIA
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.CodigoBarras
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.ui.comoEstado
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/** O que uma leitura trouxe. A tela usa e chama [LeituraModelo.usada]. */
sealed interface Leitura {
    class Comida(val itens: List<ItemComida>) : Leitura
    /** [salvo]: ja esta nos alimentos da pessoa. Senao, abre o cadastro para ela conferir. */
    class Produto(val alimento: Alimento, val aviso: String, val salvo: Boolean) : Leitura
}

data class EstadoLeitura(val ocupado: Boolean = false, val erro: String? = null, val foto: String? = null, val andamento: String? = null, val pronta: Leitura? = null)

/** Foto, texto, rotulo e codigo de barras, para as telas que recebem comida. */
class LeituraModelo(private val dep: Dependencias) : ViewModel() {
    val ia = dep.assistente.ajuste.comoEstado(this, IAs())
    val estado = MutableStateFlow(EstadoLeitura())
    private var trabalho: Job? = null

    fun fotografada(contexto: Context, uri: Uri) = trabalhar {
        val foto = try { Fotos.preparar(contexto.applicationContext, uri) } catch (_: IOException) { null } finally { Fotos.apagar(contexto.applicationContext) }
        estado.update { it.copy(foto = foto, erro = if (foto == null) "Não foi possível abrir essa foto. Tente outra." else null) }
    }

    fun tirarFoto() = estado.update { it.copy(foto = null) }

    fun reconhecerComida(texto: String) = trabalhar {
        val itens = dep.assistente.comida(texto, estado.value.foto, ::avisarTroca)
        estado.update { if (itens.isEmpty()) it.copy(erro = "A IA não encontrou comida. Tente outra foto ou descreva melhor.") else it.copy(pronta = Leitura.Comida(itens)) }
    }

    /** [atual]: alimento ja aberto no cadastro, de quem o id e o nome sao mantidos. */
    fun lerRotulo(atual: Alimento?) = trabalhar {
        val lido = estado.value.foto?.let { dep.assistente.rotulo(it, ::avisarTroca) }
        estado.update {
            if (lido == null) it.copy(erro = "Não deu para ler a tabela. Chegue mais perto, com boa luz e sem reflexo.")
            else it.copy(pronta = Leitura.Produto(lido.copy(id = atual?.id.orEmpty(), nome = atual?.nome?.ifBlank { null } ?: lido.nome), "Confira os números com a embalagem antes de salvar.", salvo = false))
        }
    }

    fun buscarCodigo(texto: String) = trabalhar {
        val codigo = CodigoBarras.ler(texto)
        if (codigo == null) { estado.update { it.copy(erro = "Esse código não parece certo. Confira os números.") }; return@trabalhar }
        val id = CodigoBarras.idDoAlimento(codigo)
        val pronta = dep.alimentos.um(id)?.let { Leitura.Produto(it, "", salvo = true) } ?: run {
            val p = dep.produtos.buscar(codigo)
            when {
                p == null -> Leitura.Produto(Alimento(id, "", Alimento.GRUPO_USUARIO, io.github.mssmrc.macros.nucleo.alimento.Nutrientes.ZERO), "Este produto ainda não está na base aberta. Copie os números da embalagem e, na próxima vez, o código já funciona.", salvo = false)
                !p.temNutrientes -> Leitura.Produto(p.alimento, "A base não tem a tabela nutricional deste produto. Copie os números da embalagem.", salvo = false)
                else -> Leitura.Produto(p.alimento, "Dados da Open Food Facts, preenchidos por voluntários. Confira com a embalagem.", salvo = false)
            }
        }
        estado.update { it.copy(pronta = pronta) }
    }

    /** Fecha ou recomeca: para o que estiver em andamento. */
    fun usada() { trabalho?.cancel(); estado.value = EstadoLeitura() }

    private fun avisarTroca(de: ProvedorIA, para: ProvedorIA) = estado.update { it.copy(andamento = "O ${de.nome} não respondeu. Tentando com ${if (de == para) "a reserva" else "o ${para.nome}"}...") }

    private fun trabalhar(acao: suspend () -> Unit) {
        trabalho?.cancel()
        trabalho = viewModelScope.launch {
            estado.update { it.copy(ocupado = true, erro = null, andamento = null) }
            val erro = try { acao(); null }
            catch (e: ErroIA) { textoErro(e) }
            catch (_: IOException) { "Sem internet ou o serviço não respondeu. Tente de novo." }
            estado.update { it.copy(ocupado = false, andamento = null, erro = erro ?: it.erro) }
        }
    }
}

fun textoErro(e: ErroIA): String =
    if (e is ErroDasDuas) "As duas IAs falharam.\n" + e.falhas.joinToString("\n") { (ia, motivo) -> "${ia.nome}: ${textoErro(motivo)}" } else textoErro(e.motivo)

fun textoErro(m: MotivoIA) = when (m) {
    MotivoIA.SEM_CHAVE -> "Conecte uma IA primeiro."
    MotivoIA.CHAVE_RECUSADA -> "A chave não foi aceita. Confira em Config., Inteligência artificial."
    MotivoIA.MODELO_INVALIDO -> "A IA não aceitou o pedido. Confira o modelo em Config., Inteligência artificial."
    MotivoIA.LIMITE -> "O limite de uso da sua chave acabou por enquanto, ou a conta está sem saldo. Espere um pouco ou use outra IA."
    MotivoIA.SEM_RESPOSTA -> "A IA não conseguiu responder. Tente de novo."
    MotivoIA.FORA_DO_AR -> "A IA está fora do ar agora. Tente de novo em alguns minutos."
    MotivoIA.SEM_CONEXAO -> "Sem internet ou a IA demorou demais para responder. Tente de novo."
}
