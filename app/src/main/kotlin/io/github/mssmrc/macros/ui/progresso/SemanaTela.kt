package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.LocalDate

/** O detalhe da linha Semana do Progresso: meta da semana, semana passada e macros. */
@Composable
fun SemanaTela(aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> ProgressoModelo(dep) }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    var diasDosMacros by rememberSaveable { mutableIntStateOf(7) }
    TelaInterna("Semana", aoVoltar) {
        estado?.let { e ->
            Secao("Meta da semana") { Semana(e) }
            e.semanaPassada?.let { SecaoSemanaPassada(it, e.agua) }
            SecaoMacros(e.macros, e.hoje, e.metas, diasDosMacros) { diasDosMacros = it }
        }
    }
}

@Composable
private fun Semana(e: EstadoProgresso) {
    val c = Tema.cores
    Text(textoSemana(e.semana.saldo, e.semana.sugestaoPorDia, e.metaKcal), Modifier.padding(bottom = 14.dp))
    val dias = (6L downTo 0).map { e.hoje.minusDays(it) }
    // Saldo do dia: o que comeu menos os treinos.
    fun saldo(dia: LocalDate) = ((e.kcalPorDia[dia] ?: 0.0) - (e.treinoPorDia[dia] ?: 0)).coerceAtLeast(0.0)
    val maximo = maxOf(e.metaKcal * 1.1, dias.maxOf(::saldo) * 1.05)
    val descricao = dias.joinToString { "${Formato.diaDaSemana(it)} ${Formato.inteiro(saldo(it))}" }
    Canvas(Modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = "Calorias por dia: $descricao" }) {
        val vao = 8.dp.toPx()
        val largura = (size.width - vao * 6) / 7
        val raio = CornerRadius(8.dp.toPx())
        dias.forEachIndexed { i, dia ->
            val kcal = saldo(dia)
            val altura = (kcal / maximo * size.height).toFloat()
            if (altura > 0) {
                val esquerda = i * (largura + vao)
                val cor = when { dia == e.hoje -> c.textoSuave.copy(alpha = 0.45f); kcal > e.metaKcal * 1.05 -> c.proteina; else -> c.carbo }
                drawPath(Path().apply { addRoundRect(RoundRect(Rect(esquerda, size.height - altura, esquerda + largura, size.height), topLeft = raio, topRight = raio)) }, cor)
            }
        }
        val y = (size.height * (1 - e.metaKcal / maximo)).toFloat()
        drawLine(c.texto, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        dias.forEach { TextoJusto(if (it == e.hoje) "hoje" else Formato.diaDaSemana(it), MaterialTheme.typography.bodyMedium, Modifier.weight(1f)) }
    }
    TextoSuave("Linha tracejada: meta de ${Formato.inteiro(e.metaKcal)} kcal por dia. A semana conta de segunda a domingo." +
        if (e.treinoPorDia.isEmpty()) "" else " As barras já descontam os treinos.", Modifier.padding(top = 8.dp))
}
