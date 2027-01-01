package io.github.mssmrc.macros.nucleo.perfil

import io.github.mssmrc.macros.nucleo.DataIso
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Usado so nas formulas de gasto e de gordura corporal, que foram medidas por sexo biologico. */
@Serializable
enum class Sexo { FEMININO, MASCULINO }

/** Movimento do dia a dia, SEM contar os treinos: eles entram a parte para nao somar duas vezes. */
@Serializable
enum class Atividade(val fator: Double) { SEDENTARIO(1.2), LEVE(1.375), MODERADO(1.55) }

/** [fatorCalorias] multiplica o gasto; [proteinaPorKg] em g por kg de peso de referencia. */
@Serializable
enum class Objetivo(val fatorCalorias: Double, val proteinaPorKg: Double) {
    PERDER(0.83, 2.0),
    MANTER(1.0, 1.6),
    GANHAR(1.07, 1.8),
}

@Serializable
data class Perfil(
    val sexo: Sexo,
    @Serializable(with = DataIso::class) val nascimento: LocalDate,
    val alturaCm: Double,
    /** Percentual de gordura (figura, medidas ou balanca). Nulo quando o usuario nao sabe. */
    val gorduraPct: Double? = null,
    val atividade: Atividade = Atividade.SEDENTARIO,
    val objetivo: Objetivo = Objetivo.MANTER,
    val gestanteOuLactante: Boolean = false,
    /** Meta escrita pela pessoa. Nulo usa a calculada. */
    val metaManual: Metas? = null,
    /** Correcao do gasto pelo peso real, em kcal, aceita pela pessoa (CorrecaoMeta). */
    val ajusteKcal: Int = 0,
    /** Dia em que a pessoa aceitou ou adiou a ultima correcao. */
    @Serializable(with = DataIso::class) val correcaoEm: LocalDate? = null,
) {
    fun idade(hoje: LocalDate): Int = ChronoUnit.YEARS.between(nascimento, hoje).toInt()

    /** A correcao foi medida contra a formula antiga: se a formula muda, ela deixa de valer. */
    fun comNovosDados(novo: Perfil): Perfil {
        val mesmaFormula = sexo == novo.sexo && nascimento == novo.nascimento && alturaCm == novo.alturaCm && gorduraPct == novo.gorduraPct && atividade == novo.atividade
        return if (mesmaFormula) novo else novo.copy(ajusteKcal = 0, correcaoEm = null)
    }

    fun imc(pesoKg: Double): Double = pesoKg / ((alturaCm / 100) * (alturaCm / 100))
}
