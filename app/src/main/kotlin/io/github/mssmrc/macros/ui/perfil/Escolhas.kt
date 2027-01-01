package io.github.mssmrc.macros.ui.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.perfil.Atividade
import io.github.mssmrc.macros.nucleo.perfil.Aviso
import io.github.mssmrc.macros.nucleo.perfil.CalculadoraMetas
import io.github.mssmrc.macros.nucleo.perfil.GorduraCorporal
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.ResultadoMetas
import io.github.mssmrc.macros.nucleo.perfil.Ritmo
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.DateTimeException
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

// Perguntas do perfil, usadas no cadastro inicial e na tela Perfil.

val FAIXA_ALTURA = 100.0..230.0

fun nome(o: Objetivo) = when (o) { Objetivo.PERDER -> "Perder"; Objetivo.MANTER -> "Manter"; Objetivo.GANHAR -> "Ganhar" }

fun texto(a: Aviso) = when (a) {
    Aviso.MENOR_DE_IDADE -> "Antes dos 18 anos, o app não reduz calorias. Procure um pediatra ou nutricionista."
    Aviso.GESTANTE_OU_LACTANTE -> "Na gestação e na amamentação, o app não reduz calorias. Siga a orientação do seu pré-natal."
    Aviso.ABAIXO_DO_PESO -> "Seu peso está abaixo do recomendado para a altura, então a meta não reduz calorias."
    Aviso.PISO_DE_CALORIAS -> "A meta parou no mínimo seguro de calorias. Para ir mais rápido, só com acompanhamento profissional."
    Aviso.RITMO_LIMITADO -> "A meta foi limitada para você não perder mais de 1% do peso por semana."
    Aviso.META_MANUAL_BAIXA -> "A meta que você definiu ficou abaixo do mínimo seguro para os seus dados atuais. Por isso, o app voltou a usar a meta calculada."
}

@Composable
fun EscolhaObjetivo(escolhido: Objetivo?, aoEscolher: (Objetivo) -> Unit) =
    Segmentado(Objetivo.entries.map { it to nome(it) }, escolhido, aoEscolher)

private fun nome(r: Ritmo) = when (r) { Ritmo.LEVE -> "Leve"; Ritmo.MODERADO -> "Moderado"; Ritmo.RAPIDO -> "Rápido" }

/** Leve, moderado ou rapido, com o que cada um da por dia e por semana. Nao aparece quando nao se aplica. */
@Composable
fun EscolhaRitmo(perfil: Perfil, pesoKg: Double, hoje: LocalDate, modifier: Modifier = Modifier, aoEscolher: (Ritmo) -> Unit) {
    val r = CalculadoraMetas.calcular(perfil, pesoKg, hoje)
    // Abaixo do peso, quem pediu para perder recebe a meta de manter.
    if (!perfil.escolheRitmo(hoje) || r.objetivo != perfil.objetivo) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Ritmo", style = MaterialTheme.typography.titleSmall)
        if (r.manual) TextoSuave("Com a meta definida por você, o ritmo depende das calorias que você escolheu.")
        else {
            Segmentado(Ritmo.entries.map { it to nome(it) }, perfil.ritmo, aoEscolher)
            Text(textoRitmo(r))
        }
    }
}

internal fun textoRitmo(r: ResultadoMetas): String {
    val porSemana = abs(r.metas.kcal - r.gasto) * 7 / CalculadoraMetas.KCAL_POR_KG
    val quanto = if (porSemana >= 0.95) "${Texto.numero(porSemana)} kg" else "${(porSemana * 20).roundToInt() * 50} g"
    return "${Formato.inteiro(r.metas.kcal)} kcal por dia, para ${if (r.objetivo == Objetivo.PERDER) "perder" else "ganhar"} cerca de $quanto por semana." +
        if (Aviso.PISO_DE_CALORIAS in r.avisos || Aviso.RITMO_LIMITADO in r.avisos) " Este é o máximo seguro para você: um ritmo mais rápido não muda a meta." else ""
}

@Composable
fun EscolhaSexo(escolhido: Sexo?, aoEscolher: (Sexo) -> Unit) =
    Segmentado(listOf(Sexo.FEMININO to "Feminino", Sexo.MASCULINO to "Masculino"), escolhido, aoEscolher)

@Composable
fun EscolhaRotina(escolhida: Atividade?, aoEscolher: (Atividade) -> Unit) {
    val opcoes = listOf(
        Triple(Atividade.SEDENTARIO, "Sentado quase o dia todo", "Escritório, estudo ou home office"),
        Triple(Atividade.LEVE, "Caminho um pouco", "De 6 a 8 mil passos por dia"),
        Triple(Atividade.MODERADO, "Em pé boa parte do dia", "Loja, cozinha, enfermagem, entregas"),
    )
    Cartao {
        opcoes.forEachIndexed { i, (valor, titulo, detalhe) ->
            Row(
                Modifier.fillMaxWidth().selectable(valor == escolhida, role = Role.RadioButton) { aoEscolher(valor) }.heightIn(min = 60.dp).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(titulo, style = MaterialTheme.typography.titleSmall)
                    TextoSuave(detalhe)
                }
                if (valor == escolhida) Icon(Icones.Certo, null, tint = Tema.cores.botao)
            }
            if (i < opcoes.lastIndex) HorizontalDivider(color = Tema.cores.linha)
        }
    }
}

/** Figuras, medidas com fita ou "não sei". */
@Composable
fun EscolhaGordura(sexo: Sexo, pct: Double?, alturaCm: Double?, aoEscolher: (Double?) -> Unit) {
    var medindo by rememberSaveable { mutableStateOf(false) }
    val figuras = GorduraCorporal.figuras(sexo)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        figuras.forEachIndexed { i, valor ->
            val marcada = pct == valor
            val cor = if (marcada) Tema.cores.noBotao else Tema.cores.textoSuave
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (marcada) Tema.cores.botao else Tema.cores.cartao)
                    .selectable(marcada, role = Role.RadioButton) { aoEscolher(valor) }
                    .semantics { contentDescription = "Cerca de ${valor.toInt()}% de gordura" }.padding(horizontal = 2.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FiguraCorporal(i, sexo, cor, Modifier.fillMaxWidth().height(96.dp))
                Text("${valor.toInt()}%", color = if (marcada) cor else Tema.cores.texto, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    if (pct != null && pct !in figuras) TextoSuave("Pelas medidas: cerca de ${Texto.numero(pct)}% de gordura.", Modifier.padding(top = 8.dp))
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        BotaoTexto("Calcular pelas medidas", { medindo = true })
        if (pct != null) BotaoTexto("Não sei", { aoEscolher(null) })
    }
    if (medindo) FolhaMedidas(sexo, alturaCm, { aoEscolher(it); medindo = false }) { medindo = false }
}

@Composable
private fun FolhaMedidas(sexo: Sexo, alturaInicial: Double?, aoUsar: (Double) -> Unit, aoFechar: () -> Unit) {
    var altura by rememberSaveable { mutableStateOf(alturaInicial?.let { Texto.numero(it) }.orEmpty()) }
    var pescoco by rememberSaveable { mutableStateOf("") }
    var cintura by rememberSaveable { mutableStateOf("") }
    var quadril by rememberSaveable { mutableStateOf("") }
    val numeros = listOf(altura, cintura, pescoco).map(Formato::lerNumero)
    val completas = numeros.all { it != null && it > 0 } && (sexo == Sexo.MASCULINO || quadril.isNotBlank())
    val pct = if (!completas) null else GorduraCorporal.porMedidas(sexo, numeros[0]!!, numeros[1]!!, numeros[2]!!, Formato.lerNumero(quadril))
    Folha("Calcular pelas medidas", aoFechar) {
        Campo(altura, { altura = it }, "Altura", unidade = "cm", numerico = true)
        Campo(pescoco, { pescoco = it }, "Pescoço", unidade = "cm", numerico = true)
        Campo(cintura, { cintura = it }, if (sexo == Sexo.MASCULINO) "Cintura, na altura do umbigo" else "Cintura, na parte mais fina", unidade = "cm", numerico = true)
        if (sexo == Sexo.FEMININO) Campo(quadril, { quadril = it }, "Quadril, na parte mais larga", unidade = "cm", numerico = true)
        TextoSuave(
            when {
                pct != null -> "Resultado: cerca de ${Texto.numero(pct)}% de gordura. Pode variar alguns pontos."
                completas -> "Essas medidas não combinam. Confira os valores."
                else -> "Use uma fita métrica, sem apertar."
            },
        )
        BotaoPrincipal("Usar este resultado", { pct?.let { aoUsar(Math.round(it * 10) / 10.0) } }, Modifier.fillMaxWidth(), ativo = pct != null)
    }
}

/** Campo de data so com numeros; as barras aparecem sozinhas. */
@Composable
fun CampoNascimento(digitos: String, aoMudar: (String) -> Unit) {
    val invalida = digitos.length == 8 && lerNascimento(digitos, LocalDate.now()) == null
    Campo(
        digitos, { aoMudar(it.filter(Char::isDigit).take(8)) }, "Nascimento (dia, mês e ano)",
        erro = if (invalida) "Confira a data." else null,
        teclado = KeyboardOptions(keyboardType = KeyboardType.Number), transformacao = MascaraData,
    )
}

fun lerNascimento(digitos: String, hoje: LocalDate): LocalDate? {
    if (digitos.length != 8) return null
    return try {
        LocalDate.of(digitos.substring(4).toInt(), digitos.substring(2, 4).toInt(), digitos.substring(0, 2).toInt())
            .takeIf { it > hoje.minusYears(110) && it < hoje.minusYears(10) }
    } catch (_: DateTimeException) { null }
}

fun escreverNascimento(d: LocalDate) = "%02d%02d%04d".format(d.dayOfMonth, d.monthValue, d.year)

internal object MascaraData : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val t = text.text
        val saida = buildString { t.forEachIndexed { i, c -> if (i == 2 || i == 4) append('/'); append(c) } }
        return TransformedText(AnnotatedString(saida), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset + (if (offset > 2) 1 else 0) + (if (offset > 4) 1 else 0)
            override fun transformedToOriginal(offset: Int) = (offset - (if (offset > 2) 1 else 0) - (if (offset > 5) 1 else 0)).coerceIn(0, t.length)
        })
    }
}
