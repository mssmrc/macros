package io.github.mssmrc.macros.nucleo.diario

import java.time.LocalDate

/** Dias seguidos com pelo menos um registro. */
data class Ofensiva(val atual: Int, val recorde: Int, val registrouHoje: Boolean) {
    companion object {
        /** O dia de hoje sem registro ainda nao quebra a ofensiva: ela so cai amanha. */
        fun calcular(dias: Set<LocalDate>, hoje: LocalDate): Ofensiva {
            val registrouHoje = hoje in dias
            val fim = if (registrouHoje) hoje else hoje.minusDays(1)
            val atual = generateSequence(fim) { it.minusDays(1) }.takeWhile { it in dias }.count()

            var recorde = 0
            for (d in dias) {
                if (d > hoje || d.minusDays(1) in dias) continue
                recorde = maxOf(recorde, generateSequence(d) { it.plusDays(1) }.takeWhile { it in dias && it <= hoje }.count())
            }
            return Ofensiva(atual, recorde, registrouHoje)
        }
    }
}
