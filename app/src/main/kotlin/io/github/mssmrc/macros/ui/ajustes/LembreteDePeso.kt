package io.github.mssmrc.macros.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.peso.Frequencia
import io.github.mssmrc.macros.nucleo.peso.LembretePeso
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime

/** "Todo mês, dia 5, às 07:00". */
internal fun textoLembrete(l: LembretePeso?): String {
    if (l == null) return "Desligado. Escolha de quanto em quanto tempo."
    val dia = Formato.nomeDoDia(DayOfWeek.of(l.diaSemana))
    return when (l.frequencia) {
        Frequencia.SEMANAL -> "Toda semana, $dia, às ${l.horario}"
        Frequencia.QUINZENAL -> "A cada duas semanas, $dia, às ${l.horario}"
        Frequencia.MENSAL -> "Todo mês, dia ${l.diaMes}, às ${l.horario}"
    }
}

/** Linha que mostra e muda o lembrete. Aparece no Progresso e em Refeicoes e lembretes. */
@Composable
fun LinhaLembretePeso(atual: LembretePeso?, aoSalvar: (LembretePeso?) -> Unit) {
    var aberta by rememberSaveable { mutableStateOf(false) }
    val pedirPermissao = pedidoDeNotificacao()
    Cartao { Linha("Lembrete de peso e medidas", detalhe = textoLembrete(atual), aoTocar = { aberta = true }) { androidx.compose.material3.Icon(Icones.Lapis, null) } }
    if (aberta) FolhaLembrete(atual, { if (it != null) pedirPermissao(); aoSalvar(it); aberta = false }) { aberta = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaLembrete(atual: LembretePeso?, aoSalvar: (LembretePeso?) -> Unit, aoFechar: () -> Unit) {
    val inicial = atual ?: LembretePeso()
    var frequencia by rememberSaveable { mutableStateOf(inicial.frequencia) }
    var diaSemana by rememberSaveable { mutableIntStateOf(inicial.diaSemana) }
    var diaMes by rememberSaveable { mutableStateOf("${inicial.diaMes}") }
    val horario = rememberTimePickerState(inicial.horario.substringBefore(':').toInt(), inicial.horario.substringAfter(':').toInt(), is24Hour = true)
    val dia = diaMes.toIntOrNull()?.takeIf { it in 1..31 }
    // A quinzena so recomeca a contar se a pessoa mexer nela.
    val inicio = if (atual != null && atual.frequencia == frequencia && atual.diaSemana == diaSemana) atual.inicio else LocalDate.now()
    val novo = LembretePeso(frequencia, diaSemana, dia ?: inicial.diaMes, "%02d:%02d".format(horario.hour, horario.minute), inicio)

    Folha("Lembrete de peso e medidas", aoFechar) {
        Segmentado(listOf(Frequencia.SEMANAL to "Semanal", Frequencia.QUINZENAL to "Quinzenal", Frequencia.MENSAL to "Mensal"), frequencia, { frequencia = it })
        if (frequencia == Frequencia.MENSAL) Campo(
            diaMes, { diaMes = it.filter(Char::isDigit).take(2) }, "Dia do mês", numerico = true, erro = "De 1 a 31.".takeIf { diaMes.isNotEmpty() && dia == null },
        ) else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DayOfWeek.entries.forEach { d -> Etiqueta(Formato.nomeDoDia(d), { diaSemana = d.value }, marcada = d.value == diaSemana) }
        }
        TimeInput(horario, Modifier.align(Alignment.CenterHorizontally))
        if (frequencia != Frequencia.MENSAL || dia != null) Text("Próximo aviso: ${Formato.diaCompleto(novo.proximo(ZonedDateTime.now()).toLocalDate()).replaceFirstChar(Char::lowercase)}, às ${novo.horario}.")
        if (frequencia != Frequencia.SEMANAL) TextoSuave("Para prever seu peso pelo ritmo real e conferir se a sua meta está certa, o app precisa de uma pesagem por semana.")
        BotaoPrincipal("Salvar", { aoSalvar(novo) }, Modifier.fillMaxWidth(), ativo = frequencia != Frequencia.MENSAL || dia != null)
        if (atual != null) BotaoTexto("Desligar lembrete", { aoSalvar(null) }, Modifier.align(Alignment.CenterHorizontally))
    }
}
