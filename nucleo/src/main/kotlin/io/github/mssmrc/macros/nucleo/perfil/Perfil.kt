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

/** [proteinaPorKg] em g por kg de peso de referencia. */
@Serializable
enum class Objetivo(val proteinaPorKg: Double) { PERDER(2.0), MANTER(1.6), GANHAR(1.8) }

/** Parte do gasto que sai para perder ou entra para ganhar. Os limites de seguranca valem para todos. */
@Serializable
enum class Ritmo(private val perder: Double, private val ganhar: Double) {
    LEVE(0.10, 0.05),
    MODERADO(0.17, 0.07),
    RAPIDO(0.25, 0.12);

    /** Multiplica o gasto. */
    fun fator(objetivo: Objetivo) = when (objetivo) {
        Objetivo.PERDER -> 1 - perder
        Objetivo.MANTER -> 1.0
        Objetivo.GANHAR -> 1 + ganhar
    }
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
    val ritmo: Ritmo = Ritmo.MODERADO,
    /** Onde a pessoa quer chegar ao perder ou ganhar peso. Nulo se ela nao escolheu. */
    val pesoDesejadoKg: Double? = null,
    /** Meta escrita pela pessoa. Nulo usa a calculada. */
    val metaManual: Metas? = null,
    /** Correcao do gasto pelo peso real, em kcal, aceita pela pessoa (CorrecaoMeta). */
    val ajusteKcal: Int = 0,
    /** Dia em que a pessoa aceitou ou adiou a ultima correcao. */
    @Serializable(with = DataIso::class) val correcaoEm: LocalDate? = null,
) {
    fun idade(hoje: LocalDate): Int = ChronoUnit.YEARS.between(nascimento, hoje).toInt()

    /**
     * A correcao foi medida contra a formula antiga: se a formula muda, ela deixa de valer.
     * O peso desejado e o ritmo valem para um objetivo: 70 kg para quem perdia nao serve para quem quer ganhar.
     */
    fun comNovosDados(dados: Perfil): Perfil {
        val novo = if (objetivo == dados.objetivo) dados else dados.copy(pesoDesejadoKg = null, ritmo = Ritmo.MODERADO)
        val mesmaFormula = sexo == novo.sexo && nascimento == novo.nascimento && alturaCm == novo.alturaCm && gorduraPct == novo.gorduraPct && atividade == novo.atividade
        return if (mesmaFormula) novo else novo.copy(ajusteKcal = 0, correcaoEm = null)
    }

    /** Chegou ao peso: as calorias passam a ser as do gasto, mesmo para quem escreveu a propria meta. */
    fun paraManter() = copy(objetivo = Objetivo.MANTER, pesoDesejadoKg = null, metaManual = null, ritmo = Ritmo.MODERADO)

    /** Menor de idade e gestante seguem orientacao de profissional, entao o app nao oferece ritmo. */
    fun escolheRitmo(hoje: LocalDate) = objetivo != Objetivo.MANTER && idade(hoje) >= 18 && !gestanteOuLactante

    fun imc(pesoKg: Double): Double = pesoKg / ((alturaCm / 100) * (alturaCm / 100))
}
