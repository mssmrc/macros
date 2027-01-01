package io.github.mssmrc.macros.dados

import io.github.mssmrc.macros.dados.treinos.TreinoRepositorio
import io.github.mssmrc.macros.nucleo.perfil.CorrecaoMeta
import io.github.mssmrc.macros.nucleo.peso.ComposicaoCorpo
import io.github.mssmrc.macros.nucleo.peso.LeituraCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.PontoComposicao
import io.github.mssmrc.macros.nucleo.peso.PrevisaoPeso
import io.github.mssmrc.macros.nucleo.peso.Previsor
import io.github.mssmrc.macros.nucleo.peso.SugestaoGordura
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate

/** Gordura e massa magra pela fita. [partes] sao as medidas que a estimativa pede desta pessoa. */
data class Composicao(val seAplica: Boolean, val partes: List<ParteCorpo>, val pontos: List<PontoComposicao>, val leitura: LeituraCorpo?)

/** Para onde o peso vai e do que ele e feito. */
@OptIn(ExperimentalCoroutinesApi::class)
class CorpoRepositorio(
    private val perfil: PerfilRepositorio, diario: DiarioRepositorio, treinos: TreinoRepositorio, private val preferencias: Preferencias, private val hoje: Flow<LocalDate>,
) {
    /** Nulo antes do cadastro. */
    val previsao: Flow<PrevisaoPeso?> = hoje.flatMapLatest { dia ->
        val desde = dia.minusDays(CorrecaoMeta.JANELA_DIAS)
        combine(perfil.perfil, perfil.pesagens, diario.kcalPorDia(desde, dia), treinos.kcalPorDia(desde, dia)) { p, pesagens, comido, gasto ->
            p?.let { Previsor.prever(it, pesagens, comido, gasto, dia) }
        }
    }

    /** Nulo antes do cadastro. */
    val composicao: Flow<Composicao?> = combine(perfil.perfil, perfil.pesagens, perfil.medidas, hoje) { p, pesagens, medidas, dia ->
        if (p == null) null
        else if (!ComposicaoCorpo.seAplica(p, dia)) Composicao(false, emptyList(), emptyList(), null)
        else Composicao(true, ComposicaoCorpo.partes(p.sexo), ComposicaoCorpo.pontos(p, pesagens, medidas), ComposicaoCorpo.leitura(pesagens, medidas))
    }

    /** Usar na meta a gordura que a fita mostra ha quatro semanas. Nulo se nao ha o que mudar ou se a pessoa adiou. */
    val sugestao: Flow<SugestaoGordura?> = combine(perfil.perfil, composicao, perfil.pesoAtual, hoje, preferencias.gorduraAdiada) { p, c, peso, dia, adiada ->
        if (p == null || c == null || peso == null || adiada != null && dia < adiada.plusDays(ESPERA_DIAS)) null
        else ComposicaoCorpo.sugestao(p, c.pontos, peso, dia)
    }

    suspend fun aceitar(s: SugestaoGordura) { perfil.perfil.first()?.let { perfil.salvar(it.copy(gorduraPct = s.nova)) } }
    suspend fun adiar() = preferencias.salvarGorduraAdiada(hoje.first())

    private companion object { const val ESPERA_DIAS = 28L }
}
