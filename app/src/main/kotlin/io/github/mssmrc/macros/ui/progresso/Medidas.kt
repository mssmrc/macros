package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema

/** O detalhe da linha Medidas do Progresso: a ultima de cada parte; o toque abre a curva e o historico. */
@Composable
fun MedidasTela(aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> ProgressoModelo(dep) }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    var registrando by rememberSaveable { mutableStateOf(false) }
    var aberta by rememberSaveable { mutableStateOf<ParteCorpo?>(null) }
    val medidas = estado?.medidas.orEmpty()
    val porParte = medidas.groupBy { it.parte }.toSortedMap()
    TelaInterna("Medidas", aoVoltar, { BotaoCabecalho("Registrar", { registrando = true }, icone = Icones.Mais) }) {
        Secao("Últimas medidas") {
            if (porParte.isEmpty()) TextoSuave("Com uma fita métrica, acompanhe cintura, quadril, braço e outras partes. Elas mostram mudanças que a balança não mostra.")
            else Cartao {
                porParte.entries.forEachIndexed { i, (parte, historico) ->
                    Linha(parte.nome, detalhe = textoMudanca(historico), aoTocar = { aberta = parte }, divisor = i < porParte.size - 1) {
                        Text(cm(historico.last().cm), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
    estado?.let { e -> if (registrando) Registro(e, modelo) { registrando = false } }
    aberta?.let { parte -> porParte[parte]?.let { h -> FolhaHistorico(parte, h, modelo::apagarMedida) { aberta = null } } }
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
