package io.github.mssmrc.macros.ui.registrar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.BotaoIcone
import io.github.mssmrc.macros.ui.componentes.Etiqueta
import io.github.mssmrc.macros.ui.componentes.Icones
import io.github.mssmrc.macros.ui.tema.Tema
import kotlin.math.max
import kotlin.math.roundToInt

/** Quantidade com mais, menos e digitacao, e a escolha da medida. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AjustePorcao(porcao: Porcao, medidas: List<Medida>, aoMudar: (Porcao) -> Unit, modifier: Modifier = Modifier) {
    val foco = LocalFocusManager.current
    // Guarda o texto digitado para "1," nao virar "1" enquanto a pessoa ainda escreve.
    var texto by remember(porcao) { mutableStateOf(Texto.numero(porcao.quantidade)) }
    var digitando by remember { mutableStateOf<String?>(null) }
    val mostrado = digitando?.takeIf { Formato.lerNumero(it) == porcao.quantidade || it.isBlank() } ?: texto

    fun passo(direcao: Int) {
        digitando = null
        aoMudar(porcao.copy(quantidade = proximaQuantidade(porcao, direcao)))
    }

    Column(modifier.fillMaxWidth().padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BotaoIcone(Icones.Menos, "Diminuir", { passo(-1) }, Modifier.clip(CircleShape).background(Tema.cores.fundo))
            BasicTextField(
                value = mostrado,
                onValueChange = { novo ->
                    if (novo.length <= 6 && novo.all { it.isDigit() || it == ',' || it == '.' }) {
                        digitando = novo
                        texto = novo
                        aoMudar(porcao.copy(quantidade = Formato.lerNumero(novo) ?: 0.0))
                    }
                },
                modifier = Modifier.width(140.dp).height(54.dp).clip(RoundedCornerShape(16.dp)).background(Tema.cores.fundo)
                    .semantics { contentDescription = "Quantidade" },
                textStyle = MaterialTheme.typography.displaySmall.copy(color = Tema.cores.texto, textAlign = TextAlign.Center),
                singleLine = true,
                cursorBrush = SolidColor(Tema.cores.botao),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { foco.clearFocus() }),
                decorationBox = { campo -> Box(contentAlignment = Alignment.Center) { campo() } },
            )
            BotaoIcone(Icones.Mais, "Aumentar", { passo(1) }, Modifier.clip(CircleShape).background(Tema.cores.fundo))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            medidas.forEach { m ->
                Etiqueta(
                    if (m == Medida.GRAMA) "gramas" else m.nome,
                    { if (m != porcao.medida) { digitando = null; aoMudar(converter(porcao, m)) } },
                    marcada = m == porcao.medida, fundo = Tema.cores.fundo,
                )
            }
        }
    }
}

/** g e ml andam de 10 em 10; medidas caseiras de 1 em 1, com meio abaixo de 1. */
internal fun proximaQuantidade(p: Porcao, direcao: Int): Double {
    if (p.medida.ehBase) return max(5.0, p.quantidade + direcao * 10)
    val fracionada = p.quantidade % 1 != 0.0 || p.quantidade < 1 || (p.quantidade == 1.0 && direcao < 0)
    return max(0.5, p.quantidade + direcao * if (fracionada) 0.5 else 1.0)
}

/** Troca a medida mantendo o peso parecido: 4 colheres de 25 g viram 1 escumadeira de 85 g. */
internal fun converter(p: Porcao, nova: Medida): Porcao {
    val quantidade = p.gramas / nova.gramas
    return Porcao(if (nova.ehBase) quantidade.roundToInt().toDouble() else max(0.5, (quantidade * 2).roundToInt() / 2.0), nova)
}
