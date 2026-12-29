package io.github.mssmrc.macros.ui.treinos

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.dados.AjusteTreinos
import io.github.mssmrc.macros.dados.treinos.HealthConnect
import io.github.mssmrc.macros.dados.treinos.SituacaoFonte
import io.github.mssmrc.macros.nucleo.treino.TreinoContado
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema

@Composable
fun TreinosTela(aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> TreinosModelo(dep) }
    val situacao by modelo.situacao.collectAsStateWithLifecycle()
    val segundoPlano by modelo.segundoPlano.collectAsStateWithLifecycle()
    val mensagem by modelo.mensagem.collectAsStateWithLifecycle()
    val ocupado by modelo.ocupado.collectAsStateWithLifecycle()
    val ajuste by modelo.ajuste.collectAsStateWithLifecycle()
    val origens by modelo.origens.collectAsStateWithLifecycle()
    val recentes by modelo.recentes.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val permissao = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { modelo.respostaDaPermissao() }

    LifecycleResumeEffect(Unit) { modelo.conferir(); onPauseOrDispose {} }

    TreinosConteudo(
        situacao, segundoPlano, mensagem, ocupado, ajuste, origens, recentes, aoVoltar,
        aoConectar = { permissao.launch(modelo.permissoes) },
        aoInstalar = { abrir(contexto, Intent(Intent.ACTION_VIEW, "market://details?id=${HealthConnect.PACOTE}&url=healthconnect%3A%2F%2Fonboarding".toUri())) },
        aoAbrirHealthConnect = { abrir(contexto, Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) },
        aoSincronizar = modelo::sincronizar, aoMudarParte = modelo::mudarParte, aoMudarOrigem = modelo::mudarOrigem,
    )
}

private fun abrir(contexto: Context, intent: Intent) = try {
    contexto.startActivity(intent)
} catch (_: ActivityNotFoundException) {
    // Celular sem a loja ou sem a tela de ajustes: nao ha para onde ir.
}

@Composable
fun TreinosConteudo(
    situacao: SituacaoFonte?, segundoPlano: Boolean, mensagem: String?, ocupado: Boolean,
    ajuste: AjusteTreinos, origens: List<String>, recentes: List<TreinoContado>,
    aoVoltar: () -> Unit, aoConectar: () -> Unit, aoInstalar: () -> Unit, aoAbrirHealthConnect: () -> Unit,
    aoSincronizar: () -> Unit, aoMudarParte: (Int) -> Unit, aoMudarOrigem: (String?) -> Unit,
) = TelaInterna("Treinos e relógio", aoVoltar) {
    mensagem?.let { Cartao(Modifier.padding(start = MargemTela, end = MargemTela, top = 20.dp), Tema.cores.suave, PaddingValues(16.dp)) { Text(it) } }
    Secao("Relógio") { SecaoRelogio(situacao, segundoPlano, ocupado, ajuste, aoConectar, aoInstalar, aoAbrirHealthConnect, aoSincronizar) }
    Secao("Quanto do treino conta") {
        Segmentado(listOf(0, 25, 50, 75, 100).map { it to "$it%" }, ajuste.parte, aoMudarParte)
        TextoSuave(
            if (ajuste.parte == 0) "Os treinos aparecem no app, mas não mudam seu saldo."
            else "Um treino de 300 kcal desconta ${300 * ajuste.parte / 100} kcal do que você comeu no dia. Relógios costumam exagerar o gasto, por isso o padrão é 50%.",
            Modifier.padding(top = 8.dp),
        )
    }
    if (origens.size > 1 || ajuste.origem != null) Secao("De qual app vêm os treinos") {
        TextoSuave("Se dois apps gravam o mesmo treino, ele só conta uma vez. Escolha um app para ignorar os outros.", Modifier.padding(bottom = 4.dp))
        Cartao {
            val opcoes = listOf(null) + (origens + listOfNotNull(ajuste.origem)).distinct()
            opcoes.forEachIndexed { i, o ->
                Linha(o?.let(HealthConnect::nomeDoApp) ?: "Todos", aoTocar = { aoMudarOrigem(o) }, divisor = i < opcoes.lastIndex) { if (o == ajuste.origem) Icon(Icones.Certo, "Escolhido") }
            }
        }
    }
    if (recentes.isNotEmpty()) Secao("Últimos 30 dias") {
        Cartao {
            recentes.forEachIndexed { i, t ->
                LinhaTreino(t, "${Formato.diaCurto(t.treino.data)}, ", divisor = i < recentes.lastIndex)
            }
        }
        TextoSuave("Para deixar um treino de fora, abra o dia dele na tela Hoje.", Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun ColumnScope.SecaoRelogio(
    situacao: SituacaoFonte?, segundoPlano: Boolean, ocupado: Boolean, ajuste: AjusteTreinos,
    aoConectar: () -> Unit, aoInstalar: () -> Unit, aoAbrirHealthConnect: () -> Unit, aoSincronizar: () -> Unit,
) {
    when (situacao) {
        null -> {}
        SituacaoFonte.SEM_SUPORTE -> Text("Este celular não tem o Health Connect, que guarda os treinos do relógio. Você pode registrar os treinos à mão na tela Hoje.")
        SituacaoFonte.PRECISA_INSTALAR -> {
            Text("Falta instalar ou atualizar o Health Connect, o app do Google que guarda os treinos do relógio. É grátis.")
            BotaoPrincipal("Abrir na Play Store", aoInstalar, Modifier.fillMaxWidth().padding(top = 12.dp))
        }
        SituacaoFonte.SEM_PERMISSAO -> {
            Text("O app lê os treinos que o seu relógio guarda no Health Connect. Funciona com Zepp, Samsung Health, Mi Fitness e outros.")
            TextoSuave("Antes, confira no app do relógio se o envio para o Health Connect está ligado.", Modifier.padding(vertical = 8.dp))
            BotaoPrincipal(if (ocupado) "Conectando..." else "Conectar", aoConectar, Modifier.fillMaxWidth(), ativo = !ocupado)
            BotaoTexto("Abrir o Health Connect", aoAbrirHealthConnect, Modifier.padding(top = 4.dp))
        }
        SituacaoFonte.PRONTA -> {
            Text(ajuste.ultimaLeitura?.let { "Conectado. Última leitura em ${Formato.diaEHora(it)}." } ?: "Conectado.")
            TextoSuave(
                if (segundoPlano) "O app lê os treinos novos de hora em hora e sempre que você o abre." else "O app lê os treinos novos sempre que você o abre.",
                Modifier.padding(top = 2.dp, bottom = 12.dp),
            )
            BotaoPrincipal(if (ocupado) "Lendo..." else "Sincronizar agora", aoSincronizar, Modifier.fillMaxWidth(), ativo = !ocupado)
            BotaoTexto("Mudar permissões no Health Connect", aoAbrirHealthConnect, Modifier.padding(top = 4.dp))
        }
    }
}
