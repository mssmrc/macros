package io.github.mssmrc.macros.nucleo.alimento

import kotlinx.serialization.Serializable

/** Energia (kcal), nutrientes (gramas) e sodio (miligramas). Serve tanto para "por 100 g" quanto para totais. */
@Serializable
data class Nutrientes(
    val kcal: Double = 0.0,
    val proteina: Double = 0.0,
    val carbo: Double = 0.0,
    val gordura: Double = 0.0,
    val fibra: Double = 0.0,
    val alcool: Double = 0.0,
    val sodio: Double = 0.0,
) {
    operator fun plus(o: Nutrientes) = Nutrientes(
        kcal + o.kcal, proteina + o.proteina, carbo + o.carbo,
        gordura + o.gordura, fibra + o.fibra, alcool + o.alcool,
        sodio + o.sodio,
    )

    operator fun times(fator: Double) = Nutrientes(
        kcal * fator, proteina * fator, carbo * fator,
        gordura * fator, fibra * fator, alcool * fator,
        sodio * fator,
    )

    companion object {
        val ZERO = Nutrientes()

        /** Referencias da OMS para adultos: pelo menos isto de fibra (g) e no maximo isto de sodio (mg) por dia. */
        const val FIBRA_DIA = 25
        const val SODIO_DIA = 2000

        const val KCAL_PROTEINA = 4
        const val KCAL_CARBO = 4
        const val KCAL_GORDURA = 9
        const val KCAL_ALCOOL = 7

        /** Calorias calculadas pelos macros. Usada quando o rotulo nao informa a energia. */
        fun kcalDosMacros(proteina: Double, carbo: Double, gordura: Double, alcool: Double = 0.0) =
            proteina * KCAL_PROTEINA + carbo * KCAL_CARBO + gordura * KCAL_GORDURA + alcool * KCAL_ALCOOL
    }
}

fun Iterable<Nutrientes>.somar(): Nutrientes = fold(Nutrientes.ZERO, Nutrientes::plus)
