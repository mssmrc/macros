package io.github.mssmrc.macros.nucleo.perfil

import io.github.mssmrc.macros.nucleo.peso.Pesagem
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Meta nova proposta. So vale se a pessoa aceitar. Nunca aparece com meta manual. */
data class SugestaoMeta(val metaAtual: Int, val metaNova: Int, val ajusteNovo: Int)

/** [pesagens] e [diasCompletos] contam o que ja existe nas ultimas quatro semanas. */
data class SituacaoCorrecao(val pesagens: Int, val diasCompletos: Int, val temDados: Boolean, val sugestao: SugestaoMeta?)

/**
 * Compara o gasto da formula com o que a balanca mostra: quem come 2.000 kcal e perde 0,5 kg por
 * semana gasta uns 2.550. Anda so metade do caminho por vez, porque a balanca oscila e quase todo
 * mundo esquece de registrar alguma coisa. As razoes estao em docs/calculos.md.
 */
object CorrecaoMeta {
    const val JANELA_DIAS = 28L
    const val PESAGENS_MINIMAS = 4
    const val DIAS_MINIMOS = 14
    private const val INTERVALO_MINIMO_PESAGENS = 20L
    private const val ESPERA_DIAS = 14L
    private const val PARTE_CORRIGIDA = 0.5
    private const val PASSO_MAXIMO = 200.0
    private const val AJUSTE_MAXIMO_FRACAO = 0.20
    private const val MUDANCA_MINIMA = 50

    /** Dia com menos que isso da meta e registro incompleto. */
    private const val FRACAO_DIA_COMPLETO = 0.6

    /** Oscilacao normal da balanca, em kg, mesmo quando poucas pesagens parecem alinhadas. */
    private const val OSCILACAO_KG = 0.4
    private const val CERTEZA = 1.5

    /** @param saldoPorDia calorias comidas menos os treinos contados. */
    fun conferir(perfil: Perfil, pesoKg: Double, pesagens: List<Pesagem>, saldoPorDia: Map<LocalDate, Double>, hoje: LocalDate): SituacaoCorrecao {
        val atual = CalculadoraMetas.calcular(perfil, pesoKg, hoje)
        val desde = hoje.minusDays(JANELA_DIAS)
        val pesos = pesagens.filter { it.data in desde..hoje }.sortedBy { it.data }
        val intervalo = if (pesos.isEmpty()) 0 else ChronoUnit.DAYS.between(pesos.first().data, pesos.last().data)
        val completos = saldoPorDia.filter { (dia, kcal) -> dia >= desde && dia < hoje && kcal >= atual.metas.kcal * FRACAO_DIA_COMPLETO }.values
        val temDados = pesos.size >= PESAGENS_MINIMAS && intervalo >= INTERVALO_MINIMO_PESAGENS && completos.size >= DIAS_MINIMOS
        val espera = perfil.correcaoEm?.let { ChronoUnit.DAYS.between(it, hoje) < ESPERA_DIAS } ?: false
        val sugestao = if (temDados && !espera && perfil.metaManual == null) sugerir(perfil, pesoKg, atual, pesos, completos.average(), hoje) else null
        return SituacaoCorrecao(pesos.size, completos.size, temDados, sugestao)
    }

    private fun sugerir(perfil: Perfil, pesoKg: Double, atual: ResultadoMetas, pesos: List<Pesagem>, comidoPorDia: Double, hoje: LocalDate): SugestaoMeta? {
        // Nestes casos o peso muda por outros motivos, e a meta e assunto de profissional.
        if (Aviso.MENOR_DE_IDADE in atual.avisos || Aviso.GESTANTE_OU_LACTANTE in atual.avisos) return null
        val (kgPorDia, erro) = inclinacao(pesos)
        val gastoReal = comidoPorDia - kgPorDia * CalculadoraMetas.KCAL_POR_KG
        val diferenca = gastoReal - atual.gasto
        if (abs(diferenca) < CERTEZA * erro * CalculadoraMetas.KCAL_POR_KG) return null
        if (diferenca < 0 && Aviso.ABAIXO_DO_PESO in atual.avisos) return null

        val passo = (diferenca * PARTE_CORRIGIDA).coerceIn(-PASSO_MAXIMO, PASSO_MAXIMO)
        val limite = (atual.gasto - perfil.ajusteKcal) * AJUSTE_MAXIMO_FRACAO
        val ajuste = (perfil.ajusteKcal + passo).coerceIn(-limite, limite).roundToInt()
        val nova = CalculadoraMetas.calcular(perfil.copy(ajusteKcal = ajuste), pesoKg, hoje).metas.kcal
        return if (abs(nova - atual.metas.kcal) < MUDANCA_MINIMA) null else SugestaoMeta(atual.metas.kcal, nova, ajuste)
    }

    /** Reta pelas pesagens: kg por dia e a margem de erro dela. */
    private fun inclinacao(pesos: List<Pesagem>): Pair<Double, Double> {
        val x = pesos.map { ChronoUnit.DAYS.between(pesos.first().data, it.data).toDouble() }
        val y = pesos.map { it.kg }
        val mx = x.average()
        val my = y.average()
        val sxx = x.sumOf { (it - mx) * (it - mx) }
        val b = x.indices.sumOf { (x[it] - mx) * (y[it] - my) } / sxx
        val residuo = sqrt(x.indices.sumOf { i -> (y[i] - my - b * (x[i] - mx)).let { it * it } } / (x.size - 2))
        return b to max(residuo, OSCILACAO_KG) / sqrt(sxx)
    }
}
