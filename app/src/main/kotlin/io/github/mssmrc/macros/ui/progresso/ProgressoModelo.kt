package io.github.mssmrc.macros.ui.progresso

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.Composicao
import io.github.mssmrc.macros.dados.MacrosDoDia
import io.github.mssmrc.macros.nucleo.diario.MetaSemanal
import io.github.mssmrc.macros.nucleo.diario.SituacaoSemana
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.peso.LembretePeso
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.PontoTendencia
import io.github.mssmrc.macros.nucleo.peso.PrevisaoPeso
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
    /** Pesagens do ultimo ano, para o grafico. */
    val pontos: List<PontoTendencia>,
    val ritmoSemanal: Double?,
    val semana: SituacaoSemana,
    val kcalPorDia: Map<LocalDate, Double>,
    /** Calorias de treino descontadas de cada dia. */
    val treinoPorDia: Map<LocalDate, Int>,
    val pesagens: List<Pesagem>,
    val sexo: Sexo,
    val rumo: RumoPeso?,
    val previsao: PrevisaoPeso?,
    val composicao: Composicao,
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
            combine(dep.perfil.pesagens, dep.perfil.rumo, dep.perfil.medidas, dep.preferencias.lembretePeso, ::Registros),
            combine(dep.perfil.perfil, dep.corpo.previsao, dep.corpo.composicao, ::Triple),
            combine(dep.diario.macrosPorDia(hoje.minusDays(29), hoje), dep.diario.kcalPorDia(hoje.minusDays(6), hoje), dep.treinos.kcalPorDia(hoje.minusDays(6), hoje), ::Triple),
            combine(dep.semana.semanaPassada, dep.agua.ajuste, ::Pair),
        ) { metas, (pesagens, rumo, medidas, lembrete), (perfil, previsao, composicao), (macros, kcal, treinos), (semanaPassada, agua) ->
            if (metas == null || perfil == null || composicao == null) null else EstadoProgresso(
                hoje = hoje,
                metas = metas.metas,
                pontos = TendenciaPeso.calcular(pesagens).let { p -> p.filter { it.data > hoje.minusDays(DIAS_GRAFICO) }.ifEmpty { p.takeLast(1) } },
                ritmoSemanal = TendenciaPeso.ritmoSemanal(pesagens),
                semana = MetaSemanal.calcular(hoje, metas.metas.kcal, metas.piso, kcal, treinos),
                kcalPorDia = kcal,
                treinoPorDia = treinos,
                pesagens = pesagens,
                sexo = perfil.sexo,
                rumo = rumo,
                previsao = previsao,
                composicao = composicao,
                medidas = medidas,
                lembrete = lembrete,
                semanaPassada = semanaPassada,
                agua = agua,
                macros = macros,
            )
        }
    }.comoEstado(this, null)

    fun registrar(kg: Double?, medidas: Map<ParteCorpo, Double>) {
        viewModelScope.launch {
            val hoje = LocalDate.now()
            if (kg != null) dep.perfil.pesar(hoje, kg)
            if (medidas.isNotEmpty()) dep.perfil.medir(hoje, medidas)
        }
    }

    fun apagar(dia: LocalDate) { viewModelScope.launch { dep.perfil.apagarPesagem(dia) } }

    fun apagarMedida(m: MedidaCorpo) { viewModelScope.launch { dep.perfil.apagarMedida(m) } }

    fun salvarLembrete(l: LembretePeso?) { viewModelScope.launch { dep.preferencias.salvarLembretePeso(l); dep.lembretes.reagendar() } }

    private data class Registros(val pesagens: List<Pesagem>, val rumo: RumoPeso?, val medidas: List<MedidaCorpo>, val lembrete: LembretePeso?)

    /** As mais antigas continuam guardadas e aparecem em Ver todas as pesagens. */
    private companion object { const val DIAS_GRAFICO = 365L }
}
