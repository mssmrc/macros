package io.github.mssmrc.macros.nucleo.relatorio

import io.github.mssmrc.macros.nucleo.diario.MetaSemanal
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.PontoTendencia
import io.github.mssmrc.macros.nucleo.peso.TendenciaPeso
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** Peso medio antes e depois. A diferenca usa a media, para a agua do corpo nao enganar. */
data class MudancaPeso(val antes: PontoTendencia, val depois: PontoTendencia) {
    val kg get() = depois.tendenciaKg - antes.tendenciaKg
}

/** Uma semana inteira, de segunda a domingo. As medias sao por dia. */
data class ResumoSemana(
    val inicio: LocalDate,
    /** Dias com comida suficiente para entrar na media. */
    val diasCompletos: Int,
    val metas: Metas,
    /** Comido menos os treinos, como no resto do app. */
    val kcal: Int,
    val proteina: Int,
    /** So dos dias em que a pessoa registrou agua. */
    val aguaMl: Int?,
    val peso: MudancaPeso?,
) {
    val fim: LocalDate get() = inicio.plusDays(6)

    companion object {
        private const val DIAS_MINIMOS = 3

        fun inicioDaSemanaPassada(hoje: LocalDate): LocalDate = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)

        /** Nulo com menos de tres dias completos: a media nao diria nada. */
        fun calcular(
            inicio: LocalDate, metas: Metas, kcalPorDia: Map<LocalDate, Double>, proteinaPorDia: Map<LocalDate, Double>,
            treinoPorDia: Map<LocalDate, Int>, aguaPorDia: Map<LocalDate, Int>, pesagens: List<Pesagem>,
        ): ResumoSemana? {
            val semana = (0L..6L).map(inicio::plusDays)
            val completos = semana.filter { MetaSemanal.diaCompleto(kcalPorDia[it], metas.kcal) }
            if (completos.size < DIAS_MINIMOS) return null
            return ResumoSemana(
                inicio, completos.size, metas,
                kcal = completos.map { kcalPorDia.getValue(it) - (treinoPorDia[it] ?: 0) }.average().roundToInt(),
                proteina = completos.map { proteinaPorDia[it] ?: 0.0 }.average().roundToInt(),
                aguaMl = semana.mapNotNull { aguaPorDia[it] }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                peso = mudanca(TendenciaPeso.calcular(pesagens), inicio),
            )
        }

        /** Da ultima pesagem antes da semana (ou da primeira dela) ate a ultima da semana. */
        private fun mudanca(pontos: List<PontoTendencia>, inicio: LocalDate): MudancaPeso? {
            val daSemana = pontos.filter { it.data >= inicio && it.data < inicio.plusWeeks(1) }
            val depois = daSemana.lastOrNull() ?: return null
            val antes = pontos.lastOrNull { it.data < inicio } ?: daSemana.first()
            return if (antes.data == depois.data) null else MudancaPeso(antes, depois)
        }
    }
}
