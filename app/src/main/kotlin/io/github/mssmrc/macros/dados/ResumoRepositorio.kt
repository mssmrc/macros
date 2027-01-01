package io.github.mssmrc.macros.dados

import io.github.mssmrc.macros.dados.treinos.TreinoRepositorio
import io.github.mssmrc.macros.nucleo.relatorio.ResumoSemana
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate

/** Medias da semana passada, para o Progresso, o cartao da tela Hoje e o aviso de segunda. */
@OptIn(ExperimentalCoroutinesApi::class)
class ResumoRepositorio(hoje: Flow<LocalDate>, diario: DiarioRepositorio, perfil: PerfilRepositorio, treinos: TreinoRepositorio, agua: AguaRepositorio, private val preferencias: Preferencias) {
    /** Nulo antes do cadastro ou com poucos dias registrados. */
    val semanaPassada: Flow<ResumoSemana?> = hoje.flatMapLatest { dia ->
        val inicio = ResumoSemana.inicioDaSemanaPassada(dia)
        val fim = inicio.plusDays(6)
        combine(perfil.metas, diario.macrosPorDia(inicio, fim), treinos.kcalPorDia(inicio, fim), agua.mlPorDia(inicio, fim), perfil.pesagens) { metas, macros, treino, ml, pesagens ->
            metas?.let { m -> ResumoSemana.calcular(inicio, m.metas, macros.associate { it.data to it.kcal }, macros.associate { it.data to it.proteina }, treino, ml, pesagens) }
        }
    }

    /** O mesmo resumo, so de segunda a quarta e ate a pessoa fechar o cartao. */
    val novo: Flow<ResumoSemana?> = combine(semanaPassada, preferencias.resumoVisto, hoje) { r, visto, dia ->
        r?.takeIf { it.inicio.toString() != visto && dia < it.inicio.plusDays(7 + DIAS_DO_CARTAO) }
    }

    suspend fun marcarVisto(r: ResumoSemana) = preferencias.salvarResumoVisto(r.inicio.toString())

    private companion object { const val DIAS_DO_CARTAO = 3L }
}
