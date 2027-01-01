package io.github.mssmrc.macros.dados

import io.github.mssmrc.macros.dados.treinos.TreinoRepositorio
import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.alimento.somar
import io.github.mssmrc.macros.nucleo.diario.Restante
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate

/** O que os widgets mostram. [restante] e nulo enquanto a pessoa nao fez o cadastro inicial. */
data class ResumoDoDia(val restante: Restante?, val aguaMl: Int, val agua: AjusteAgua, val aparencia: Aparencia)

@OptIn(ExperimentalCoroutinesApi::class)
fun resumoDoDia(hoje: Flow<LocalDate>, diario: DiarioRepositorio, perfil: PerfilRepositorio, treinos: TreinoRepositorio, agua: AguaRepositorio, preferencias: Preferencias): Flow<ResumoDoDia> =
    hoje.flatMapLatest { dia ->
        val restante = combine(perfil.metas, diario.registros(dia), treinos.contados(dia, dia)) { metas, registros, feitos ->
            metas?.let { m -> Restante.de(m.metas.comExtra(feitos.sumOf { it.contadas }), registros.map { it.item.nutrientes }.somar()) }
        }
        combine(restante, agua.copos(dia), agua.ajuste, preferencias.aparencia) { resta, copos, ajuste, aparencia -> ResumoDoDia(resta, copos.sumOf { it.ml }, ajuste, aparencia) }
    }.distinctUntilChanged()
