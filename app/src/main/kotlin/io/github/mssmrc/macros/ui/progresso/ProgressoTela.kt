package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.PontoTendencia
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

@Composable
fun ProgressoTela() {
    val modelo = modelo { dep, _ -> ProgressoModelo(dep) }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    estado?.let { ProgressoConteudo(it, modelo::pesar, modelo::apagar) }
}

@Composable
fun ProgressoConteudo(e: EstadoProgresso, aoPesar: (LocalDate, Double) -> Unit, aoApagar: (LocalDate) -> Unit) {
    var folha by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        Cabecalho {
            BarraTitulo("Progresso") { BotaoCabecalho("Pesar hoje", { folha = "pesar" }, icone = Icones.Mais) }
            val ultimo = e.pontos.lastOrNull() ?: e.pesagens.lastOrNull()?.let { PontoTendencia(it.data, it.kg, it.kg) }
            Text("Peso médio", Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(ultimo?.let { Formato.kg(it.tendenciaKg) } ?: "–", style = MaterialTheme.typography.displayMedium)
                e.ritmoSemanal?.let { Text(textoRitmo(it), Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.labelMedium) }
            }
            if (e.pontos.size >= 2) GraficoPeso(e.pontos)
            else Text("Pese-se uma vez por semana, em jejum, para ver a curva aqui.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Secao("Meta da semana") { Semana(e) }
        Secao("Ofensiva") {
            Cartao(cor = Tema.cores.suave) {
                Linha(
                    if (e.ofensiva.atual == 0) "Comece hoje" else "${Formato.dias(e.ofensiva.atual)} registrando",
                    detalhe = when {
                        !e.ofensiva.registrouHoje && e.ofensiva.atual > 0 -> "Registre algo hoje para continuar."
                        e.ofensiva.recorde > e.ofensiva.atual -> "Seu recorde é de ${Formato.dias(e.ofensiva.recorde)}."
                        e.ofensiva.atual > 1 -> "É o seu recorde."
                        else -> "Um registro por dia já conta."
                    },
                ) { androidx.compose.material3.Icon(Icones.Fogo, null) }
            }
        }
        if (e.pesagens.isNotEmpty()) BotaoTexto("Ver todas as pesagens", { folha = "lista" }, Modifier.padding(horizontal = MargemTela - 4.dp, vertical = 12.dp))
    }
    when (folha) {
        "pesar" -> FolhaPeso(e.pesagens.lastOrNull()?.kg, { aoPesar(e.hoje, it); folha = null }) { folha = null }
        "lista" -> FolhaPesagens(e.pesagens, aoApagar) { folha = null }
    }
}

private fun textoRitmo(kgPorSemana: Double): String {
    val valor = Texto.numero(abs(kgPorSemana), 1)
    return if (valor == "0") "estável" else "${if (kgPorSemana < 0) "−" else "+"}$valor kg por semana"
}

@Composable
private fun GraficoPeso(pontos: List<PontoTendencia>) {
    val destaque = Tema.cores.destaque
    val inicio = pontos.first().data
    val total = ChronoUnit.DAYS.between(inicio, pontos.last().data).coerceAtLeast(1).toFloat()
    val valores = pontos.flatMap { listOf(it.pesoKg, it.tendenciaKg) }
    val folga = ((valores.max() - valores.min()) * 0.1).coerceAtLeast(0.3)
    val minimo = valores.min() - folga
    val faixa = valores.max() + folga - minimo
    Canvas(
        Modifier.fillMaxWidth().height(116.dp).padding(top = 10.dp)
            .semantics { contentDescription = "Peso médio de ${Formato.kg(pontos.first().tendenciaKg)} para ${Formato.kg(pontos.last().tendenciaKg)}" },
    ) {
        val margem = 6.dp.toPx()
        fun x(p: PontoTendencia) = margem + ChronoUnit.DAYS.between(inicio, p.data) / total * (size.width - 2 * margem)
        fun y(v: Double) = (size.height * (1 - (v - minimo) / faixa)).toFloat()
        val linha = Path().apply { pontos.forEachIndexed { i, p -> if (i == 0) moveTo(x(p), y(p.tendenciaKg)) else lineTo(x(p), y(p.tendenciaKg)) } }
        val area = Path().apply { addPath(linha); lineTo(x(pontos.last()), size.height); lineTo(x(pontos.first()), size.height); close() }
        drawPath(area, Color.White.copy(alpha = 0.12f))
        pontos.forEach { drawCircle(Color.White.copy(alpha = 0.55f), 2.5.dp.toPx(), Offset(x(it), y(it.pesoKg))) }
        drawPath(linha, destaque, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(destaque, 6.dp.toPx(), Offset(x(pontos.last()), y(pontos.last().tendenciaKg)))
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(Formato.diaCurto(inicio), style = MaterialTheme.typography.bodyMedium)
        Text(Formato.diaCurto(pontos.last().data), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Frase curta sobre a semana. Fica separada para poder ser testada. */
internal fun textoSemana(saldo: Int, sugestao: Int, meta: Int): String = when {
    saldo == 0 -> "Sua meta é de ${Formato.inteiro(meta)} kcal por dia. O saldo da semana aparece aqui a partir do segundo dia registrado."
    abs(saldo) < 100 -> "Você está dentro da meta. Siga com ${Formato.inteiro(meta)} kcal por dia."
    saldo < 0 -> "Você está ${Formato.inteiro(-saldo)} kcal acima. Com ${Formato.inteiro(sugestao)} kcal por dia até domingo, a semana se aproxima da meta."
    else -> "Você está ${Formato.inteiro(saldo)} kcal abaixo. Pode comer ${Formato.inteiro(sugestao)} kcal por dia até domingo."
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
        dias.forEach { Text(if (it == e.hoje) "hoje" else Formato.diaDaSemana(it), Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1, softWrap = false, style = MaterialTheme.typography.bodyMedium) }
    }
    TextoSuave("Linha tracejada: meta de ${Formato.inteiro(e.metaKcal)} kcal por dia. A semana conta de segunda a domingo." +
        if (e.treinoPorDia.isEmpty()) "" else " As barras já descontam os treinos.", Modifier.padding(top = 8.dp))
}

@Composable
private fun FolhaPeso(ultimo: Double?, aoSalvar: (Double) -> Unit, aoFechar: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf(ultimo?.let { Texto.numero(it) }.orEmpty()) }
    val kg = Formato.lerNumero(texto)?.takeIf { it in FAIXA_PESO }
    fun passo(v: Double) { texto = Texto.numero(((kg ?: ultimo ?: 70.0) + v).coerceIn(FAIXA_PESO)) }
    Folha("Peso de hoje", aoFechar) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotaoIcone(Icones.Menos, "Diminuir 100 gramas", { passo(-0.1) })
            Campo(texto, { texto = it }, "Peso", Modifier.weight(1f), "kg", true)
            BotaoIcone(Icones.Mais, "Aumentar 100 gramas", { passo(0.1) })
        }
        TextoSuave("Oscilar de um dia para o outro é normal. O app usa a média.")
        BotaoPrincipal("Salvar", { kg?.let(aoSalvar) }, Modifier.fillMaxWidth(), ativo = kg != null)
    }
}

val FAIXA_PESO = 25.0..350.0

@Composable
private fun FolhaPesagens(pesagens: List<Pesagem>, aoApagar: (LocalDate) -> Unit, aoFechar: () -> Unit) {
    Folha("Pesagens", aoFechar) {
        pesagens.asReversed().forEach { p ->
            Linha(Formato.kg(p.kg), detalhe = Formato.diaCompleto(p.data)) {
                // Sem nenhum peso nao ha como calcular a meta.
                if (pesagens.size > 1) BotaoIcone(Icones.Lixeira, "Apagar pesagem de ${Formato.diaCurto(p.data)}", { aoApagar(p.data) })
            }
        }
    }
}
