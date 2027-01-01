package io.github.mssmrc.macros.ui.progresso

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.MacrosDoDia
import io.github.mssmrc.macros.nucleo.diario.MetaSemanal
import io.github.mssmrc.macros.nucleo.diario.Ofensiva
import io.github.mssmrc.macros.nucleo.diario.SituacaoSemana
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.peso.Cintura
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.PontoTendencia
import io.github.mssmrc.macros.nucleo.peso.TendenciaPeso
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
    val cinturas: List<Cintura>,
    /** Ultimos 30 dias, so os que tem comida. */
    val macros: List<MacrosDoDia>,
) {
    val metaKcal get() = metas.kcal
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressoModelo(private val dep: Dependencias) : ViewModel() {
    val estado = dep.hoje.flatMapLatest { hoje ->
        combine(
            dep.perfil.metas, combine(dep.perfil.pesagens, dep.perfil.cinturas, dep.diario.macrosPorDia(hoje.minusDays(29), hoje), ::Triple), dep.diario.kcalPorDia(hoje.minusDays(6), hoje), dep.diario.diasComRegistro,
            dep.treinos.kcalPorDia(hoje.minusDays(6), hoje),
        ) { metas, (pesagens, cinturas, macros), kcal, dias, treinos ->
            if (metas == null) null else EstadoProgresso(
                hoje = hoje,
                metas = metas.metas,
                pontos = TendenciaPeso.calcular(pesagens).filter { it.data > hoje.minusDays(DIAS_GRAFICO) },
                ritmoSemanal = TendenciaPeso.ritmoSemanal(pesagens),
                semana = MetaSemanal.calcular(hoje, metas.metas.kcal, metas.piso, kcal, treinos),
                kcalPorDia = kcal,
                treinoPorDia = treinos,
                ofensiva = Ofensiva.calcular(dias, hoje),
                pesagens = pesagens,
                cinturas = cinturas,
                macros = macros,
            )
        }
    }.comoEstado(this, null)

    fun pesar(dia: LocalDate, kg: Double) { viewModelScope.launch { dep.perfil.pesar(dia, kg) } }

    fun apagar(dia: LocalDate) { viewModelScope.launch { dep.perfil.apagarPesagem(dia) } }

    fun medirCintura(dia: LocalDate, cm: Double) { viewModelScope.launch { dep.perfil.medirCintura(dia, cm) } }

    fun apagarCintura(dia: LocalDate) { viewModelScope.launch { dep.perfil.apagarCintura(dia) } }

    private companion object { const val DIAS_GRAFICO = 60L }
}
