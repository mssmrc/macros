package io.github.mssmrc.macros.dados

import io.github.mssmrc.macros.dados.treinos.TreinoRepositorio
import io.github.mssmrc.macros.nucleo.perfil.CorrecaoMeta
import io.github.mssmrc.macros.nucleo.perfil.SituacaoCorrecao
import io.github.mssmrc.macros.nucleo.perfil.SugestaoMeta
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate

/** Junta peso, comida e treinos para propor uma meta mais certa. */
@OptIn(ExperimentalCoroutinesApi::class)
class CorrecaoRepositorio(private val perfil: PerfilRepositorio, diario: DiarioRepositorio, treinos: TreinoRepositorio, private val hoje: Flow<LocalDate>) {
    /** Nulo antes do cadastro. */
    val situacao: Flow<SituacaoCorrecao?> = hoje.flatMapLatest { dia ->
        val desde = dia.minusDays(CorrecaoMeta.JANELA_DIAS)
        combine(perfil.perfil, perfil.pesoAtual, perfil.pesagens, diario.kcalPorDia(desde, dia), treinos.kcalPorDia(desde, dia)) { p, peso, pesagens, comido, gasto ->
            if (p == null || peso == null) null
            else CorrecaoMeta.conferir(p, peso, pesagens, comido.mapValues { (d, kcal) -> kcal - (gasto[d] ?: 0) }, dia)
        }
    }

    suspend fun aceitar(s: SugestaoMeta) = responder(s.ajusteNovo)

    /** Mantem a meta. O app volta a sugerir depois de duas semanas. */
    suspend fun adiar() = responder(null)

    suspend fun desfazer() = responder(0)

    private suspend fun responder(ajuste: Int?) {
        val p = perfil.perfil.first() ?: return
        perfil.salvar(p.copy(ajusteKcal = ajuste ?: p.ajusteKcal, correcaoEm = hoje.first()))
    }
}
