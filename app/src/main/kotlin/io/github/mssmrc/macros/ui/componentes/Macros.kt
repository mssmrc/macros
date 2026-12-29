package io.github.mssmrc.macros.ui.componentes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.diario.Restante
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.tema.CoresApp
import io.github.mssmrc.macros.ui.tema.Tema
import kotlin.math.abs

private const val GARFO = "M30 44v36q0 13 9 16l-2 92q0 8 6 8t6-8l-2-92q9-3 9-16V44q0-3-2.5-3T51 44v32h-3V44q0-3-5-3t-5 3v32h-3V44q0-3-2.5-3T30 44z"
private const val FACA = "M316 41q-16 20-14 72h12l-2 75q0 8 6 8t6-8V46q0-6-8-5z"

/** O prato da tela Hoje: a borda se enche com as calorias, uma cor por macro. */
@Composable
fun Prato(consumido: Nutrientes, metas: Metas, modifier: Modifier = Modifier) {
    val restante = metas.kcal - consumido.kcal
    val rotulo = if (restante >= 0) "ainda cabem" else "passou"
    val valor = Formato.inteiro(abs(restante))
    val talheres = remember { listOf(GARFO, FACA).map { PathParser().parsePathString(it).toPath() } }
    val borda = Tema.cores.cabecalho.copy(alpha = 0.12f)
    val sombra = Color.Black.copy(alpha = 0.2f)
    Box(
        modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(360f / 232f)
            .clearAndSetSemantics { contentDescription = "$rotulo $valor calorias hoje" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / 360f, pivot = Offset.Zero) {
                val centro = Offset(180f, 116f)
                drawOval(sombra, Offset(74f, 18f), Size(220f, 212f))
                drawCircle(Color.White, 108f, centro)
                drawCircle(borda, 92f, centro, style = Stroke(17f))
                val partes = listOf(
                    consumido.proteina * Nutrientes.KCAL_PROTEINA to CoresApp.ProteinaClara,
                    consumido.carbo * Nutrientes.KCAL_CARBO to CoresApp.CarboClara,
                    consumido.gordura * Nutrientes.KCAL_GORDURA to CoresApp.GorduraClara,
                )
                val soma = partes.sumOf { it.first }
                val cheio = if (metas.kcal > 0) (consumido.kcal / metas.kcal).coerceIn(0.0, 1.0) else 0.0
                var inicio = -90f
                if (soma > 0) partes.forEach { (kcal, cor) ->
                    val angulo = (kcal / soma * cheio * 360).toFloat()
                    drawArc(cor, inicio, (angulo - 1.5f).coerceAtLeast(0f), false, centro - Offset(92f, 92f), Size(184f, 184f), style = Stroke(17f))
                    inicio += angulo
                }
                drawCircle(borda, 79f, centro, style = Stroke(1.5f))
                talheres.forEach { drawPath(it, Color.White.copy(alpha = 0.82f)) }
            }
        }
        // O texto acompanha o tamanho do prato, nao a fonte do sistema, para nunca sair da borda.
        val escala = LocalDensity.current.fontScale
        val cor = Tema.cores.let { if (it.fundo == Color.White) it.texto else it.noDestaque }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(rotulo, color = cor, style = MaterialTheme.typography.bodyLarge.semEscala(escala))
            Text(valor, color = cor, style = MaterialTheme.typography.displayMedium.semEscala(escala))
            Text("kcal hoje", color = cor, style = MaterialTheme.typography.bodyLarge.semEscala(escala))
        }
    }
}

private fun TextStyle.semEscala(escala: Float) = copy(fontSize = fontSize / escala, lineHeight = lineHeight / escala)

/** Quanto falta de cada macro. Fica no cabecalho. */
@Composable
fun RestanteDosMacros(consumido: Nutrientes, metas: Metas, modifier: Modifier = Modifier) {
    val falta = Restante.de(metas, consumido)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf(
            Triple("Proteína", falta.proteina to metas.proteina, CoresApp.ProteinaClara),
            Triple("Carboidrato", falta.carbo to metas.carbo, CoresApp.CarboClara),
            Triple("Gordura", falta.gordura to metas.gordura, CoresApp.GorduraClara),
        ).forEach { (nome, valores, cor) ->
            val (resta, meta) = valores
            Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = "$nome: ${if (resta >= 0) "faltam" else "passou"} ${Formato.inteiro(abs(resta))} gramas" }) {
                TextoJusto(nome, MaterialTheme.typography.bodyMedium)
                BarraProgresso(if (meta > 0) ((meta - resta) / meta).toFloat() else 0f, cor, Modifier.padding(vertical = 5.dp))
                Text("${Formato.inteiro(abs(resta))} g", style = MaterialTheme.typography.titleLarge)
                Text(if (resta >= 0) "faltam" else "acima", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun BarraProgresso(fracao: Float, cor: Color, modifier: Modifier = Modifier, trilho: Color = Color.White.copy(alpha = 0.18f)) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(trilho)) {
        Box(Modifier.fillMaxWidth(fracao.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(cor))
    }
}

/** Faixa fina com a proporcao das calorias de cada macro. */
@Composable
fun FaixaMacros(n: Nutrientes, modifier: Modifier = Modifier) {
    val c = Tema.cores
    Row(modifier.widthIn(max = 150.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(n.proteina * 4 to c.proteina, n.carbo * 4 to c.carbo, n.gordura * 9 to c.gordura).forEach { (kcal, cor) ->
            if (kcal > 0) Spacer(Modifier.weight(kcal.toFloat()).fillMaxHeight().background(cor))
        }
    }
}

/** Quadro com calorias e macros de um alimento, prato ou refeicao. */
@Composable
fun Totais(n: Nutrientes, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tema.cores.cartao).padding(horizontal = 6.dp, vertical = 12.dp)) {
        listOf(
            Formato.inteiro(n.kcal) to "kcal", "${Formato.inteiro(n.proteina)} g" to "proteína",
            "${Formato.inteiro(n.carbo)} g" to "carbo", "${Formato.inteiro(n.gordura)} g" to "gordura",
        ).forEach { (valor, nome) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                TextoJusto(valor, MaterialTheme.typography.titleLarge)
                TextoJusto(nome, MaterialTheme.typography.bodyMedium, cor = Tema.cores.textoSuave)
            }
        }
    }
}
