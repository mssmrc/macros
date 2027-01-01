package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.peso.PontoComposicao
import io.github.mssmrc.macros.nucleo.peso.PontoTendencia
import io.github.mssmrc.macros.nucleo.peso.PrevisaoPeso
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor

// Graficos sobre o cabecalho, que e escuro nos dois modos: por isso os textos e a grade sao brancos.
// Cada linha tem um traco proprio, para ninguem depender da cor.

private val Grade = Color.White.copy(alpha = 0.16f)
private val Branco = Color.White.copy(alpha = 0.85f)

/** Converte datas e valores em pontos da tela, com espaco para os numeros a esquerda e as datas embaixo. */
private class Escala(val esquerda: Float, val direita: Float, val topo: Float, val base: Float, private val inicio: LocalDate, fim: LocalDate, private val minimo: Double, private val maximo: Double) {
    private val dias = ChronoUnit.DAYS.between(inicio, fim).coerceAtLeast(1)
    fun x(d: LocalDate) = esquerda + ChronoUnit.DAYS.between(inicio, d) / dias.toFloat() * (direita - esquerda)
    fun y(v: Double) = (base - (v - minimo) / (maximo - minimo) * (base - topo)).toFloat()
}

private fun <T> linha(pontos: List<T>, x: (T) -> Float, y: (T) -> Float) =
    Path().apply { pontos.forEachIndexed { i, p -> if (i == 0) moveTo(x(p), y(p)) else lineTo(x(p), y(p)) } }

private fun <T> faixa(pontos: List<T>, x: (T) -> Float, cima: (T) -> Float, baixo: (T) -> Float) =
    linha(pontos, x, cima).apply { pontos.asReversed().forEach { lineTo(x(it), baixo(it)) }; close() }

/** Marcas redondas: de 0,5 em 0,5, de 1 em 1, de 2 em 2... ate caberem umas quatro. */
internal fun marcas(minimo: Double, maximo: Double): List<Double> {
    val passo = listOf(0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0).first { (maximo - minimo) / it <= 4 }
    return generateSequence(ceil(minimo / passo) * passo) { it + passo }.takeWhile { it <= maximo }.toList()
}

private fun DrawScope.grade(e: Escala, valores: List<Double>, medidor: TextMeasurer, estilo: TextStyle) = valores.forEach { v ->
    drawLine(Grade, Offset(e.esquerda, e.y(v)), Offset(e.direita, e.y(v)), 1.dp.toPx())
    val t = medidor.measure(Texto.numero(v), estilo)
    drawText(t, Branco, Offset(e.esquerda - t.size.width - 6.dp.toPx(), e.y(v) - t.size.height / 2))
}

/** Datas embaixo; a que encostaria na vizinha nao aparece. */
private fun DrawScope.datas(e: Escala, rotulos: List<Pair<LocalDate, String>>, medidor: TextMeasurer, estilo: TextStyle) {
    val ocupado = mutableListOf<ClosedFloatingPointRange<Float>>()
    rotulos.forEach { (dia, texto) ->
        val t = medidor.measure(texto, estilo)
        val x = (e.x(dia) - t.size.width / 2).coerceIn(e.esquerda, (e.direita - t.size.width).coerceAtLeast(e.esquerda))
        val espaco = x - 8.dp.toPx()..x + t.size.width + 8.dp.toPx()
        if (ocupado.any { it.start < espaco.endInclusive && espaco.start < it.endInclusive }) return@forEach
        ocupado += espaco
        drawText(t, Branco, Offset(x, e.base + 6.dp.toPx()))
    }
}

/**
 * Peso ate hoje e a previsao. [historico] vazio so com uma pesagem; [previsao] nula para quem nao tem.
 * A reta do peso desejado so entra quando esta perto: longe, ela achataria a curva.
 */
@Composable
fun GraficoPeso(historico: List<PontoTendencia>, previsao: PrevisaoPeso.Curva?, desejado: Double?, hoje: LocalDate, descricao: String) {
    val cor = Tema.cores.destaque
    val medidor = rememberTextMeasurer()
    val estilo = MaterialTheme.typography.bodySmall
    val valores = historico.flatMap { listOf(it.pesoKg, it.tendenciaKg) } + previsao?.let { p -> (p.curva + p.pelaMeta).map { it.kg } + p.curva.flatMap { listOf(it.menor, it.maior) } }.orEmpty()
    val amplitude = (valores.max() - valores.min()).coerceAtLeast(2.0)
    val alvo = desejado?.takeIf { it in valores.min() - amplitude * 0.5..valores.max() + amplitude * 0.5 }
    val minimo = minOf(valores.min(), alvo ?: valores.min()) - amplitude * 0.06
    val maximo = maxOf(valores.max(), alvo ?: valores.max()) + amplitude * 0.06
    val inicio = minOf(historico.firstOrNull()?.data ?: hoje, previsao?.curva?.first()?.data ?: hoje)
    val fim = previsao?.curva?.last()?.data ?: historico.last().data
    Canvas(Modifier.fillMaxWidth().padding(top = 12.dp).height(196.dp).semantics { contentDescription = descricao }) {
        val numeros = marcas(minimo, maximo)
        val largura = numeros.maxOf { medidor.measure(Texto.numero(it), estilo).size.width } + 6.dp.toPx()
        val e = Escala(largura, size.width - 6.dp.toPx(), 4.dp.toPx(), size.height - medidor.measure("0", estilo).size.height - 8.dp.toPx(), inicio, fim, minimo, maximo)
        grade(e, numeros, medidor, estilo)
        fun tracejada(vararg partes: Int) = PathEffect.dashPathEffect(partes.map { it.dp.toPx() }.toFloatArray())
        if (alvo != null) drawLine(Branco, Offset(e.esquerda, e.y(alvo)), Offset(e.direita, e.y(alvo)), 1.5.dp.toPx())
        if (previsao != null) {
            drawPath(faixa(previsao.curva, { e.x(it.data) }, { e.y(it.maior) }, { e.y(it.menor) }), Color.White.copy(alpha = 0.13f))
            if (previsao.pelaMeta.isNotEmpty()) drawPath(linha(previsao.pelaMeta, { e.x(it.data) }, { e.y(it.kg) }), Color.White, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = tracejada(0, 6)))
            drawPath(linha(previsao.curva, { e.x(it.data) }, { e.y(it.kg) }), cor, style = Stroke(2.5.dp.toPx(), pathEffect = tracejada(8, 5)))
        }
        historico.forEach { drawCircle(Color.White.copy(alpha = 0.45f), 2.dp.toPx(), Offset(e.x(it.data), e.y(it.pesoKg))) }
        drawPath(linha(historico, { e.x(it.data) }, { e.y(it.tendenciaKg) }), cor, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        (historico.lastOrNull()?.let { it.data to it.tendenciaKg } ?: previsao?.curva?.first()?.let { it.data to it.kg })?.let { (d, v) -> drawCircle(cor, 5.dp.toPx(), Offset(e.x(d), e.y(v))) }
        val doMeio = if (previsao == null) emptyList() else listOf(hoje to "hoje")
        datas(e, doMeio + (fim to Formato.diaCurto(fim)) + (inicio to Formato.diaCurto(inicio)), medidor, estilo)
    }
    if (previsao != null || alvo != null) Legenda(
        listOfNotNull(
            previsao?.let { Traco.TRACEJADO to if (it.ritmo == null) "seguindo a meta" else "no seu ritmo" },
            previsao?.pelaMeta?.takeIf { it.isNotEmpty() }?.let { Traco.PONTILHADO to "seguindo a meta" },
            alvo?.let { Traco.CHEIO to "desejado: ${Texto.numero(it)} kg" },
        ),
    )
}

private enum class Traco { TRACEJADO, PONTILHADO, CHEIO, QUADRO_COR, QUADRO_BRANCO }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legenda(itens: List<Pair<Traco, String>>) = FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    val cor = Tema.cores.destaque
    itens.forEach { (traco, nome) ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Canvas(Modifier.size(22.dp, 12.dp)) {
                val (a, b) = Offset(0f, size.height / 2) to Offset(size.width, size.height / 2)
                when (traco) {
                    Traco.TRACEJADO -> drawLine(cor, a, b, 2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())))
                    Traco.PONTILHADO -> drawLine(Color.White, a.copy(x = 2.dp.toPx()), b, 2.5.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(0f, 6.dp.toPx())))
                    Traco.CHEIO -> drawLine(Branco, a, b, 1.5.dp.toPx())
                    Traco.QUADRO_COR -> drawRect(cor)
                    Traco.QUADRO_BRANCO -> drawRect(MassaMagra)
                }
            }
            Text(nome, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private val MassaMagra = Color.White.copy(alpha = 0.34f)

/** O peso dividido em duas partes empilhadas. Comeca no zero para as alturas dizerem a verdade. */
@Composable
fun GraficoComposicao(pontos: List<PontoComposicao>, descricao: String) {
    val cor = Tema.cores.destaque
    val medidor = rememberTextMeasurer()
    val estilo = MaterialTheme.typography.bodySmall
    val (inicio, fim) = pontos.first().data to pontos.last().data
    Canvas(Modifier.fillMaxWidth().padding(top = 12.dp).height(196.dp).semantics { contentDescription = descricao }) {
        val maximo = pontos.maxOf { it.pesoKg } * 1.05
        val numeros = marcas(0.0, maximo)
        val largura = numeros.maxOf { medidor.measure(Texto.numero(it), estilo).size.width } + 6.dp.toPx()
        val e = Escala(largura, size.width, 4.dp.toPx(), size.height - medidor.measure("0", estilo).size.height - 8.dp.toPx(), inicio, fim, 0.0, maximo)
        grade(e, numeros, medidor, estilo)
        val x = { p: PontoComposicao -> e.x(p.data) }
        // O vao separa as partes para quem nao distingue as cores.
        val vao = 1.dp.toPx()
        drawPath(faixa(pontos, x, { e.y(it.gorduraKg) + vao }, { e.base }), cor)
        drawPath(faixa(pontos, x, { e.y(it.pesoKg) }, { e.y(it.gorduraKg) - vao }), MassaMagra)
        datas(e, listOf(inicio to Formato.diaCurto(inicio), fim to Formato.diaCurto(fim)), medidor, estilo)
    }
    val (a, b) = pontos.first() to pontos.last()
    fun parte(nome: String, antes: Double, agora: Double) = "$nome: ${Formato.kg(agora)} (${textoDiferenca(agora - antes)})"
    Legenda(listOf(Traco.QUADRO_BRANCO to parte("massa magra", a.magraKg, b.magraKg), Traco.QUADRO_COR to parte("gordura", a.gorduraKg, b.gorduraKg)))
}
