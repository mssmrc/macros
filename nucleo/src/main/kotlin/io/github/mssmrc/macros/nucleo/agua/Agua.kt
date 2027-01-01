package io.github.mssmrc.macros.nucleo.agua

import io.github.mssmrc.macros.nucleo.DataIso
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Um copo registrado. */
@Serializable
data class Copo(val id: Long, @Serializable(with = DataIso::class) val data: LocalDate, val ml: Int)

/** Tamanho do copo e meta do dia, os dois escolhidos pela pessoa. */
data class AjusteAgua(val copoMl: Int = 250, val metaMl: Int = 2000)

object RegrasAgua {
    val COPO = 10..3000
    val META = 250..10000

    /** "750 ml" ou "1,5 litro". */
    fun texto(ml: Int): String {
        if (ml < 1000) return "$ml ml"
        val litros = "%.2f".format(java.util.Locale.ROOT, ml / 1000.0).trimEnd('0').trimEnd('.').replace('.', ',')
        return if (ml < 2000) "$litros litro" else "$litros litros"
    }
}
