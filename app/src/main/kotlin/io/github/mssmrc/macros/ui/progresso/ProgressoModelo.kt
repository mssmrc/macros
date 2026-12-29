package io.github.mssmrc.macros.ui.progresso

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.nucleo.diario.MetaSemanal
import io.github.mssmrc.macros.nucleo.diario.Ofensiva
import io.github.mssmrc.macros.nucleo.diario.SituacaoSemana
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
    val metaKcal: Int,
    /** Ultimas pesagens, para o grafico. */
    val pontos: List<PontoTendencia>,
    val ritmoSemanal: Double?,
    val semana: SituacaoSemana,
    val kcalPorDia: Map<LocalDate, Double>,
    /** Calorias de treino que aumentaram a meta de cada dia. */
    val treinoPorDia: Map<LocalDate, Int>,
    val ofensiva: Ofensiva,
    val pesagens: List<Pesagem>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressoModelo(private val dep: Dependencias) : ViewModel() {
    val estado = dep.hoje.flatMapLatest { hoje ->
        combine(
            dep.perfil.metas, dep.perfil.pesagens, dep.diario.kcalPorDia(hoje.minusDays(6), hoje), dep.diario.diasComRegistro,
            dep.treinos.kcalPorDia(hoje.minusDays(6), hoje),
        ) { metas, pesagens, kcal, dias, treinos ->
            if (metas == null) null else EstadoProgresso(
                hoje = hoje,
                metaKcal = metas.metas.kcal,
                pontos = TendenciaPeso.calcular(pesagens).filter { it.data > hoje.minusDays(DIAS_GRAFICO) },
                ritmoSemanal = TendenciaPeso.ritmoSemanal(pesagens),
                semana = MetaSemanal.calcular(hoje, metas.metas.kcal, metas.piso, kcal, treinos),
                kcalPorDia = kcal,
                treinoPorDia = treinos,
                ofensiva = Ofensiva.calcular(dias, hoje),
                pesagens = pesagens,
            )
        }
    }.comoEstado(this, null)

    fun pesar(dia: LocalDate, kg: Double) { viewModelScope.launch { dep.perfil.pesar(dia, kg) } }

    fun apagar(dia: LocalDate) { viewModelScope.launch { dep.perfil.apagarPesagem(dia) } }

    private companion object { const val DIAS_GRAFICO = 60L }
}
