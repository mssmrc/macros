package io.github.mssmrc.macros.nucleo.peso

import io.github.mssmrc.macros.nucleo.DataIso
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.pow

@Serializable
data class Pesagem(@Serializable(with = DataIso::class) val data: LocalDate, val kg: Double)

data class PontoTendencia(val data: LocalDate, val pesoKg: Double, val tendenciaKg: Double)

/** Suaviza o sobe e desce da balanca (agua, sal, intestino) com media movel exponencial. */
object TendenciaPeso {
    /** Peso de cada dia novo na media. Menor = curva mais lisa. */
    private const val ALFA = 0.1
    private const val DIAS_MINIMOS = 7

    fun calcular(pesagens: List<Pesagem>): List<PontoTendencia> {
        var tendencia = 0.0
        var anterior: LocalDate? = null
        return pesagens.sortedBy { it.data }.map { p ->
            val ultima = anterior
            tendencia = if (ultima == null) p.kg else {
                // Dias sem pesagem contam: depois de uma pausa longa a media anda mais rapido.
                val dias = ChronoUnit.DAYS.between(ultima, p.data).coerceAtLeast(1)
                val alfa = 1 - (1 - ALFA).pow(dias.toDouble())
                tendencia + alfa * (p.kg - tendencia)
            }
            anterior = p.data
            PontoTendencia(p.data, p.kg, tendencia)
        }
    }

    /** Ritmo em kg por semana nos ultimos [dias], por regressao linear. Nulo com poucos dados. */
    fun ritmoSemanal(pesagens: List<Pesagem>, dias: Long = 28): Double? {
        val ultima = pesagens.maxOfOrNull { it.data } ?: return null
        val janela = pesagens.filter { it.data > ultima.minusDays(dias) }
        val inicio = janela.minOf { it.data }
        if (janela.size < 3 || ChronoUnit.DAYS.between(inicio, ultima) < DIAS_MINIMOS) return null
        val x = janela.map { ChronoUnit.DAYS.between(inicio, it.data).toDouble() }
        val y = janela.map { it.kg }
        val mx = x.average()
        val my = y.average()
        val inclinacao = x.indices.sumOf { (x[it] - mx) * (y[it] - my) } / x.sumOf { (it - mx) * (it - mx) }
        return inclinacao * 7
    }
}
