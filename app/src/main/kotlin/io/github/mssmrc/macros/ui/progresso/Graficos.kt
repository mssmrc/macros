package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.dados.MacrosDoDia
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** [valor] e o ponto medido; [linha] e por onde passa a curva (a media, no caso do peso). */
data class PontoGrafico(val data: LocalDate, val valor: Double, val linha: Double = valor)

/** Curva no tempo, usada para peso e cintura. Precisa de pelo menos dois pontos. */
@Composable
fun GraficoLinha(pontos: List<PontoGrafico>, descricao: String, cor: Color, corPontos: Color) {
    val inicio = pontos.first().data
    val total = ChronoUnit.DAYS.between(inicio, pontos.last().data).coerceAtLeast(1).toFloat()
    val valores = pontos.flatMap { listOf(it.valor, it.linha) }
    val folga = ((valores.max() - valores.min()) * 0.1).coerceAtLeast(0.3)
    val minimo = valores.min() - folga
    val faixa = valores.max() + folga - minimo
    Canvas(Modifier.fillMaxWidth().height(116.dp).padding(top = 10.dp).semantics { contentDescription = descricao }) {
        val margem = 6.dp.toPx()
        fun x(p: PontoGrafico) = margem + ChronoUnit.DAYS.between(inicio, p.data) / total * (size.width - 2 * margem)
        fun y(v: Double) = (size.height * (1 - (v - minimo) / faixa)).toFloat()
        val linha = Path().apply { pontos.forEachIndexed { i, p -> if (i == 0) moveTo(x(p), y(p.linha)) else lineTo(x(p), y(p.linha)) } }
        val area = Path().apply { addPath(linha); lineTo(x(pontos.last()), size.height); lineTo(x(pontos.first()), size.height); close() }
        drawPath(area, corPontos.copy(alpha = 0.12f))
        pontos.forEach { drawCircle(corPontos.copy(alpha = 0.55f), 2.5.dp.toPx(), Offset(x(it), y(it.valor))) }
        drawPath(linha, cor, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(cor, 6.dp.toPx(), Offset(x(pontos.last()), y(pontos.last().linha)))
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(Formato.diaCurto(inicio), style = MaterialTheme.typography.bodyMedium)
        Text(Formato.diaCurto(pontos.last().data), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Calorias de cada macro por dia, empilhadas, com a media e a meta embaixo. */
@Composable
fun SecaoMacros(dados: List<MacrosDoDia>, hoje: LocalDate, metas: Metas, dias: Int, aoMudarDias: (Int) -> Unit) = Secao("Macros") {
    val c = Tema.cores
    Segmentado(listOf(7 to "7 dias", 30 to "30 dias"), dias, aoMudarDias)
    val noPeriodo = dados.filter { it.data > hoje.minusDays(dias.toLong()) }
    if (noPeriodo.isEmpty()) { TextoSuave("Registre suas refeições para ver os macros aqui.", Modifier.padding(top = 10.dp)); return@Secao }
    val porDia = noPeriodo.associateBy { it.data }
    fun partes(m: MacrosDoDia) = listOf(m.proteina * Nutrientes.KCAL_PROTEINA to c.proteina, m.carbo * Nutrientes.KCAL_CARBO to c.carbo, m.gordura * Nutrientes.KCAL_GORDURA to c.gordura)
    val maximo = maxOf(metas.kcal * 1.1, noPeriodo.maxOf { m -> partes(m).sumOf { it.first } } * 1.05)
    Canvas(Modifier.fillMaxWidth().padding(top = 14.dp).height(140.dp).semantics { contentDescription = "Calorias de proteína, carboidrato e gordura nos últimos $dias dias" }) {
        val vao = (if (dias > 7) 2.5.dp else 8.dp).toPx()
        val largura = (size.width - vao * (dias - 1)) / dias
        repeat(dias) { i ->
            val m = porDia[hoje.minusDays(dias - 1L - i)] ?: return@repeat
            var base = size.height
            partes(m).forEach { (kcal, cor) ->
                val altura = (kcal / maximo * size.height).toFloat()
                // O risco claro separa as partes para quem nao distingue as cores.
                drawRect(cor, Offset(i * (largura + vao), base - altura), Size(largura, (altura - 1.5.dp.toPx()).coerceAtLeast(0f)))
                base -= altura
            }
        }
        val y = (size.height * (1 - metas.kcal / maximo)).toFloat()
        drawLine(c.texto, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(Formato.diaCurto(hoje.minusDays(dias - 1L)), style = MaterialTheme.typography.bodyMedium)
        Text("hoje", style = MaterialTheme.typography.bodyMedium)
    }
    Cartao {
        listOf(
            Triple("Proteína", noPeriodo.map { it.proteina }.average() to metas.proteina, c.proteina),
            Triple("Carbo", noPeriodo.map { it.carbo }.average() to metas.carbo, c.carbo),
            Triple("Gordura", noPeriodo.map { it.gordura }.average() to metas.gordura, c.gordura),
        ).forEachIndexed { i, (nome, valores, cor) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(cor))
                Text(nome, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text("${Formato.inteiro(valores.first)} g", style = MaterialTheme.typography.labelLarge)
                TextoSuave("meta ${Formato.inteiro(valores.second)} g")
            }
            if (i < 2) androidx.compose.material3.HorizontalDivider(color = c.linha)
        }
    }
    TextoSuave("Média dos dias com comida registrada. Linha tracejada: meta de calorias.", Modifier.padding(top = 8.dp))
}
