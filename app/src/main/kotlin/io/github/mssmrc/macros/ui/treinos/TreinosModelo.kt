package io.github.mssmrc.macros.ui.treinos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.AjusteTreinos
import io.github.mssmrc.macros.dados.treinos.FalhaLeitura
import io.github.mssmrc.macros.dados.treinos.SituacaoFonte
import io.github.mssmrc.macros.dados.treinos.TreinoRepositorio
import io.github.mssmrc.macros.ui.comoEstado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TreinosModelo(private val dep: Dependencias) : ViewModel() {
    val ajuste = dep.preferencias.treinos.comoEstado(this, AjusteTreinos())
    val origens = dep.treinos.origens.comoEstado(this, emptyList())
    val recentes = dep.hoje.flatMapLatest { dep.treinos.contados(it.minusDays(DIAS_LISTA), it) }.map { it.asReversed() }.comoEstado(this, emptyList())
    val situacao = MutableStateFlow<SituacaoFonte?>(null)
    val segundoPlano = MutableStateFlow(false)
    val mensagem = MutableStateFlow<String?>(null)
    val ocupado = MutableStateFlow(false)

    val permissoes get() = dep.treinos.fonte.permissoes

    /** Ao voltar para a tela, a pessoa pode ter mudado a permissao nos ajustes do Android. */
    fun conferir() { viewModelScope.launch { try { lerSituacao() } catch (_: FalhaLeitura) { situacao.value = SituacaoFonte.SEM_SUPORTE } } }

    private suspend fun lerSituacao(): SituacaoFonte {
        val s = dep.treinos.fonte.situacao()
        segundoPlano.value = s == SituacaoFonte.PRONTA && dep.treinos.fonte.leEmSegundoPlano()
        situacao.value = s
        return s
    }

    fun respostaDaPermissao() = ler(TreinoRepositorio.DIAS_COMPLETO, "Permissão não concedida. Se a pergunta não aparecer mais, abra o Health Connect e libere os treinos para o Macros.") {
        // A leitura automatica pode ter chegado antes, entao contar os novos aqui enganaria.
        "Conectado. Os treinos dos últimos 30 dias estão na lista abaixo."
    }

    fun sincronizar() = ler(TreinoRepositorio.DIAS_COMPLETO, "O acesso aos treinos foi retirado. Conecte de novo.") { novos ->
        when (novos) {
            0 -> "Tudo em dia. Nenhum treino novo."
            1 -> "1 treino novo."
            else -> "$novos treinos novos."
        }
    }

    private fun ler(dias: Long, semPermissao: String, resultado: (novos: Int) -> String) {
        if (ocupado.value) return
        ocupado.value = true
        mensagem.value = null
        viewModelScope.launch {
            mensagem.value = try {
                if (lerSituacao() == SituacaoFonte.PRONTA) {
                    val novos = dep.treinos.sincronizar(dias)
                    if (dep.treinos.origens.first().isEmpty()) SEM_TREINOS else resultado(novos)
                } else semPermissao
            } catch (_: FalhaLeitura) {
                "O Health Connect não respondeu. Tente de novo em alguns minutos."
            } finally {
                ocupado.value = false
            }
        }
    }

    fun mudarParte(parte: Int) { viewModelScope.launch { dep.preferencias.salvarParteTreino(parte) } }
    fun mudarOrigem(origem: String?) { viewModelScope.launch { dep.preferencias.salvarOrigemTreino(origem) } }

    private companion object {
        const val DIAS_LISTA = 29L
        const val SEM_TREINOS = "Conectado, mas ainda não há treinos no Health Connect. Abra o app do relógio e ligue o envio para o Health Connect."
    }
}
