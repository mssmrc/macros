package io.github.mssmrc.macros.nucleo.peso

import io.github.mssmrc.macros.nucleo.perfil.CalculadoraMetas
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

/** Ate onde a pessoa chega se seguir a meta a risca. */
sealed interface Previsao {
    /** [manutencaoKcal]: gasto diario estimado ja com o peso desejado. */
    data class Chega(val semanas: Int, val data: LocalDate, val manutencaoKcal: Int) : Previsao
    data object Chegou : Previsao
    /** O peso para antes: a meta manual fica perto do gasto, ou o piso de calorias impede. */
    data object NaoChega : Previsao
}

/** Peso de hoje, o que a pessoa quer e a previsao. [desejado] nulo: ela nao escolheu ou nao se aplica. */
data class RumoPeso(val atual: Double, val desejado: Double?, val previsao: Previsao?)

/** Sugestao de peso e prazo. A origem dos numeros esta em docs/calculos.md. */
object PesoDesejado {
    private val IMC_SAUDAVEL = 18.5 to 24.9
    private const val IMC_MEIO = 22.0
    private const val IMC_MAXIMO_GANHO = 30.0
    private const val GORDURA_ALVO_MASCULINO = 0.18
    private const val GORDURA_ALVO_FEMININO = 0.25
    /** Parte da perda de peso que nao e gordura. */
    private const val PARTE_MAGRA = 0.25
    private const val DIFERENCA_MINIMA = 0.5
    private const val RITMO_MINIMO = 0.03
    private const val SEMANAS_MAXIMAS = 520

    private fun peso(imc: Double, p: Perfil) = imc * (p.alturaCm / 100) * (p.alturaCm / 100)

    /** Pesos com IMC saudavel para adultos desta altura. */
    fun faixaSaudavel(p: Perfil): ClosedFloatingPointRange<Double> = peso(IMC_SAUDAVEL.first, p)..peso(IMC_SAUDAVEL.second, p)

    /** Pesos que a pessoa pode escolher. Nulo quando a pergunta nao se aplica: manter, menor de idade, gestante ou ja no limite. */
    fun limites(p: Perfil, pesoKg: Double, hoje: LocalDate): ClosedFloatingPointRange<Double>? {
        if (p.idade(hoje) < 18 || p.gestanteOuLactante) return null
        val (menor, maior) = when (p.objetivo) {
            Objetivo.MANTER -> return null
            Objetivo.PERDER -> faixaSaudavel(p).start to pesoKg - DIFERENCA_MINIMA
            Objetivo.GANHAR -> pesoKg + DIFERENCA_MINIMA to max(peso(IMC_MAXIMO_GANHO, p), pesoKg * 1.15)
        }
        return if (menor <= maior) menor..maior else null
    }

    /** Nulo quando a pessoa ja esta em um peso bom e a escolha e so dela. */
    fun sugestao(p: Perfil, pesoKg: Double, hoje: LocalDate): Double? {
        val limites = limites(p, pesoKg, hoje) ?: return null
        val saudavel = faixaSaudavel(p)
        val pct = p.gorduraPct
        val alvo = when {
            p.objetivo == Objetivo.GANHAR -> peso(IMC_MEIO, p)
            pct != null -> porGordura(pesoKg, pct / 100, if (p.sexo == Sexo.MASCULINO) GORDURA_ALVO_MASCULINO else GORDURA_ALVO_FEMININO).coerceAtLeast(saudavel.start)
            pesoKg > saudavel.endInclusive -> saudavel.endInclusive
            else -> peso(IMC_MEIO, p)
        }
        return ((alvo * 2).roundToInt() / 2.0).takeIf { it in limites }
    }

    /** Peso em que a gordura chega a [alvo], contando que um quarto do que se perde e massa magra. */
    private fun porGordura(pesoKg: Double, gordura: Double, alvo: Double) =
        (pesoKg * (1 - gordura) - PARTE_MAGRA * pesoKg) / (1 - alvo - PARTE_MAGRA)

    /** Refaz a meta a cada semana com o peso novo, como o app faz quando a pessoa se pesa. */
    fun previsao(p: Perfil, pesoKg: Double, desejadoKg: Double, hoje: LocalDate): Previsao {
        val perder = desejadoKg < pesoKg
        if (p.objetivo == Objetivo.PERDER && !perder || p.objetivo == Objetivo.GANHAR && desejadoKg <= pesoKg) return Previsao.Chegou
        var peso = pesoKg
        for (semana in 0 until SEMANAS_MAXIMAS) {
            val dia = hoje.plusWeeks(semana.toLong())
            val r = CalculadoraMetas.calcular(p, peso, dia)
            val mudanca = (r.metas.kcal - r.gasto) * 7 / CalculadoraMetas.KCAL_POR_KG
            if (if (perder) mudanca > -RITMO_MINIMO else mudanca < RITMO_MINIMO) return Previsao.NaoChega
            val falta = desejadoKg - peso
            if (falta / mudanca <= 1) {
                val chegada = dia.plusDays((falta / mudanca * 7).roundToInt().toLong())
                val manter = CalculadoraMetas.calcular(p.copy(objetivo = Objetivo.MANTER, metaManual = null), desejadoKg, chegada).gasto
                return Previsao.Chega(semana + 1, chegada, (manter / 10.0).roundToInt() * 10)
            }
            peso += mudanca
        }
        return Previsao.NaoChega
    }

    fun rumo(p: Perfil, pesoKg: Double, hoje: LocalDate): RumoPeso {
        val desejado = p.pesoDesejadoKg?.takeIf { p.objetivo != Objetivo.MANTER && p.idade(hoje) >= 18 && !p.gestanteOuLactante }
        return RumoPeso(pesoKg, desejado, desejado?.let { previsao(p, pesoKg, it, hoje) })
    }
}
