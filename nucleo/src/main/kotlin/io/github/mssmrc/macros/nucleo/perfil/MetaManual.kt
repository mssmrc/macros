package io.github.mssmrc.macros.nucleo.perfil

import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import kotlin.math.max

/**
 * Meta escrita pela pessoa. Calorias e macros andam juntos: mudar um macro muda as calorias,
 * e mudar as calorias muda o carboidrato, que e o que sobra tambem na conta do app.
 */
object MetaManual {
    const val MAXIMO_KCAL = 8000

    fun comMacros(proteina: Int, carbo: Int, gordura: Int) =
        Metas(Nutrientes.kcalDosMacros(proteina.toDouble(), carbo.toDouble(), gordura.toDouble()).toInt(), proteina, carbo, gordura)

    fun comKcal(atual: Metas, kcal: Int): Metas {
        val doResto = atual.proteina * Nutrientes.KCAL_PROTEINA + atual.gordura * Nutrientes.KCAL_GORDURA
        return atual.copy(kcal = kcal, carbo = max(0, (kcal - doResto) / Nutrientes.KCAL_CARBO))
    }

    /** Proteina e gordura sozinhas ja passam das calorias pedidas. */
    fun macrosPassam(m: Metas) = m.proteina * Nutrientes.KCAL_PROTEINA + m.gordura * Nutrientes.KCAL_GORDURA > m.kcal + Nutrientes.KCAL_GORDURA

    fun valida(m: Metas, minimoKcal: Int) = m.kcal in minimoKcal..MAXIMO_KCAL && !macrosPassam(m)
}
