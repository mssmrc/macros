package io.github.mssmrc.macros.nucleo.peso

import io.github.mssmrc.macros.nucleo.perfil.CalculadoraMetas
import io.github.mssmrc.macros.nucleo.perfil.CorrecaoMeta
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Peso medio esperado em um dia e a faixa em que ele deve cair. */
data class PontoPrevisao(val data: LocalDate, val kg: Double, val menor: Double, val maior: Double)

/** O ritmo real comparado com o da meta. [SUBINDO] e [CAINDO] so aparecem para quem quer manter o peso. */
enum class Comparacao { NO_PLANO, POUCO_A_FRENTE, A_FRENTE, POUCO_ATRAS, ATRAS, SUBINDO, CAINDO }

/** O que se viu nas ultimas quatro semanas. As calorias sao medias por dia. */
data class RitmoReal(
    val kgPorSemana: Double,
    val comidoKcal: Int,
    val treinoKcal: Int,
    val comparacao: Comparacao,
    /** Perda maior que 1% do peso por semana. */
    val perdaRapida: Boolean,
)

/** O que falta registrar para a previsao usar o ritmo real. [dias] conta da primeira a ultima pesagem. */
data class FaltaParaRitmo(val pesagens: Int, val dias: Int, val diasDeComida: Int)

sealed interface PrevisaoPeso {
    /** Menor de idade, gestante ou lactante: o peso muda por outros motivos. */
    data object NaoSeAplica : PrevisaoPeso
    /** A ultima pesagem e velha demais para prever a partir dela. */
    data class PesagemAntiga(val ultima: LocalDate) : PrevisaoPeso

    /** [curva] usa o [ritmo] real; sem ele, a meta. [pelaMeta] so existe quando ha as duas para comparar. */
    data class Curva(
        val curva: List<PontoPrevisao>,
        val pelaMeta: List<PontoPrevisao>,
        val ritmo: RitmoReal?,
        val falta: FaltaParaRitmo?,
        /** A linha parou no menor peso saudavel para a altura. */
        val noLimite: Boolean,
    ) : PrevisaoPeso
}

/**
 * Para onde o peso vai se nada mudar. A balanca da o ritmo; a comida e os treinos so o explicam.
 * O ritmo diminui aos poucos porque um corpo mais leve gasta menos. Razoes em docs/calculos.md.
 */
object Previsor {
    const val DIAS_A_FRENTE = 91L
    private const val VALIDADE_DIAS = 30L
    private const val PERDA_RAPIDA = 0.01
    /** Erro tipico da formula de gasto, usado enquanto nao ha ritmo real. */
    private const val ERRO_DA_FORMULA = 0.10
    /** Diferencas menores que isso, em kg por semana, sao o mesmo ritmo. */
    private const val MESMO_RITMO = 0.1
    private const val POUCO = 0.3

    /** @param comido e [treinos] calorias por dia; dos treinos, so a parte descontada. */
    fun prever(perfil: Perfil, pesagens: List<Pesagem>, comido: Map<LocalDate, Double>, treinos: Map<LocalDate, Int>, hoje: LocalDate): PrevisaoPeso? {
        val partida = TendenciaPeso.calcular(pesagens).lastOrNull() ?: return null
        if (perfil.idade(hoje) < 18 || perfil.gestanteOuLactante) return PrevisaoPeso.NaoSeAplica
        if (ChronoUnit.DAYS.between(partida.data, hoje) > VALIDADE_DIAS) return PrevisaoPeso.PesagemAntiga(partida.data)

        val peso = partida.tendenciaKg
        val atual = CalculadoraMetas.calcular(perfil, peso, hoje)
        // Conta da ultima pesagem para tras: atrasar um dia a pesagem da semana nao muda a previsao.
        val recentes = pesagens.filter { it.data > partida.data.minusDays(CorrecaoMeta.JANELA_DIAS + 1) }
        val intervalo = ChronoUnit.DAYS.between(recentes.minOf { it.data }, partida.data)
        val completos = CorrecaoMeta.diasCompletos(comido.mapValues { (d, kcal) -> kcal - (treinos[d] ?: 0) }, atual.metas.kcal, hoje).keys
        val falta = FaltaParaRitmo(
            max(0, CorrecaoMeta.PESAGENS_MINIMAS - recentes.size),
            max(0, CorrecaoMeta.INTERVALO_MINIMO_PESAGENS - intervalo).toInt(),
            max(0, CorrecaoMeta.DIAS_MINIMOS - completos.size),
        )

        val limite = min(peso, PesoDesejado.faixaSaudavel(perfil).start)
        fun curva(erroPorDia: Double, mudancaPorDia: (Double, LocalDate) -> Double) =
            simular(partida.data, peso, hoje.plusDays(DIAS_A_FRENTE), limite, Reta.OSCILACAO_KG, erroPorDia, mudancaPorDia)

        val pelaMeta = curva(ERRO_DA_FORMULA * atual.gasto / CalculadoraMetas.KCAL_POR_KG, ateODesejado(perfil, peso))
        if (falta != FaltaParaRitmo(0, 0, 0)) return PrevisaoPeso.Curva(pelaMeta, emptyList(), null, falta, pelaMeta.last().kg <= limite && limite < peso)

        val reta = Reta.por(recentes.map { it.data to it.kg }, Reta.OSCILACAO_KG)
        val noRitmo = curva(Reta.CERTEZA * reta.erroPorDia) { kg, dia ->
            reta.porDia + (CalculadoraMetas.calcular(perfil, peso, dia).gasto - CalculadoraMetas.calcular(perfil, kg, dia).gasto) / CalculadoraMetas.KCAL_POR_KG
        }
        val semanal = reta.porDia * 7
        val ritmo = RitmoReal(
            semanal, media(completos.map { comido.getValue(it) }), media(completos.map { (treinos[it] ?: 0).toDouble() }),
            comparar(atual.objetivo, semanal, ritmoInicial(pelaMeta), max(MESMO_RITMO, reta.erroPorDia * 7)),
            perdaRapida = -semanal > peso * PERDA_RAPIDA,
        )
        return PrevisaoPeso.Curva(noRitmo, pelaMeta, ritmo, null, noRitmo.last().kg <= limite && semanal < 0)
    }

    /** Refaz a conta a cada semana com o peso novo. */
    private fun simular(
        inicio: LocalDate, pesoKg: Double, fim: LocalDate, limite: Double, margemInicial: Double, erroPorDia: Double, mudancaPorDia: (Double, LocalDate) -> Double,
    ): List<PontoPrevisao> {
        val total = ChronoUnit.DAYS.between(inicio, fim)
        var peso = pesoKg
        var dia = 0L
        val pontos = mutableListOf(PontoPrevisao(inicio, pesoKg, pesoKg, pesoKg))
        while (dia < total) {
            val passo = min(7, total - dia)
            peso = max(limite, peso + mudancaPorDia(peso, inicio.plusDays(dia)) * passo)
            dia += passo
            val margem = hypot(margemInicial, erroPorDia * dia)
            pontos += PontoPrevisao(inicio.plusDays(dia), peso, max(limite, peso - margem), peso + margem)
        }
        return pontos
    }

    /** O ritmo da meta do app, que para quando a pessoa chega ao peso desejado. */
    private fun ateODesejado(perfil: Perfil, pesoKg: Double): (Double, LocalDate) -> Double {
        val desejado = perfil.pesoDesejadoKg
        val falta = desejado?.minus(pesoKg)
        return { kg, dia ->
            val r = CalculadoraMetas.calcular(perfil, kg, dia)
            val mudanca = if (r.objetivo == Objetivo.MANTER && !r.manual) 0.0 else (r.metas.kcal - r.gasto) / CalculadoraMetas.KCAL_POR_KG
            when {
                falta == null || desejado == null -> mudanca
                perfil.objetivo == Objetivo.PERDER && mudanca < 0 -> max(mudanca, min(0.0, (desejado - kg) / 7))
                perfil.objetivo == Objetivo.GANHAR && mudanca > 0 -> min(mudanca, max(0.0, (desejado - kg) / 7))
                else -> mudanca
            }
        }
    }

    private fun ritmoInicial(pontos: List<PontoPrevisao>) = pontos[1].kg - pontos[0].kg

    private fun comparar(objetivo: Objetivo, real: Double, meta: Double, igual: Double): Comparacao {
        val diferenca = real - meta
        if (abs(diferenca) < igual) return Comparacao.NO_PLANO
        if (objetivo == Objetivo.MANTER) return if (diferenca > 0) Comparacao.SUBINDO else Comparacao.CAINDO
        val aFrente = (diferenca < 0) == (objetivo == Objetivo.PERDER)
        val pouco = abs(diferenca) < POUCO
        return if (aFrente) { if (pouco) Comparacao.POUCO_A_FRENTE else Comparacao.A_FRENTE } else if (pouco) Comparacao.POUCO_ATRAS else Comparacao.ATRAS
    }

    private fun media(kcal: List<Double>) = (kcal.average() / 10).roundToInt() * 10
}
