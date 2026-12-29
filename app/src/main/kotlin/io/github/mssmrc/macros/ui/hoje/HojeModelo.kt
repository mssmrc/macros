package io.github.mssmrc.macros.ui.hoje

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.somar
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.Ofensiva
import io.github.mssmrc.macros.nucleo.diario.PratoFavorito
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.diario.RegrasRefeicao
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.ui.comoEstado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RefeicaoDoDia(val refeicao: Refeicao, val itens: List<ItemComida>) {
    val total = itens.map { it.nutrientes }.somar()
}

data class EstadoHoje(
    val dia: LocalDate,
    val hoje: LocalDate,
    val metas: Metas,
    val refeicoes: List<RefeicaoDoDia>,
    val ofensiva: Ofensiva,
    /** Pratos favoritos que cabem nas calorias que restam. */
    val pratosQueCabem: List<PratoFavorito>,
) {
    val consumido: Nutrientes = refeicoes.map { it.total }.somar()
    val restante = metas.kcal - consumido.kcal
}

@OptIn(ExperimentalCoroutinesApi::class)
class HojeModelo(private val dep: Dependencias) : ViewModel() {
    /** Nulo acompanha o dia atual. */
    private val diaEscolhido = MutableStateFlow<LocalDate?>(null)

    private val dias = combine(diaEscolhido, dep.hoje) { escolhido, hoje -> (escolhido ?: hoje) to hoje }

    val estado = dias.flatMapLatest { (dia, hoje) ->
        combine(
            dep.diario.refeicoes, dep.diario.registros(dia), dep.perfil.metas, dep.diario.pratos, dep.diario.diasComRegistro,
        ) { refeicoes, registros, metas, pratos, comRegistro ->
            if (metas == null) return@combine null
            val porRefeicao = registros.groupBy({ it.refeicaoId }, { it.item })
            val estado = EstadoHoje(
                dia = dia,
                hoje = hoje,
                metas = metas.metas,
                refeicoes = RegrasRefeicao.doDia(refeicoes, registros).map { RefeicaoDoDia(it, porRefeicao[it.id].orEmpty()) },
                ofensiva = Ofensiva.calcular(comRegistro, hoje),
                pratosQueCabem = emptyList(),
            )
            estado.copy(pratosQueCabem = pratos.filter { it.nutrientes.kcal <= estado.restante }.sortedByDescending { it.nutrientes.proteina }.take(4))
        }
    }.comoEstado(this, null)

    fun irPara(dia: LocalDate) {
        val hoje = estado.value?.hoje ?: return
        diaEscolhido.value = dia.takeIf { it < hoje }
    }

    fun registrarPrato(prato: PratoFavorito, refeicaoId: Long) {
        val dia = estado.value?.dia ?: return
        viewModelScope.launch { dep.diario.adicionar(dia, refeicaoId, prato.itens) }
    }
}
