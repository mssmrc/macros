package io.github.mssmrc.macros.nucleo.diario

import io.github.mssmrc.macros.nucleo.alimento.somar
import io.github.mssmrc.macros.nucleo.perfil.Metas

/** Prato favorito ou alimento na porcao de costume, que ainda cabe hoje. */
data class Ideia(val nome: String, val itens: List<ItemComida>) {
    val nutrientes = itens.map { it.nutrientes }.somar()
}

/**
 * Escolhe, entre o que a pessoa ja come, o que melhor completa o dia. Nao e dieta: so ordena
 * as opcoes dela pelo que falta, com a proteina valendo o dobro por ser a mais dificil de completar.
 */
object IdeiasDoDia {
    private const val MAXIMO = 5
    /** Cafe sem acucar, folhas e temperos cabem sempre e nao ajudam. */
    private const val KCAL_MINIMA = 40.0
    private const val PESO_PROTEINA = 2.0

    fun escolher(metas: Metas, restante: Restante, opcoes: List<Ideia>): List<Ideia> = opcoes
        .filter { it.nutrientes.kcal in KCAL_MINIMA..restante.kcal.coerceAtLeast(0.0) && it.nutrientes.alcool < 1 }
        .map { it to nota(it, metas, restante) }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .map { it.first }
        .distinctBy { it.nome }
        .take(MAXIMO)

    /** Soma a parte da meta que a comida completa e desconta a que ela estoura. */
    private fun nota(i: Ideia, metas: Metas, r: Restante): Double {
        fun parte(tem: Double, falta: Double, meta: Int): Double {
            val util = tem.coerceAtMost(falta.coerceAtLeast(0.0))
            return (util - (tem - util)) / meta.coerceAtLeast(1)
        }
        val n = i.nutrientes
        // Passar da meta de proteina nao atrapalha: conta so o que ajuda.
        return parte(n.proteina, r.proteina, metas.proteina).coerceAtLeast(0.0) * PESO_PROTEINA + parte(n.carbo, r.carbo, metas.carbo) + parte(n.gordura, r.gordura, metas.gordura)
    }
}
