package io.github.mssmrc.macros.nucleo.agua

import io.github.mssmrc.macros.nucleo.DataIso
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Um copo registrado. */
@Serializable
data class Copo(val id: Long, @Serializable(with = DataIso::class) val data: LocalDate, val ml: Int)

/** Tamanho do copo, meta do dia e lembrete, escolhidos pela pessoa. */
data class AjusteAgua(val copoMl: Int = 250, val metaMl: Int = 2000, val lembrete: Boolean = false)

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

/**
 * Confere a agua quatro vezes por dia e so avisa quem esta atras. O esperado cresce por igual das
 * 8 h as 22 h; um copo de diferenca ainda conta como em dia.
 */
object LembreteAgua {
    val HORARIOS = listOf(10, 13, 16, 19).map { LocalTime.of(it, 0) }
    private const val COMECO = 8
    private const val FIM = 22

    fun proximo(agora: ZonedDateTime): ZonedDateTime =
        (HORARIOS.map { agora.toLocalDate().atTime(it) } + agora.toLocalDate().plusDays(1).atTime(HORARIOS.first())).map { it.atZone(agora.zone) }.first { it.isAfter(agora) }

    fun esperadoMl(metaMl: Int, hora: LocalTime): Int =
        (metaMl * ((hora.toSecondOfDay() / 3600.0 - COMECO) / (FIM - COMECO)).coerceIn(0.0, 1.0)).toInt()

    /** Fora do dia nao avisa: o Android pode entregar o alarme com atraso. */
    fun atrasado(bebidoMl: Int, a: AjusteAgua, hora: LocalTime) =
        a.lembrete && hora.hour in COMECO until FIM && bebidoMl < a.metaMl && esperadoMl(a.metaMl, hora) - bebidoMl >= minOf(a.copoMl, a.metaMl / 10)
}
