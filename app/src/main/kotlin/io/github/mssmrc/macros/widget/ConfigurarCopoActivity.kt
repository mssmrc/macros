package io.github.mssmrc.macros.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import io.github.mssmrc.macros.MacrosApp
import io.github.mssmrc.macros.dados.Aparencia
import io.github.mssmrc.macros.nucleo.agua.RegrasAgua
import io.github.mssmrc.macros.ui.agua.lerMl
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.tema.Tema
import io.github.mssmrc.macros.ui.tema.TemaMacros
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Aberta ao colocar o widget de agua e ao reconfigurar: pergunta o tamanho do copo daquele botao. */
class ConfigurarCopoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val resposta = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget)
        // Se a pessoa voltar sem salvar, o Android desiste de colocar o widget.
        setResult(RESULT_CANCELED, resposta)
        if (AppWidgetManager.getInstance(this).getAppWidgetInfo(widget) == null) { finish(); return }
        val dep = (application as MacrosApp).dependencias
        val id = GlanceAppWidgetManager(this).getGlanceIdBy(widget)
        setContent {
            val inicio by produceState<Pair<Aparencia, Int>?>(null) {
                val copo = getAppWidgetState(this@ConfigurarCopoActivity, PreferencesGlanceStateDefinition, id)[AguaWidget.COPO] ?: dep.agua.ajuste.first().copoMl
                value = dep.preferencias.aparencia.first() to copo
            }
            val (aparencia, copo) = inicio ?: return@setContent
            TemaMacros(aparencia) {
                Box(Modifier.fillMaxSize().background(Tema.cores.fundo)) {
                    EscolhaDoCopo(copo, ::finish) { ml ->
                        lifecycleScope.launch {
                            updateAppWidgetState(this@ConfigurarCopoActivity, id) { it[AguaWidget.COPO] = ml }
                            AguaWidget().update(this@ConfigurarCopoActivity, id)
                            setResult(RESULT_OK, resposta)
                            finish()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EscolhaDoCopo(atual: Int, aoVoltar: () -> Unit, aoSalvar: (Int) -> Unit) {
    var texto by rememberSaveable { mutableStateOf("$atual") }
    val ml = lerMl(texto, RegrasAgua.COPO)
    TelaInterna("Botão de copo", aoVoltar) {
        Secao("Quanto cabe no seu copo?") {
            Campo(texto, { texto = it }, "Tamanho do copo", unidade = "ml", numerico = true, erro = if (ml == null) "Use de ${RegrasAgua.COPO.first} a ${RegrasAgua.COPO.last} ml." else null)
            TextoSuave("Cada toque no botão soma essa quantidade. Você pode pôr mais de um botão, por exemplo um para o copo e outro para a garrafa.", Modifier.padding(top = 10.dp))
            BotaoPrincipal("Pronto", { ml?.let(aoSalvar) }, Modifier.fillMaxWidth().padding(top = 16.dp), ativo = ml != null)
        }
    }
}
