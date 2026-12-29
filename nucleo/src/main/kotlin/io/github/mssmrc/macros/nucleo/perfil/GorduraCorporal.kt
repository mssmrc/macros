package io.github.mssmrc.macros.nucleo.perfil

import kotlin.math.log10

/** Formas de estimar o percentual de gordura sem aparelho. */
object GorduraCorporal {
    /** Valor aproximado de cada figura da tela de perfil, da mais magra para a mais gorda. */
    fun figuras(sexo: Sexo): List<Double> = when (sexo) {
        Sexo.MASCULINO -> listOf(12.0, 17.0, 22.0, 28.0, 35.0)
        Sexo.FEMININO -> listOf(20.0, 25.0, 30.0, 36.0, 43.0)
    }

    /**
     * Metodo da Marinha dos EUA (Hodgdon e Beckett, 1984), com medidas em cm.
     * Devolve nulo quando as medidas nao fazem sentido.
     */
    fun porMedidas(sexo: Sexo, alturaCm: Double, cinturaCm: Double, pescocoCm: Double, quadrilCm: Double? = null): Double? {
        val pct = when (sexo) {
            Sexo.MASCULINO -> {
                if (cinturaCm <= pescocoCm) return null
                495 / (1.0324 - 0.19077 * log10(cinturaCm - pescocoCm) + 0.15456 * log10(alturaCm)) - 450
            }
            Sexo.FEMININO -> {
                val soma = cinturaCm + (quadrilCm ?: return null) - pescocoCm
                if (soma <= 0) return null
                495 / (1.29579 - 0.35004 * log10(soma) + 0.22100 * log10(alturaCm)) - 450
            }
        }
        return pct.takeIf { it in 3.0..60.0 }
    }
}
