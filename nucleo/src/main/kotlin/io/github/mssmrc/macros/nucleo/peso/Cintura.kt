package io.github.mssmrc.macros.nucleo.peso

import io.github.mssmrc.macros.nucleo.DataIso
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Medida da cintura, uma por dia. */
@Serializable
data class Cintura(@Serializable(with = DataIso::class) val data: LocalDate, val cm: Double) {
    companion object { val FAIXA = 40.0..250.0 }
}
