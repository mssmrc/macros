package io.github.mssmrc.macros.nucleo.peso

import io.github.mssmrc.macros.nucleo.DataIso
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

@Serializable
enum class Frequencia { SEMANAL, QUINZENAL, MENSAL }

/** Quando avisar para pesar. [diaSemana] (1 = segunda) vale para semana e quinzena; [diaMes], para o mes. */
@Serializable
data class LembretePeso(
    val frequencia: Frequencia = Frequencia.SEMANAL,
    val diaSemana: Int = 1,
    val diaMes: Int = 1,
    val horario: String = "07:00",
    /** De onde a quinzena e contada. */
    @Serializable(with = DataIso::class) val inicio: LocalDate = LocalDate.of(2027, 1, 1),
) {
    fun proximo(agora: ZonedDateTime): ZonedDateTime {
        val hora = LocalTime.parse(horario)
        fun em(d: LocalDate) = d.atTime(hora).atZone(agora.zone)
        val hoje = agora.toLocalDate()
        if (frequencia == Frequencia.MENSAL) {
            // Dia 31 em mes curto vira o ultimo dia.
            fun noMes(m: YearMonth) = em(m.atDay(diaMes.coerceIn(1, m.lengthOfMonth())))
            return noMes(YearMonth.from(hoje)).takeIf { it.isAfter(agora) } ?: noMes(YearMonth.from(hoje).plusMonths(1))
        }
        val passo = if (frequencia == Frequencia.SEMANAL) 7L else 14L
        val primeiro = inicio.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(diaSemana.coerceIn(1, 7))))
        val passados = Math.floorDiv(ChronoUnit.DAYS.between(primeiro, hoje), passo).coerceAtLeast(0)
        val atual = primeiro.plusDays(passados * passo)
        return em(atual).takeIf { it.isAfter(agora) } ?: em(atual.plusDays(passo))
    }
}
