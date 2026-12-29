package io.github.mssmrc.macros.ui.ajustes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.Aparencia
import io.github.mssmrc.macros.dados.ModoTema
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.ui.comoEstado
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.componentes.TextoJusto
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Paleta
import io.github.mssmrc.macros.ui.tema.Tema
import io.github.mssmrc.macros.ui.tema.modoEscuro
import kotlinx.coroutines.launch

class AparenciaModelo(private val dep: Dependencias) : ViewModel() {
    val aparencia = dep.preferencias.aparencia.comoEstado(this, Aparencia())
    fun mudarModo(m: ModoTema) { viewModelScope.launch { dep.preferencias.salvarModo(m) } }
    fun mudarCor(p: Paleta) { viewModelScope.launch { dep.preferencias.salvarCor(p.id) } }
}

@Composable
fun AparenciaTela(aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> AparenciaModelo(dep) }
    val aparencia by modelo.aparencia.collectAsStateWithLifecycle()
    AparenciaConteudo(aparencia, modelo::mudarModo, modelo::mudarCor, aoVoltar)
}

@Composable
fun AparenciaConteudo(aparencia: Aparencia, aoMudarModo: (ModoTema) -> Unit, aoMudarCor: (Paleta) -> Unit, aoVoltar: () -> Unit) {
    val escuro = modoEscuro(aparencia.modo)
    TelaInterna("Aparência", aoVoltar) {
        Secao("Modo") {
            Segmentado(ModoTema.entries.map { it to it.nome }, aparencia.modo, aoMudarModo)
            TextoSuave("Automático segue o modo do celular.", Modifier.padding(top = 8.dp))
        }
        Secao("Cor do app") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Paleta.entries.chunked(3).forEach { linha ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        linha.forEach { p -> Amostra(p, escuro, p.id == aparencia.cor, { aoMudarCor(p) }, Modifier.weight(1f)) }
                    }
                }
            }
        }
        Secao("Como fica") {
            Cartao(margem = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Almoço", style = MaterialTheme.typography.titleSmall)
                        FaixaMacros(Nutrientes(proteina = 40.0, carbo = 55.0, gordura = 14.0), Modifier.padding(top = 6.dp))
                    }
                    Text("506 kcal", style = MaterialTheme.typography.labelLarge)
                }
            }
            TextoSuave("As cores de proteína, carboidrato e gordura não mudam, para você sempre reconhecer cada uma.", Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun Amostra(p: Paleta, escuro: Boolean, marcada: Boolean, aoEscolher: () -> Unit, modifier: Modifier) {
    val forma = RoundedCornerShape(20.dp)
    Column(
        modifier.clip(forma).background(Tema.cores.cartao)
            .then(if (marcada) Modifier.border(3.dp, Tema.cores.botao, forma) else Modifier)
            .selectable(marcada, role = Role.RadioButton, onClick = aoEscolher).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(15.dp)).background(if (escuro) p.escura else p.forte), contentAlignment = Alignment.Center) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Color.White).border(8.dp, p.destaque, CircleShape))
        }
        TextoJusto(p.nome, MaterialTheme.typography.labelMedium, Modifier.padding(vertical = 8.dp))
    }
}
