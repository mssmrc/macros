package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.tema.Tema
import kotlin.math.abs

private fun cm(v: Double) = "${Texto.numero(v)} cm"

/** Quanto mudou desde a primeira medida da mesma parte. */
internal fun textoMudanca(historico: List<MedidaCorpo>): String {
    val (primeira, ultima) = historico.first() to historico.last()
    val diferenca = Texto.numero(abs(ultima.cm - primeira.cm))
    return when {
        historico.size < 2 -> "Medida em ${Formato.diaCurto(ultima.data)}"
        diferenca == "0" -> "Igual a ${Formato.diaCurto(primeira.data)}"
        else -> "$diferenca cm a ${if (ultima.cm < primeira.cm) "menos" else "mais"} desde ${Formato.diaCurto(primeira.data)}"
    }
}

/** Medidas com fita: a ultima de cada parte; o toque abre a curva e o historico. */
@Composable
fun SecaoMedidas(medidas: List<MedidaCorpo>, aoMedir: (Map<ParteCorpo, Double>) -> Unit, aoApagar: (MedidaCorpo) -> Unit) = Secao("Medidas") {
    var medindo by rememberSaveable { mutableStateOf(false) }
    var aberta by rememberSaveable { mutableStateOf<ParteCorpo?>(null) }
    val porParte = medidas.groupBy { it.parte }.toSortedMap()
    if (porParte.isEmpty()) TextoSuave("Com uma fita métrica, acompanhe cintura, quadril, braço e outras partes. Elas mostram mudanças que a balança não mostra.")
    else Cartao {
        porParte.entries.forEachIndexed { i, (parte, historico) ->
            Linha(parte.nome, detalhe = textoMudanca(historico), aoTocar = { aberta = parte }, divisor = i < porParte.size - 1) {
                Text(cm(historico.last().cm), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    BotaoTexto("Tirar medidas", { medindo = true }, icone = Icones.Mais)
    if (medindo) FolhaMedir(porParte.mapValues { it.value.last().cm }, { aoMedir(it); medindo = false }) { medindo = false }
    aberta?.let { parte -> porParte[parte]?.let { h -> FolhaHistorico(parte, h, aoApagar) { aberta = null } } }
}

@Composable
private fun FolhaMedir(ultimas: Map<ParteCorpo, Double>, aoSalvar: (Map<ParteCorpo, Double>) -> Unit, aoFechar: () -> Unit) {
    val textos = remember { mutableStateMapOf<ParteCorpo, String>() }
    val preenchidos = textos.filterValues { it.isNotBlank() }
    val lidos = preenchidos.mapValues { Formato.lerNumero(it.value)?.takeIf { v -> v in MedidaCorpo.FAIXA } }
    Folha("Medidas de hoje", aoFechar) {
        TextoSuave("Preencha só as que quiser. Meça sempre no mesmo ponto e do mesmo lado, sem apertar a fita. A cintura é na altura do umbigo.")
        // Com letra grande, dois campos lado a lado cortariam os nomes.
        ParteCorpo.entries.chunked(if (LocalDensity.current.fontScale > 1.15f) 1 else 2).forEach { linha ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                linha.forEach { p ->
                    Campo(
                        textos[p].orEmpty(), { textos[p] = it }, ultimas[p]?.let { "${p.nome} (${Texto.numero(it)})" } ?: p.nome, Modifier.weight(1f), "cm", true,
                        erro = "Entre 10 e 250 cm.".takeIf { p in lidos && lidos[p] == null && textos[p].orEmpty().length >= 2 },
                    )
                }
            }
        }
        if (ultimas.isNotEmpty()) TextoSuave("Entre parênteses, a última medida.")
        BotaoPrincipal("Salvar", { aoSalvar(lidos.mapValues { it.value!! }) }, Modifier.fillMaxWidth(), ativo = lidos.isNotEmpty() && lidos.values.all { it != null })
    }
}

@Composable
private fun FolhaHistorico(parte: ParteCorpo, historico: List<MedidaCorpo>, aoApagar: (MedidaCorpo) -> Unit, aoFechar: () -> Unit) = Folha(parte.nome, aoFechar) {
    if (historico.size >= 2) GraficoLinha(
        historico.map { PontoGrafico(it.data, it.cm) }, "${parte.nome} de ${cm(historico.first().cm)} para ${cm(historico.last().cm)}", Tema.cores.botao, Tema.cores.botao,
    )
    TextoSuave(if (historico.size >= 2) "${textoMudanca(historico)}." else "Com a segunda medida, aparece a curva.", Modifier.padding(top = 4.dp))
    historico.asReversed().forEach { m ->
        Linha(cm(m.cm), detalhe = Formato.diaCompleto(m.data)) { BotaoIcone(Icones.Lixeira, "Apagar medida de ${Formato.diaCurto(m.data)}", { aoApagar(m) }) }
    }
    BotaoTexto("Fechar", aoFechar)
}
