package io.github.mssmrc.macros.ui.progresso

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.MacrosDoDia
import io.github.mssmrc.macros.nucleo.diario.MetaSemanal
import io.github.mssmrc.macros.nucleo.diario.Ofensiva
import io.github.mssmrc.macros.nucleo.diario.SituacaoSemana
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.peso.LembretePeso
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.PontoTendencia
import io.github.mssmrc.macros.nucleo.peso.RumoPeso
import io.github.mssmrc.macros.nucleo.peso.TendenciaPeso
import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.relatorio.ResumoSemana
import io.github.mssmrc.macros.ui.comoEstado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

data class EstadoProgresso(
    val hoje: LocalDate,
    val metas: Metas,
    /** Ultimas pesagens, para o grafico. */
    val pontos: List<PontoTendencia>,
    val ritmoSemanal: Double?,
    val semana: SituacaoSemana,
    val kcalPorDia: Map<LocalDate, Double>,
    /** Calorias de treino descontadas de cada dia. */
    val treinoPorDia: Map<LocalDate, Int>,
    val ofensiva: Ofensiva,
    val pesagens: List<Pesagem>,
    val rumo: RumoPeso?,
    val medidas: List<MedidaCorpo>,
    val lembrete: LembretePeso?,
    val semanaPassada: ResumoSemana?,
    val agua: AjusteAgua,
    /** Ultimos 30 dias, so os que tem comida. */
    val macros: List<MacrosDoDia>,
) {
    val metaKcal get() = metas.kcal
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressoModelo(private val dep: Dependencias) : ViewModel() {
    val estado = dep.hoje.flatMapLatest { hoje ->
        combine(
            dep.perfil.metas,
            combine(dep.perfil.pesagens, dep.perfil.rumo, dep.perfil.medidas, dep.preferencias.lembretePeso, combine(dep.semana.semanaPassada, dep.agua.ajuste, ::Pair), ::Corpo),
            combine(dep.diario.macrosPorDia(hoje.minusDays(29), hoje), dep.diario.kcalPorDia(hoje.minusDays(6), hoje), ::Pair), dep.diario.diasComRegistro,
            dep.treinos.kcalPorDia(hoje.minusDays(6), hoje),
        ) { metas, (pesagens, rumo, medidas, lembrete, passada), (macros, kcal), dias, treinos ->
            if (metas == null) null else EstadoProgresso(
                hoje = hoje,
                metas = metas.metas,
                pontos = TendenciaPeso.calcular(pesagens).let { p -> p.filter { it.data > hoje.minusDays(DIAS_GRAFICO) }.takeIf { it.size >= PONTOS_MINIMOS } ?: p.takeLast(PONTOS_MINIMOS) },
                ritmoSemanal = TendenciaPeso.ritmoSemanal(pesagens),
                semana = MetaSemanal.calcular(hoje, metas.metas.kcal, metas.piso, kcal, treinos),
                kcalPorDia = kcal,
                treinoPorDia = treinos,
                ofensiva = Ofensiva.calcular(dias, hoje),
                pesagens = pesagens,
                rumo = rumo,
                medidas = medidas,
                lembrete = lembrete,
                semanaPassada = passada.first,
                agua = passada.second,
                macros = macros,
            )
        }
    }.comoEstado(this, null)

    fun pesar(dia: LocalDate, kg: Double) { viewModelScope.launch { dep.perfil.pesar(dia, kg) } }

    fun apagar(dia: LocalDate) { viewModelScope.launch { dep.perfil.apagarPesagem(dia) } }

    fun medir(medidas: Map<ParteCorpo, Double>) { viewModelScope.launch { dep.perfil.medir(LocalDate.now(), medidas) } }

    fun apagarMedida(m: MedidaCorpo) { viewModelScope.launch { dep.perfil.apagarMedida(m) } }

    fun salvarLembrete(l: LembretePeso?) { viewModelScope.launch { dep.preferencias.salvarLembretePeso(l); dep.lembretes.reagendar() } }

    private data class Corpo(val pesagens: List<Pesagem>, val rumo: RumoPeso?, val medidas: List<MedidaCorpo>, val lembrete: LembretePeso?, val semana: Pair<ResumoSemana?, AjusteAgua>)

    private companion object {
        const val DIAS_GRAFICO = 60L
        /** Quem se pesa uma vez por mes ve as ultimas pesagens, mesmo mais antigas. */
        const val PONTOS_MINIMOS = 8
    }
}
