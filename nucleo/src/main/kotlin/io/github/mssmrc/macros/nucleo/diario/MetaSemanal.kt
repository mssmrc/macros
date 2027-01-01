package io.github.mssmrc.macros.nucleo.diario

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** Situacao da semana, de segunda a domingo. */
data class SituacaoSemana(
    val inicio: LocalDate,
    /** Meta somada dos sete dias, com os treinos ja feitos. */
    val metaTotal: Int,
    /** Soma do que ja foi comido, incluindo hoje. */
    val consumido: Int,
    /** Comeu menos (positivo) ou mais (negativo) que a meta nos dias anteriores registrados. */
    val saldo: Int,
    /** Calorias sugeridas para hoje e para cada dia que falta, sem contar treinos. */
    val sugestaoPorDia: Int,
)

/**
 * Distribui a sobra ou o excesso da semana pelos dias que faltam, em passos pequenos,
 * para um dia fora da meta nao virar um dia de jejum.
 */
object MetaSemanal {
    private const val AJUSTE_MAXIMO = 0.15

    /** Um dia com menos que isso da meta e tratado como registro incompleto e nao entra no saldo. */
    private const val FRACAO_DIA_COMPLETO = 0.5

    fun diaCompleto(kcal: Double?, metaDiaria: Int) = (kcal ?: 0.0) >= metaDiaria * FRACAO_DIA_COMPLETO

    /** @param extraPorDia calorias de treino que aumentaram a meta de cada dia. */
    fun calcular(hoje: LocalDate, metaDiaria: Int, piso: Int, kcalPorDia: Map<LocalDate, Double>, extraPorDia: Map<LocalDate, Int> = emptyMap()): SituacaoSemana {
        fun extra(d: LocalDate) = extraPorDia[d] ?: 0
        val inicio = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val passados = generateSequence(inicio) { it.plusDays(1) }.takeWhile { it < hoje }.toList()
        val saldo = passados.filter { diaCompleto(kcalPorDia[it], metaDiaria) }
            .sumOf { metaDiaria + extra(it) - kcalPorDia.getValue(it) }
        val restantes = 7 - passados.size
        val limite = metaDiaria * AJUSTE_MAXIMO
        val sugestao = metaDiaria + (saldo / restantes).coerceIn(-limite, limite)
        return SituacaoSemana(
            inicio = inicio,
            metaTotal = metaDiaria * 7 + (passados + hoje).sumOf(::extra),
            consumido = (passados + hoje).sumOf { kcalPorDia[it] ?: 0.0 }.roundToInt(),
            saldo = saldo.roundToInt(),
            sugestaoPorDia = ((sugestao / 10).roundToInt() * 10).coerceAtLeast(minOf(piso, metaDiaria)),
        )
    }
}
