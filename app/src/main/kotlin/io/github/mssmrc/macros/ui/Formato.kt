package io.github.mssmrc.macros.ui

import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.alimento.Texto
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Numeros e datas como aparecem nas telas. */
object Formato {
    private val brasil: Locale = Locale.forLanguageTag("pt-BR")
    private val inteiros = NumberFormat.getIntegerInstance(brasil)

    fun inteiro(v: Double): String = inteiro(v.roundToInt())
    fun inteiro(v: Int): String = inteiros.format(v)
    fun kg(v: Double): String = String.format(brasil, "%.1f kg", v)

    /** "4 colheres de sopa, 100 g" ou "150 g". */
    fun porcao(p: Porcao, liquido: Boolean): String {
        val quantidade = "${Texto.numero(p.quantidade)} ${Texto.pluralMedida(p.medida.nome, p.quantidade)}"
        return if (p.medida.ehBase) quantidade else "$quantidade, ${inteiro(p.gramas)} ${if (liquido) "ml" else "g"}"
    }

    /** Aceita virgula ou ponto. Nulo se nao for um numero positivo. */
    fun lerNumero(texto: String): Double? = texto.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

    fun diaCompleto(d: LocalDate): String =
        d.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", brasil)).replace("-feira", "").replaceFirstChar { it.titlecase(brasil) }

    fun diaCurto(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMM", brasil)).removeSuffix(".")

    fun diaEHora(i: Instant): String = i.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d 'de' MMM, HH:mm", brasil)).replace(".", "")

    fun diaDaSemana(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.SHORT, brasil).removeSuffix(".")

    fun nomeDoDia(d: java.time.DayOfWeek): String = d.getDisplayName(TextStyle.FULL, brasil).removeSuffix("-feira")

    fun mesEAno(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("MMMM 'de' yyyy", brasil))

    fun relativo(d: LocalDate, hoje: LocalDate): String = when (d) {
        hoje -> "hoje"
        hoje.minusDays(1) -> "ontem"
        else -> "${diaDaSemana(d)}, ${diaCurto(d)}"
    }

    fun dias(n: Int): String = if (n == 1) "1 dia" else "$n dias"
}
