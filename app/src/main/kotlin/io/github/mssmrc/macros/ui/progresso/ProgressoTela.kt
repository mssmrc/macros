package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.peso.PrevisaoPeso
import io.github.mssmrc.macros.nucleo.peso.Previsao
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import kotlin.math.abs

/** Um grafico, uma frase e duas linhas que abrem o detalhe. Coisa nova entra no detalhe, nao aqui. */
@Composable
fun ProgressoTela(aoAbrirSemana: () -> Unit, aoAbrirMedidas: () -> Unit) {
    val modelo = modelo { dep, _ -> ProgressoModelo(dep) }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    var registrando by rememberSaveable { mutableStateOf(false) }
    estado?.let { e ->
        ProgressoConteudo(e, { registrando = true }, aoAbrirSemana, aoAbrirMedidas)
        if (registrando) Registro(e, modelo) { registrando = false }
    }
}

/** A folha de registrar e, a partir dela, a lista de pesagens. */
@Composable
internal fun Registro(e: EstadoProgresso, modelo: ProgressoModelo, aoFechar: () -> Unit) {
    var lista by rememberSaveable { mutableStateOf(false) }
    if (lista) FolhaPesagens(e.pesagens, modelo::apagar, aoFechar)
    else FolhaRegistrar(e.sexo, e.pesagens, e.medidas, e.hoje, e.lembrete, { kg, medidas -> modelo.registrar(kg, medidas); aoFechar() }, modelo::salvarLembrete, { lista = true }, aoFechar)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressoConteudo(e: EstadoProgresso, aoRegistrar: () -> Unit, aoAbrirSemana: () -> Unit, aoAbrirMedidas: () -> Unit) {
    var corpo by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        Cabecalho {
            BarraTitulo("Progresso") { BotaoCabecalho("Registrar", aoRegistrar, icone = Icones.Mais) }
            FlowRow(Modifier.padding(top = 6.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Etiqueta("Peso", { corpo = false }, marcada = !corpo, sobreCabecalho = true)
                Etiqueta("Gordura e massa magra", { corpo = true }, marcada = corpo, sobreCabecalho = true)
            }
            if (corpo) PainelCorpo(e) else PainelPeso(e)
        }
        Cartao(Modifier.padding(start = MargemTela, end = MargemTela, top = 20.dp)) {
            Linha("Semana", detalhe = resumoDaSemana(e.semana.saldo, e.metaKcal), aoTocar = aoAbrirSemana, divisor = true) { Icon(Icones.Avancar, null) }
            Linha("Medidas", detalhe = resumoDasMedidas(e.medidas), aoTocar = aoAbrirMedidas) { Icon(Icones.Avancar, null) }
        }
    }
}

/** Numero grande a esquerda e o complemento a direita, ou embaixo quando nao cabe. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Destaque(numero: String, complemento: String?, junto: Boolean = false) =
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = if (junto) Arrangement.spacedBy(10.dp) else Arrangement.SpaceBetween) {
    Text(numero, style = MaterialTheme.typography.displayMedium)
    complemento?.let { Text(it, Modifier.align(Alignment.Bottom).padding(bottom = 4.dp), style = MaterialTheme.typography.labelMedium) }
}

@Composable
private fun PainelPeso(e: EstadoProgresso) {
    Destaque(e.pontos.lastOrNull()?.let { Formato.kg(it.tendenciaKg) } ?: "–", textoRitmo(e))
    val curva = e.previsao as? PrevisaoPeso.Curva
    val desejado = e.rumo?.desejado
    val frase = if (desejado != null && e.rumo.previsao == Previsao.Chegou) "Você chegou aos ${Texto.numero(desejado)} kg." else textoCurva(e.previsao, desejado, e.hoje)
    if (e.pontos.size >= 2 || curva != null) GraficoPeso(
        e.pontos, curva, desejado, e.hoje,
        "Peso médio de ${Formato.kg(e.pontos.first().tendenciaKg)} para ${Formato.kg(e.pontos.last().tendenciaKg)}" + (curva?.let { ". Previsão para ${Formato.diaCurto(it.curva.last().data)}: ${Formato.kg(it.curva.last().kg)}" } ?: ""),
    )
    Text(frase ?: if (e.pontos.size >= 2) "A linha é a média das suas pesagens." else "Com a segunda pesagem, a curva aparece aqui. Pese-se em jejum.", Modifier.padding(top = 10.dp))
    curva?.ritmo?.let { Text(textoMotivo(it), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun PainelCorpo(e: EstadoProgresso) {
    val pontos = e.composicao.pontos
    pontos.lastOrNull()?.let { Destaque("${Texto.numero(it.gorduraPct, 0)}%", "de gordura", junto = true) }
    if (pontos.size >= 2) GraficoComposicao(pontos, "Gordura de ${Formato.kg(pontos.first().gorduraKg)} para ${Formato.kg(pontos.last().gorduraKg)}, massa magra de ${Formato.kg(pontos.first().magraKg)} para ${Formato.kg(pontos.last().magraKg)}")
    else pontos.lastOrNull()?.let { Text("São cerca de ${Formato.kg(it.gorduraKg)} de gordura e ${Formato.kg(it.magraKg)} de massa magra.", Modifier.padding(top = 8.dp)) }
    Text(textoComposicao(e.composicao), Modifier.padding(top = 10.dp))
    if (pontos.isNotEmpty()) Text(textoErroDaFita(e.composicao.partes), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
}

/** Ritmo da semana ou, para quem se pesa pouco, a diferenca da ultima pesagem para a anterior. */
private fun textoRitmo(e: EstadoProgresso): String? {
    fun sinal(v: Double) = "${if (v < 0) "−" else "+"}${Texto.numero(abs(v), 1)} kg"
    e.ritmoSemanal?.let { return if (Texto.numero(abs(it), 1) == "0") "estável" else "${sinal(it)} por semana" }
    val (antes, agora) = e.pesagens.takeLast(2).takeIf { it.size == 2 } ?: return null
    return if (Texto.numero(abs(agora.kg - antes.kg), 1) == "0") "igual a ${Formato.diaCurto(antes.data)}" else "${sinal(agora.kg - antes.kg)} desde ${Formato.diaCurto(antes.data)}"
}
