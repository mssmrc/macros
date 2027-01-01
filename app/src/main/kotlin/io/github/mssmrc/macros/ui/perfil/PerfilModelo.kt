package io.github.mssmrc.macros.ui.perfil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.Aparencia
import io.github.mssmrc.macros.dados.drive.EstadoDrive
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.ResultadoMetas
import io.github.mssmrc.macros.nucleo.peso.RumoPeso
import io.github.mssmrc.macros.ui.comoEstado
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate

data class EstadoPerfil(val perfil: Perfil, val resultado: ResultadoMetas, val rumo: RumoPeso, val aparencia: Aparencia, val ultimoBackup: String?, val drive: EstadoDrive)

class PerfilModelo(private val dep: Dependencias) : ViewModel() {
    val estado = combine(dep.perfil.perfil, combine(dep.perfil.metas, dep.perfil.rumo, ::Pair), dep.preferencias.aparencia, dep.preferencias.ultimoBackup, dep.drive.estado) { perfil, (metas, rumo), aparencia, backup, drive ->
        if (perfil == null || metas == null || rumo == null) null else EstadoPerfil(perfil, metas, rumo, aparencia, backup, drive)
    }.comoEstado(this, null)

    val correcao = dep.correcao.situacao.comoEstado(this, null)
    fun desfazerCorrecao() { viewModelScope.launch { dep.correcao.desfazer() } }

    fun pesar(kg: Double) { viewModelScope.launch { dep.perfil.pesar(LocalDate.now(), kg) } }

    fun salvar(perfil: Perfil) { viewModelScope.launch { dep.perfil.salvar(perfil) } }
}
