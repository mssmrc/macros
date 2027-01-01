package io.github.mssmrc.macros.nucleo.peso

import io.github.mssmrc.macros.nucleo.perfil.CalculadoraMetas
import io.github.mssmrc.macros.nucleo.perfil.GorduraCorporal
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** Peso medio de um dia dividido em gordura e massa magra, estimado pela fita. */
data class PontoComposicao(val data: LocalDate, val pesoKg: Double, val gorduraPct: Double) {
    val gorduraKg get() = pesoKg * gorduraPct / 100
    /** Tudo o que nao e gordura: musculo, ossos, agua. */
    val magraKg get() = pesoKg - gorduraKg
}

enum class Sentido { CAIU, IGUAL, SUBIU }

/** O que o peso e a cintura contam juntos. As mudancas valem para os [dias] observados. */
data class LeituraCorpo(val peso: Sentido, val pesoKg: Double, val cintura: Sentido, val cinturaCm: Double, val dias: Long)

/** Trocar a gordura do perfil pela da fita. So vale se a pessoa aceitar. */
data class SugestaoGordura(val antes: Double?, val nova: Double, val metaAtual: Int, val metaNova: Int)

/** Tudo aqui e estimativa: o erro da fita e os limites usados estao em docs/calculos.md. */
object ComposicaoCorpo {
    /** Medidas exigidas antes de concluir qualquer coisa: uma por semana durante quatro semanas. */
    const val MEDIDAS_MINIMAS = 4
    private const val INTERVALO_MINIMO = 20L
    /** Quatro semanas e uma folga para quem pulou uma medida. */
    private const val JANELA_DIAS = 35L
    /** Pescoco e quadril mudam devagar: a medida vale por duas semanas. */
    private const val VALIDADE_DIAS = 14L
    private const val OSCILACAO_CM = 1.0
    private const val FOLGA_PESAGEM = 3L
    private const val PESAGENS_MINIMAS = 3
    private const val GORDURA_MINIMA = 2.0
    private const val KCAL_MINIMAS = 50

    fun partes(sexo: Sexo) = if (sexo == Sexo.FEMININO) listOf(ParteCorpo.CINTURA, ParteCorpo.PESCOCO, ParteCorpo.QUADRIL) else listOf(ParteCorpo.CINTURA, ParteCorpo.PESCOCO)

    /** As formulas foram feitas com adultos, e na gravidez a cintura muda por outro motivo. */
    fun seAplica(p: Perfil, hoje: LocalDate) = p.idade(hoje) >= 18 && !p.gestanteOuLactante

    /** Um ponto para cada dia com cintura, desde que haja as outras medidas e um peso por perto. */
    fun pontos(p: Perfil, pesagens: List<Pesagem>, medidas: List<MedidaCorpo>): List<PontoComposicao> {
        val pesos = TendenciaPeso.calcular(pesagens)
        val porParte = medidas.sortedBy { it.data }.groupBy { it.parte }
        fun perto(parte: ParteCorpo, dia: LocalDate) = porParte[parte].orEmpty().maisPerto(dia) { it.data }?.cm
        return porParte[ParteCorpo.CINTURA].orEmpty().mapNotNull { c ->
            val pct = GorduraCorporal.porMedidas(p.sexo, p.alturaCm, c.cm, perto(ParteCorpo.PESCOCO, c.data) ?: return@mapNotNull null, perto(ParteCorpo.QUADRIL, c.data))
            val peso = pesos.maisPerto(c.data) { it.data }
            if (pct == null || peso == null) null else PontoComposicao(c.data, peso.tendenciaKg, pct)
        }
    }

    private fun <T> List<T>.maisPerto(dia: LocalDate, data: (T) -> LocalDate): T? =
        minByOrNull { abs(ChronoUnit.DAYS.between(data(it), dia)) }?.takeIf { abs(ChronoUnit.DAYS.between(data(it), dia)) <= VALIDADE_DIAS }

    /** Nulo ate haver quatro semanas de cintura e de peso. */
    fun leitura(pesagens: List<Pesagem>, medidas: List<MedidaCorpo>): LeituraCorpo? {
        val cinturas = ultimasSemanas(medidas.filter { it.parte == ParteCorpo.CINTURA }.sortedBy { it.data }) { it.data } ?: return null
        val (inicio, fim) = cinturas.first().data to cinturas.last().data
        val pesos = pesagens.filter { it.data >= inicio.minusDays(FOLGA_PESAGEM) && it.data <= fim.plusDays(FOLGA_PESAGEM) }.sortedBy { it.data }
        if (pesos.size < PESAGENS_MINIMAS || ChronoUnit.DAYS.between(pesos.first().data, pesos.last().data) < VALIDADE_DIAS) return null
        val cintura = Reta.por(cinturas.map { it.data to it.cm }, OSCILACAO_CM)
        val peso = Reta.por(pesos.map { it.data to it.kg }, Reta.OSCILACAO_KG)
        return LeituraCorpo(sentido(peso), peso.porDia * cintura.dias, sentido(cintura), cintura.mudanca, cintura.dias)
    }

    private fun sentido(r: Reta) = when { !r.mudou -> Sentido.IGUAL; r.porDia < 0 -> Sentido.CAIU; else -> Sentido.SUBIU }

    /** As medidas da janela, ou nulo se elas ainda nao cobrem quatro semanas. */
    private fun <T> ultimasSemanas(ordenadas: List<T>, data: (T) -> LocalDate): List<T>? {
        val fim = data(ordenadas.lastOrNull() ?: return null)
        val janela = ordenadas.filter { data(it) >= fim.minusDays(JANELA_DIAS) }
        return janela.takeIf { it.size >= MEDIDAS_MINIMAS && ChronoUnit.DAYS.between(data(it.first()), fim) >= INTERVALO_MINIMO }
    }

    /**
     * So aparece quando todas as medidas das ultimas semanas discordam do perfil para o mesmo lado e a meta
     * mudaria de verdade. Quem ja acertou a meta pela balanca nao recebe: o peso real vale mais que a fita.
     */
    fun sugestao(p: Perfil, pontos: List<PontoComposicao>, pesoKg: Double, hoje: LocalDate): SugestaoGordura? {
        if (!seAplica(p, hoje) || p.metaManual != null || p.ajusteKcal != 0) return null
        val janela = ultimasSemanas(pontos) { it.data }?.takeIf { it.last().data >= hoje.minusDays(VALIDADE_DIAS) } ?: return null
        val antes = p.gorduraPct
        val diferencas = janela.map { it.gorduraPct - (antes ?: it.gorduraPct) }
        if (antes != null && !diferencas.all { it >= GORDURA_MINIMA } && !diferencas.all { it <= -GORDURA_MINIMA }) return null
        val nova = janela.map { it.gorduraPct }.average().roundToInt().toDouble()
        val metaAtual = CalculadoraMetas.calcular(p, pesoKg, hoje).metas.kcal
        val metaNova = CalculadoraMetas.calcular(p.copy(gorduraPct = nova), pesoKg, hoje).metas.kcal
        return if (abs(metaNova - metaAtual) < KCAL_MINIMAS) null else SugestaoGordura(antes, nova, metaAtual, metaNova)
    }
}
