package io.github.mssmrc.macros.nucleo.peso

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/** Reta que melhor passa por medidas feitas em dias diferentes. Precisa de pelo menos tres. */
class Reta private constructor(
    /** Mudanca por dia. */
    val porDia: Double,
    /** Margem de erro de [porDia]. */
    val erroPorDia: Double,
    val dias: Long,
) {
    val mudanca get() = porDia * dias
    /** A mudanca e maior do que o acaso das medidas explicaria. */
    val mudou get() = abs(porDia) >= CERTEZA * erroPorDia

    companion object {
        /** Quantas margens de erro o app exige antes de tirar uma conclusao. */
        const val CERTEZA = 1.5
        /** Oscilacao normal da balanca, em kg, mesmo quando poucas pesagens parecem alinhadas. */
        const val OSCILACAO_KG = 0.4

        /** @param oscilacao erro minimo de cada medida, na mesma unidade dos valores. */
        fun por(medidas: List<Pair<LocalDate, Double>>, oscilacao: Double): Reta {
            val inicio = medidas.minOf { it.first }
            val x = medidas.map { ChronoUnit.DAYS.between(inicio, it.first).toDouble() }
            val y = medidas.map { it.second }
            val mx = x.average()
            val my = y.average()
            val sxx = x.sumOf { (it - mx) * (it - mx) }
            val b = x.indices.sumOf { (x[it] - mx) * (y[it] - my) } / sxx
            val residuo = sqrt(x.indices.sumOf { i -> (y[i] - my - b * (x[i] - mx)).let { it * it } } / (x.size - 2))
            return Reta(b, max(residuo, oscilacao) / sqrt(sxx), x.max().toLong())
        }
    }
}
