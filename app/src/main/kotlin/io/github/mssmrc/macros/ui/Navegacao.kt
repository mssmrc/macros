package io.github.mssmrc.macros.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.mssmrc.macros.ui.ajustes.AjustesTela
import io.github.mssmrc.macros.ui.ajustes.AparenciaTela
import io.github.mssmrc.macros.ui.ajustes.BackupTela
import io.github.mssmrc.macros.ui.ajustes.IaTela
import io.github.mssmrc.macros.ui.ajustes.RefeicoesTela
import io.github.mssmrc.macros.ui.ajustes.SobreTela
import io.github.mssmrc.macros.ui.alimentos.AlimentosTela
import io.github.mssmrc.macros.ui.componentes.Icones
import io.github.mssmrc.macros.ui.componentes.TextoJusto
import io.github.mssmrc.macros.ui.hoje.HojeTela
import io.github.mssmrc.macros.ui.inicio.InicioTela
import io.github.mssmrc.macros.lembretes.Agendador
import io.github.mssmrc.macros.ui.perfil.Ajuste
import io.github.mssmrc.macros.ui.perfil.PerfilTela
import io.github.mssmrc.macros.ui.progresso.MedidasTela
import io.github.mssmrc.macros.ui.progresso.ProgressoTela
import io.github.mssmrc.macros.ui.progresso.SemanaTela
import io.github.mssmrc.macros.ui.registrar.RegistrarTela
import io.github.mssmrc.macros.ui.tema.Tema
import io.github.mssmrc.macros.ui.treinos.TreinosTela
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.Serializable

// Rotas. Tela nova: crie a rota, inclua um composable<> em Navegacao e, se for aba, em ABAS.
@Serializable object RotaHoje
@Serializable object RotaProgresso
@Serializable object RotaSemana
@Serializable object RotaMedidas
@Serializable object RotaAlimentos
@Serializable object RotaPerfil
@Serializable data class RotaRegistrar(val dia: String, val refeicaoId: Long, val editar: Boolean = false)
/** [id] zero cria uma receita. */
@Serializable data class RotaReceita(val id: Long)
@Serializable object RotaAjustes
@Serializable data class RotaAjuste(val ajuste: Ajuste)
@Serializable object RotaInicio
@Serializable data class RotaRestaurar(val comGoogle: Boolean)

private class Aba(val rota: Any, val nome: String, val icone: ImageVector)

private val ABAS = listOf(
    Aba(RotaHoje, "Hoje", Icones.Hoje),
    Aba(RotaProgresso, "Progresso", Icones.Grafico),
    Aba(RotaAlimentos, "Alimentos", Icones.Talheres),
    Aba(RotaPerfil, "Perfil", Icones.Perfil),
)

/** Cadastro inicial, antes de existir um perfil. */
@Composable
fun NavegacaoInicial() {
    val nav = rememberNavController()
    NavHost(nav, RotaInicio, Modifier.fillMaxSize().background(Tema.cores.fundo)) {
        composable<RotaInicio> { InicioTela { comGoogle -> nav.navigate(RotaRestaurar(comGoogle)) } }
        composable<RotaRestaurar> { e -> BackupTela(entrarAoAbrir = e.toRoute<RotaRestaurar>().comGoogle) { nav.popBackStack() } }
    }
}

/** App com o perfil pronto. [registrarRefeicao] vem do toque em um lembrete; os de peso e da semana abrem o Progresso. */
@Composable
fun Navegacao(refeicaoDaHora: () -> Long, registrarRefeicao: Long?, aoAtenderLembrete: () -> Unit) {
    val nav = rememberNavController()
    val atual by nav.currentBackStackEntryAsState()
    val aba = ABAS.firstOrNull { a -> atual?.destination?.hasRoute(a.rota::class) == true }

    fun registrar(dia: LocalDate, refeicaoId: Long, editar: Boolean = false) =
        nav.navigate(RotaRegistrar(dia.toString(), refeicaoId, editar)) { launchSingleTop = true }

    val abrirIA: () -> Unit = { nav.navigate(RotaAjuste(Ajuste.IA)) { launchSingleTop = true } }

    LaunchedEffect(registrarRefeicao) {
        when (registrarRefeicao) {
            null -> return@LaunchedEffect
            Agendador.ID_PESO -> nav.irParaAba(RotaProgresso)
            Agendador.ID_RESUMO -> nav.abrirSemana()
            Agendador.ID_AGUA -> nav.irParaAba(RotaHoje)
            else -> registrar(LocalDate.now(), registrarRefeicao)
        }
        aoAtenderLembrete()
    }

    Column(Modifier.fillMaxSize().background(Tema.cores.fundo)) {
        NavHost(nav, RotaHoje, Modifier.weight(1f)) {
            composable<RotaHoje> { HojeTela({ dia, id, editar -> registrar(dia, id, editar) }, { nav.navigate(RotaAjuste(Ajuste.REFEICOES)) }, { nav.abrirSemana() }, { nav.navigate(RotaAjuste(Ajuste.TREINOS)) }) }
            composable<RotaProgresso> { ProgressoTela({ nav.navigate(RotaSemana) { launchSingleTop = true } }) { nav.navigate(RotaMedidas) { launchSingleTop = true } } }
            composable<RotaSemana> { SemanaTela { nav.popBackStack() } }
            composable<RotaMedidas> { MedidasTela { nav.popBackStack() } }
            composable<RotaAlimentos> { AlimentosTela({ nav.navigate(RotaReceita(it)) { launchSingleTop = true } }) { abrirIA() } }
            composable<RotaPerfil> { PerfilTela { nav.navigate(RotaAjustes) } }
            composable<RotaAjustes> { AjustesTela({ nav.navigate(RotaAjuste(it)) }) { nav.popBackStack() } }
            composable<RotaRegistrar> { e -> e.toRoute<RotaRegistrar>().let { r -> RegistrarTela(LocalDate.parse(r.dia), r.refeicaoId, r.editar, abrirIA) { nav.popBackStack() } } }
            composable<RotaReceita> { e -> RegistrarTela(LocalDate.now(), 0, editar = false, abrirIA, receitaId = e.toRoute<RotaReceita>().id) { nav.popBackStack() } }
            composable<RotaAjuste> { e ->
                val voltar: () -> Unit = { nav.popBackStack() }
                when (e.toRoute<RotaAjuste>().ajuste) {
                    Ajuste.REFEICOES -> RefeicoesTela(voltar)
                    Ajuste.TREINOS -> TreinosTela(voltar)
                    Ajuste.IA -> IaTela(voltar)
                    Ajuste.APARENCIA -> AparenciaTela(voltar)
                    Ajuste.BACKUP -> BackupTela(aoVoltar = voltar)
                    Ajuste.SOBRE -> SobreTela(voltar)
                }
            }
        }
        if (aba != null) BarraAbas(aba, { nav.irParaAba(it.rota) }) { registrar(LocalDate.now(), refeicaoDaHora()) }
    }
}

private fun NavHostController.irParaAba(rota: Any) = navigate(rota) {
    popUpTo<RotaHoje> { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Passa pelo Progresso, para o Voltar cair nele. */
private fun NavHostController.abrirSemana() {
    irParaAba(RotaProgresso)
    navigate(RotaSemana) { launchSingleTop = true }
}

@Composable
private fun BarraAbas(atual: Aba, aoEscolher: (Aba) -> Unit, aoRegistrar: () -> Unit) {
    HorizontalDivider(color = Tema.cores.linha)
    Row(Modifier.fillMaxWidth().background(Tema.cores.fundo).navigationBarsPadding().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        ABAS.take(2).forEach { BotaoAba(it, it === atual, { aoEscolher(it) }, Modifier.weight(1f)) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            val forma = RoundedCornerShape(20.dp)
            Box(
                Modifier.offset(y = (-12).dp).size(58.dp).shadow(6.dp, forma).clip(forma).background(Tema.cores.destaque)
                    .clickable(role = Role.Button, onClick = aoRegistrar),
                contentAlignment = Alignment.Center,
            ) { Icon(Icones.Mais, "Registrar comida", Modifier.size(30.dp), tint = Tema.cores.noDestaque) }
        }
        ABAS.drop(2).forEach { BotaoAba(it, it === atual, { aoEscolher(it) }, Modifier.weight(1f)) }
    }
}

@Composable
private fun BotaoAba(aba: Aba, marcada: Boolean, aoTocar: () -> Unit, modifier: Modifier) {
    val cor = if (marcada) Tema.cores.botao else Tema.cores.textoSuave
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).selectable(marcada, role = Role.Tab, onClick = aoTocar).heightIn(min = 54.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(aba.icone, null, tint = cor)
        TextoJusto(aba.nome, MaterialTheme.typography.labelSmall, cor = cor)
    }
}

/** Escolhe a refeicao mais proxima do horario atual para abrir o registro ja no lugar certo. */
fun refeicaoMaisProxima(refeicoes: List<Pair<Long, String>>, agora: LocalTime): Long =
    refeicoes.minByOrNull { (_, h) -> kotlin.math.abs(LocalTime.parse(h).toSecondOfDay() - agora.toSecondOfDay()) }?.first ?: 0
