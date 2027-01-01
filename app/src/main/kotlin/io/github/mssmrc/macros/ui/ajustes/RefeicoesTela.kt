package io.github.mssmrc.macros.ui.ajustes

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.diario.RegrasRefeicao
import io.github.mssmrc.macros.nucleo.peso.LembretePeso
import io.github.mssmrc.macros.ui.agua.LinhaLembreteAgua
import io.github.mssmrc.macros.ui.comoEstado
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class RefeicoesModelo(private val dep: Dependencias) : ViewModel() {
    val refeicoes = dep.diario.refeicoes.map { l -> l.filter { !it.arquivada } }.comoEstado(this, emptyList())
    val avisoResumo = dep.preferencias.avisoResumo.comoEstado(this, false)
    val agua = dep.agua.ajuste.comoEstado(this, AjusteAgua())
    val lembretePeso = dep.preferencias.lembretePeso.comoEstado(this, null)

    fun salvar(r: Refeicao) = mudar { dep.diario.salvarRefeicao(r) }
    fun remover(r: Refeicao) = mudar { if (dep.diario.removerRefeicao(r)) dep.lembretes.cancelar(r.id) }
    fun lembrarPeso(l: LembretePeso?) = mudar { dep.preferencias.salvarLembretePeso(l) }

    fun lembrarAgua(ligado: Boolean) = mudar { dep.agua.ajustar(dep.agua.ajuste.first().copy(lembrete = ligado)) }
    fun avisarResumo(ligado: Boolean) = mudar { dep.preferencias.salvarAvisoResumo(ligado) }

    private fun mudar(tarefa: suspend () -> Unit) {
        viewModelScope.launch { tarefa(); dep.lembretes.reagendar() }
    }
}

@Composable
fun RefeicoesTela(aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> RefeicoesModelo(dep) }
    val refeicoes by modelo.refeicoes.collectAsStateWithLifecycle()
    val agua by modelo.agua.collectAsStateWithLifecycle()
    val lembretePeso by modelo.lembretePeso.collectAsStateWithLifecycle()
    val avisoResumo by modelo.avisoResumo.collectAsStateWithLifecycle()
    RefeicoesConteudo(refeicoes, lembretePeso, agua.lembrete, avisoResumo, modelo::salvar, modelo::remover, modelo::lembrarPeso, modelo::lembrarAgua, modelo::avisarResumo, aoVoltar)
}

@Composable
fun RefeicoesConteudo(
    refeicoes: List<Refeicao>, lembretePeso: LembretePeso?, lembreteAgua: Boolean, avisoResumo: Boolean, aoSalvar: (Refeicao) -> Unit, aoRemover: (Refeicao) -> Unit,
    aoLembrarPeso: (LembretePeso?) -> Unit, aoLembrarAgua: (Boolean) -> Unit, aoAvisarResumo: (Boolean) -> Unit, aoVoltar: () -> Unit,
) {
    var editando by remember { mutableStateOf<Refeicao?>(null) }
    val pedirPermissao = pedidoDeNotificacao()
    TelaInterna("Refeições e lembretes", aoVoltar) {
        Secao("Suas refeições") {
            Cartao {
                refeicoes.forEachIndexed { i, r ->
                    Linha(r.nome, detalhe = if (r.lembrete) "${r.horario}, com lembrete" else r.horario, aoTocar = { editando = r }, divisor = i < refeicoes.lastIndex) {
                        Switch(r.lembrete, { if (it) pedirPermissao(); aoSalvar(r.copy(lembrete = it)) }, Modifier.semantics { contentDescription = "Lembrete de ${r.nome}" })
                    }
                }
            }
            TextoSuave("O lembrete só aparece se a refeição ainda não foi registrada.", Modifier.padding(top = 8.dp))
            BotaoContorno("Incluir refeição", { editando = Refeicao(0, "", "16:00") }, Modifier.fillMaxWidth().padding(top = 14.dp), Icones.Mais)
        }
        Secao("Peso") {
            LinhaLembretePeso(lembretePeso, aoLembrarPeso)
        }
        Secao("Água") { Cartao { LinhaLembreteAgua(lembreteAgua, aoLembrarAgua) } }
        Secao("Semana") {
            Cartao {
                Linha("Resumo da semana", detalhe = "Toda segunda, às 9 h: suas médias e o peso") {
                    Switch(avisoResumo, { if (it) pedirPermissao(); aoAvisarResumo(it) }, Modifier.semantics { contentDescription = "Aviso do resumo da semana" })
                }
            }
        }
    }
    editando?.let { r ->
        FolhaRefeicao(r, podeRemover = r.id != 0L && RegrasRefeicao.podeRemover(refeicoes), { aoSalvar(it); editando = null }, { aoRemover(r); editando = null }) { editando = null }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaRefeicao(r: Refeicao, podeRemover: Boolean, aoSalvar: (Refeicao) -> Unit, aoRemover: () -> Unit, aoFechar: () -> Unit) {
    var nome by rememberSaveable { mutableStateOf(r.nome) }
    val horario = rememberTimePickerState(r.horario.substringBefore(':').toInt(), r.horario.substringAfter(':').toInt(), is24Hour = true)
    Folha(if (r.id == 0L) "Nova refeição" else "Editar refeição", aoFechar) {
        Campo(nome, { nome = it.take(30) }, "Nome, ex.: Lanche da tarde")
        TimeInput(horario, Modifier.align(Alignment.CenterHorizontally))
        BotaoPrincipal("Salvar", { aoSalvar(r.copy(nome = nome.trim(), horario = "%02d:%02d".format(horario.hour, horario.minute))) }, Modifier.fillMaxWidth(), ativo = nome.isNotBlank())
        if (podeRemover) BotaoTexto("Remover refeição", aoRemover, Modifier.align(Alignment.CenterHorizontally), Icones.Lixeira, Tema.cores.erro)
        else if (r.id != 0L) TextoSuave("O app trabalha com pelo menos ${RegrasRefeicao.MINIMO} refeições. Inclua outra antes de remover esta.")
    }
}

/** No Android 13 ou mais novo, o app precisa pedir para mostrar notificacoes. */
@Composable
internal fun pedidoDeNotificacao(): () -> Unit {
    val pedido = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    return { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) pedido.launch(Manifest.permission.POST_NOTIFICATIONS) }
}
