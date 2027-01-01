package io.github.mssmrc.macros

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.mssmrc.macros.dados.Aparencia
import io.github.mssmrc.macros.ui.Navegacao
import io.github.mssmrc.macros.ui.NavegacaoInicial
import io.github.mssmrc.macros.ui.refeicaoMaisProxima
import io.github.mssmrc.macros.ui.tema.Tema
import io.github.mssmrc.macros.ui.tema.TemaMacros
import io.github.mssmrc.macros.ui.tema.modoEscuro
import io.github.mssmrc.macros.widget.atualizarWidgets
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalTime

class MainActivity : ComponentActivity() {
    private var refeicaoDoLembrete by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        if (savedInstanceState == null) lerLembrete(intent)
        val dep = (application as MacrosApp).dependencias
        lifecycleScope.launch { dep.lembretes.reagendar() }

        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { dep.treinos.sincronizarSePassouTempo() } }

        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { dep.resumo.collect { atualizarWidgets(this@MainActivity) } } }

        // O app de desenvolvimento tem outro nome de pacote e nao se atualiza por esse caminho.
        if (!BuildConfig.DEBUG) lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { dep.versoes.conferirSePassouTempo() } }

        setContent { AppMacros(dep, refeicaoDoLembrete) { refeicaoDoLembrete = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        lerLembrete(intent)
    }

    private fun lerLembrete(intent: Intent) {
        if (intent.hasExtra(EXTRA_REGISTRAR)) refeicaoDoLembrete = intent.getLongExtra(EXTRA_REGISTRAR, 0)
    }

    @Composable
    private fun BarrasDoSistema(escuro: Boolean) = DisposableEffect(escuro) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = if (escuro) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        onDispose {}
    }

    @Composable
    private fun AppMacros(dep: Dependencias, registrar: Long?, aoAtender: () -> Unit) {
        // Nulo so no primeiro instante, enquanto o app le o que esta salvo.
        val inicio by produceState<Pair<Aparencia, Boolean>?>(null) {
            combine(dep.preferencias.aparencia, dep.perfil.metas) { a, m -> a to (m != null) }.collect { value = it }
        }
        val refeicoes by dep.diario.refeicoes.collectAsStateWithLifecycle(emptyList())
        val (aparencia, temPerfil) = inicio ?: return
        TemaMacros(aparencia) {
            BarrasDoSistema(modoEscuro(aparencia.modo))
            Box(Modifier.fillMaxSize().background(Tema.cores.fundo)) {
                if (temPerfil) Navegacao(
                    { refeicaoMaisProxima(refeicoes.filter { !it.arquivada }.map { it.id to it.horario }, LocalTime.now()) }, registrar, aoAtender,
                ) else NavegacaoInicial()
                // Sem esta faixa, o conteudo rolado passa por tras da hora e da bateria.
                Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Tema.cores.cabecalho))
            }
        }
    }

    companion object {
        const val EXTRA_REGISTRAR = "registrarRefeicao"
    }
}
