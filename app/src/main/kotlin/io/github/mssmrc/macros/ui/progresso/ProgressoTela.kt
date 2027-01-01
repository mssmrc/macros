package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.peso.Cintura
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.PontoTendencia
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun ProgressoTela() {
    val modelo = modelo { dep, _ -> ProgressoModelo(dep) }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    estado?.let { ProgressoConteudo(it, modelo::pesar, modelo::apagar, modelo::medirCintura, modelo::apagarCintura) }
}

@Composable
fun ProgressoConteudo(
    e: EstadoProgresso, aoPesar: (LocalDate, Double) -> Unit, aoApagar: (LocalDate) -> Unit, aoMedir: (LocalDate, Double) -> Unit, aoApagarCintura: (LocalDate) -> Unit,
) {
    var diasDosMacros by rememberSaveable { mutableStateOf(7) }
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
            if (e.pontos.size >= 2) GraficoLinha(
                e.pontos.map { PontoGrafico(it.data, it.pesoKg, it.tendenciaKg) },
                "Peso médio de ${Formato.kg(e.pontos.first().tendenciaKg)} para ${Formato.kg(e.pontos.last().tendenciaKg)}", Tema.cores.destaque, Color.White,
            )
            else Text("Pese-se uma vez por semana, em jejum, para ver a curva aqui.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Secao("Meta da semana") { Semana(e) }
        SecaoMacros(e.macros, e.hoje, e.metas, diasDosMacros) { diasDosMacros = it }
        SecaoCintura(e.cinturas, { folha = "cintura" }) { folha = "cinturas" }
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
        "cintura" -> FolhaCintura(e.cinturas.lastOrNull()?.cm, { aoMedir(e.hoje, it); folha = null }) { folha = null }
        "cinturas" -> Folha("Medidas da cintura", { folha = null }) {
            e.cinturas.asReversed().forEach { m ->
                Linha("${Texto.numero(m.cm)} cm", detalhe = Formato.diaCompleto(m.data)) { BotaoIcone(Icones.Lixeira, "Apagar medida de ${Formato.diaCurto(m.data)}", { aoApagarCintura(m.data) }) }
            }
        }
        "lista" -> FolhaPesagens(e.pesagens, aoApagar) { folha = null }
    }
}

private fun textoRitmo(kgPorSemana: Double): String {
    val valor = Texto.numero(abs(kgPorSemana), 1)
    return if (valor == "0") "estável" else "${if (kgPorSemana < 0) "−" else "+"}$valor kg por semana"
}

@Composable
private fun SecaoCintura(cinturas: List<Cintura>, aoMedir: () -> Unit, aoVerTodas: () -> Unit) = Secao("Cintura") {
    val ultima = cinturas.lastOrNull()
    if (ultima == null) TextoSuave("Meça na altura do umbigo, uma vez por semana. A cintura mostra mudanças que a balança não mostra.")
    else Cartao(margem = PaddingValues(16.dp)) {
        Text("${Texto.numero(ultima.cm)} cm", style = MaterialTheme.typography.titleLarge)
        if (cinturas.size >= 2) {
            val diferenca = Texto.numero(abs(ultima.cm - cinturas.first().cm))
            TextoSuave(if (diferenca == "0") "Igual à primeira medida." else "$diferenca cm a ${if (ultima.cm < cinturas.first().cm) "menos" else "mais"} desde ${Formato.diaCurto(cinturas.first().data)}.")
            GraficoLinha(cinturas.map { PontoGrafico(it.data, it.cm) }, "Cintura de ${Texto.numero(cinturas.first().cm)} para ${Texto.numero(ultima.cm)} centímetros", Tema.cores.botao, Tema.cores.botao)
        } else TextoSuave("Medida em ${Formato.diaCurto(ultima.data)}. Com a segunda, aparece a curva.")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BotaoTexto("Medir hoje", aoMedir, icone = Icones.Mais)
        if (cinturas.isNotEmpty()) BotaoTexto("Ver medidas", aoVerTodas)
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

@Composable
private fun FolhaCintura(ultima: Double?, aoSalvar: (Double) -> Unit, aoFechar: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf(ultima?.let { Texto.numero(it) }.orEmpty()) }
    val cm = Formato.lerNumero(texto)?.takeIf { it in Cintura.FAIXA }
    Folha("Cintura de hoje", aoFechar) {
        Campo(texto, { texto = it }, "Cintura", unidade = "cm", numerico = true)
        TextoSuave("Use uma fita métrica na altura do umbigo, sem apertar, depois de soltar o ar.")
        BotaoPrincipal("Salvar", { cm?.let(aoSalvar) }, Modifier.fillMaxWidth(), ativo = cm != null)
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
