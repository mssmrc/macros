package io.github.mssmrc.macros.nucleo.perfil

import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Protecoes que mudaram a meta. O texto mostrado fica na interface. */
enum class Aviso {
    MENOR_DE_IDADE,
    GESTANTE_OU_LACTANTE,
    ABAIXO_DO_PESO,
    PISO_DE_CALORIAS,
    RITMO_LIMITADO,
    /** A meta escrita pela pessoa ficou abaixo do minimo dela, e a calculada voltou a valer. */
    META_MANUAL_BAIXA,
}

/** Meta de um dia, em numeros inteiros. */
@Serializable
data class Metas(val kcal: Int, val proteina: Int, val carbo: Int, val gordura: Int) {
    /** Calorias extras (treino do relogio) entram na energia e viram carboidrato. */
    fun comExtra(kcalExtra: Int) =
        if (kcalExtra <= 0) this else copy(kcal = kcal + kcalExtra, carbo = carbo + kcalExtra / Nutrientes.KCAL_CARBO)
}

data class ResultadoMetas(
    val taxaBasal: Int,
    /** Ja com a correcao pelo peso real, se houver. */
    val gasto: Int,
    /** Objetivo realmente usado: as protecoes podem trocar PERDER por MANTER. */
    val objetivo: Objetivo,
    val metas: Metas,
    /** O que o app calcula, mesmo quando [metas] foi escrita pela pessoa. */
    val calculadas: Metas,
    val manual: Boolean,
    /** Menos calorias que isso nao pode na meta manual. */
    val minimoManual: Int,
    /** Menor valor de calorias que o app sugere para esta pessoa. */
    val piso: Int,
    val avisos: Set<Aviso>,
)

/**
 * Transforma perfil e peso em metas do dia. Todas as constantes ficam no topo
 * e a origem de cada uma esta em docs/calculos.md.
 */
object CalculadoraMetas {
    const val KCAL_POR_KG = 7700.0
    private const val PISO_FEMININO = 1200
    private const val PISO_MASCULINO = 1500
    private const val PERDA_MAXIMA_SEMANAL = 0.01
    private const val IMC_MINIMO = 18.5
    private const val GORDURA_MIN_FRACAO = 0.25
    private const val GORDURA_MIN_POR_KG = 0.7
    private const val PROTEINA_MAX_FRACAO = 0.40

    fun calcular(perfil: Perfil, pesoKg: Double, hoje: LocalDate): ResultadoMetas {
        val avisos = mutableSetOf<Aviso>()
        val basal = taxaBasal(perfil, pesoKg, hoje)
        val gastoDaFormula = basal * perfil.atividade.fator
        val objetivo = objetivoSeguro(perfil, pesoKg, hoje, avisos)
        // Quem nao pode ter deficit tambem nao recebe correcao para baixo.
        val gasto = gastoDaFormula + if (avisos.isEmpty()) perfil.ajusteKcal else max(perfil.ajusteKcal, 0)
        val piso = min(if (perfil.sexo == Sexo.FEMININO) PISO_FEMININO else PISO_MASCULINO, gastoDaFormula.roundToInt())

        var kcal = gasto * (if (perfil.escolheRitmo(hoje)) perfil.ritmo else Ritmo.MODERADO).fator(objetivo)
        val semDeficit = avisos.isNotEmpty()
        if (semDeficit) kcal = max(kcal, gasto)
        val menorPeloRitmo = gasto - pesoKg * PERDA_MAXIMA_SEMANAL * KCAL_POR_KG / 7
        if (kcal < menorPeloRitmo) { kcal = menorPeloRitmo; avisos += Aviso.RITMO_LIMITADO }
        if (kcal < piso) { kcal = piso.toDouble(); avisos += Aviso.PISO_DE_CALORIAS }

        val calculadas = dividirMacros(arredondar(kcal), objetivo, pesoReferencia(perfil, pesoKg))
        // Menor de idade, gestante e quem esta abaixo do peso nao podem comer menos do que gastam.
        val minimoManual = if (semDeficit) arredondar(gasto) else piso
        val manual = perfil.metaManual?.takeIf { it.kcal >= minimoManual }
        // As outras protecoes falam da meta calculada, que nao esta em uso.
        if (manual != null) avisos.clear()
        if (perfil.metaManual != null && manual == null) avisos += Aviso.META_MANUAL_BAIXA

        return ResultadoMetas(
            taxaBasal = basal.roundToInt(),
            gasto = gasto.roundToInt(),
            objetivo = objetivo,
            metas = manual ?: calculadas,
            calculadas = calculadas,
            manual = manual != null,
            minimoManual = minimoManual,
            piso = piso,
            avisos = avisos,
        )
    }

    /** Cunningham (1991) quando ha percentual de gordura; Mifflin-St Jeor (1990) quando nao ha. */
    fun taxaBasal(perfil: Perfil, pesoKg: Double, hoje: LocalDate): Double {
        perfil.gorduraPct?.let { return 370 + 21.6 * pesoKg * (1 - it / 100) }
        val base = 10 * pesoKg + 6.25 * perfil.alturaCm - 5 * perfil.idade(hoje)
        return base + if (perfil.sexo == Sexo.MASCULINO) 5 else -161
    }

    /** Peso usado nas metas por kg. Desconta parte do excesso de gordura, que quase nao pede proteina. */
    fun pesoReferencia(perfil: Perfil, pesoKg: Double): Double {
        perfil.gorduraPct?.let { pct ->
            val massaMagra = pesoKg * (1 - pct / 100)
            return min(pesoKg, massaMagra / if (perfil.sexo == Sexo.MASCULINO) 0.80 else 0.72)
        }
        val pesoImc30 = 30 * (perfil.alturaCm / 100) * (perfil.alturaCm / 100)
        return if (pesoKg <= pesoImc30) pesoKg else pesoImc30 + 0.25 * (pesoKg - pesoImc30)
    }

    private fun objetivoSeguro(perfil: Perfil, pesoKg: Double, hoje: LocalDate, avisos: MutableSet<Aviso>): Objetivo {
        if (perfil.idade(hoje) < 18) avisos += Aviso.MENOR_DE_IDADE
        if (perfil.gestanteOuLactante) avisos += Aviso.GESTANTE_OU_LACTANTE
        if (perfil.imc(pesoKg) < IMC_MINIMO) avisos += Aviso.ABAIXO_DO_PESO
        return if (avisos.isNotEmpty() && perfil.objetivo == Objetivo.PERDER) Objetivo.MANTER else perfil.objetivo
    }

    private fun dividirMacros(kcal: Int, objetivo: Objetivo, pesoRef: Double): Metas {
        val proteina = min(objetivo.proteinaPorKg * pesoRef, kcal * PROTEINA_MAX_FRACAO / Nutrientes.KCAL_PROTEINA).roundToInt()
        val gordura = max(kcal * GORDURA_MIN_FRACAO / Nutrientes.KCAL_GORDURA, GORDURA_MIN_POR_KG * pesoRef)
            .coerceAtMost((kcal - proteina * Nutrientes.KCAL_PROTEINA) / Nutrientes.KCAL_GORDURA.toDouble()).toInt()
        val carbo = max(0, (kcal - proteina * Nutrientes.KCAL_PROTEINA - gordura * Nutrientes.KCAL_GORDURA) / Nutrientes.KCAL_CARBO)
        return Metas(kcal, proteina, carbo, gordura)
    }

    private fun arredondar(kcal: Double) = (kcal / 10).roundToInt() * 10
}
