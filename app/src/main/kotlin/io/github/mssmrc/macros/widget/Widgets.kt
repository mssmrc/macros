package io.github.mssmrc.macros.widget

import android.content.Context
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.MacrosApp
import io.github.mssmrc.macros.MainActivity
import io.github.mssmrc.macros.R
import io.github.mssmrc.macros.dados.Aparencia
import io.github.mssmrc.macros.dados.ModoTema
import io.github.mssmrc.macros.dados.ResumoDoDia
import io.github.mssmrc.macros.nucleo.agua.RegrasAgua
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.tema.CoresApp
import io.github.mssmrc.macros.ui.tema.Paleta
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

// Widgets da tela inicial. Widget novo: crie o GlanceAppWidget e o Receiver aqui, o xml em res/xml,
// declare no manifesto e inclua em atualizarWidgets. Toda ActionCallback precisa de @Keep.

/** Calorias e macros que ainda cabem, com o botao de copo. */
class ResumoWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(180.dp, 100.dp), DpSize(260.dp, 100.dp), DpSize(180.dp, 128.dp), DpSize(260.dp, 128.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) = comResumo(context) { Resumo(it) }
}

/** So agua. Cada widget destes guarda o proprio tamanho de copo, escolhido em [ConfigurarCopoActivity]. */
class AguaWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 48.dp), DpSize(110.dp, 100.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) = comResumo(context) { Agua(it, currentState<Preferences>()[COPO] ?: it.agua.copoMl) }

    companion object { val COPO = intPreferencesKey("copoMl") }
}

class ResumoReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = ResumoWidget() }
class AguaReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = AguaWidget() }

suspend fun atualizarWidgets(contexto: Context) {
    ResumoWidget().updateAll(contexto)
    AguaWidget().updateAll(contexto)
}

/** Toque no botao de copo: soma na hora, sem abrir o app. @Keep porque o Glance a cria pelo nome no APK final. */
@Keep
class BeberAcao : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val ml = parameters[ML] ?: return
        context.dependencias.agua.beber(LocalDate.now(), ml)
        atualizarWidgets(context)
    }

    companion object { val ML = ActionParameters.Key<Int>("ml") }
}

private val Context.dependencias: Dependencias get() = (applicationContext as MacrosApp).dependencias

private suspend fun GlanceAppWidget.comResumo(contexto: Context, conteudo: @Composable (ResumoDoDia) -> Unit) {
    val fluxo = contexto.dependencias.resumo
    val inicial = fluxo.first()
    provideContent { val resumo by fluxo.collectAsState(inicial); conteudo(resumo) }
}

private val branco = ColorProvider(Color.White)
private val brancoSuave = ColorProvider(Color.White.copy(alpha = 0.78f))
private val trilho = ColorProvider(Color.White.copy(alpha = 0.22f))
private fun letra(tamanho: Int, cor: ColorProvider = branco, forte: Boolean = false) =
    TextStyle(color = cor, fontSize = tamanho.sp, fontWeight = if (forte) FontWeight.Bold else FontWeight.Normal)

private fun fundo(a: Aparencia): ColorProvider {
    val claro = CoresApp.de(Paleta.porId(a.cor), false).cabecalho
    val escuro = CoresApp.de(Paleta.porId(a.cor), true).cabecalho
    return when (a.modo) { ModoTema.AUTOMATICO -> ColorProvider(claro, escuro); ModoTema.CLARO -> ColorProvider(claro); ModoTema.ESCURO -> ColorProvider(escuro) }
}

private fun base(a: Aparencia) = GlanceModifier.fillMaxSize().background(fundo(a)).cornerRadius(24.dp).clickable(actionStartActivity<MainActivity>())

@Composable
internal fun Resumo(r: ResumoDoDia) = Column(base(r.aparencia).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    val resta = r.restante
    if (resta == null) { Text("Abra o app para criar sua meta.", style = letra(16)); return@Column }
    val estreito = LocalSize.current.width < 260.dp
    val baixo = LocalSize.current.height < 128.dp
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(GlanceModifier.defaultWeight()) {
            Text(Formato.inteiro(abs(resta.kcal)), maxLines = 1, style = letra(if (baixo) 24 else 28, forte = true))
            Text((if (resta.kcal >= 0) "kcal cabem" else "kcal acima") + if (estreito) "" else " hoje", maxLines = 1, style = letra(13, brancoSuave))
        }
        BotaoCopo(r.agua.copoMl, r.aparencia)
    }
    Spacer(GlanceModifier.height(if (baixo) 4.dp else 8.dp))
    Row(GlanceModifier.fillMaxWidth()) {
        Numero(gramas(resta.proteina), if (estreito) "Prot." else "Proteína", baixo, CoresApp.ProteinaClara, GlanceModifier.defaultWeight())
        Numero(gramas(resta.carbo), "Carbo", baixo, CoresApp.CarboClara, GlanceModifier.defaultWeight())
        Numero(gramas(resta.gordura), if (estreito) "Gord." else "Gordura", baixo, CoresApp.GorduraClara, GlanceModifier.defaultWeight())
        // Em litros, sempre curto: "0,75 L".
        Numero(String.format(Locale.forLanguageTag("pt-BR"), "%.2f L", r.aguaMl / 1000.0), "Água", baixo, Color.White, GlanceModifier.defaultWeight())
    }
}

private fun gramas(falta: Double) = "${if (falta < 0) "+" else ""}${Formato.inteiro(abs(falta))} g"

/** No widget baixo o nome nao cabe embaixo, entao some: a cor e a ordem sao as mesmas do app. */
@Composable
private fun Numero(valor: String, nome: String, baixo: Boolean, cor: Color, modifier: GlanceModifier) = Column(modifier.semantics { contentDescription = "$nome: $valor" }) {
    Text(valor, maxLines = 1, style = letra(14, ColorProvider(cor), forte = true))
    if (!baixo) Text(nome, maxLines = 1, style = letra(12, brancoSuave))
}

@Composable
internal fun Agua(r: ResumoDoDia, copoMl: Int) {
    val alto = LocalSize.current.height >= 100.dp
    val fracao = (r.aguaMl / r.agua.metaMl.toFloat()).coerceIn(0f, 1f)
    if (alto) Column(base(r.aparencia).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(litros(r.aguaMl), maxLines = 1, style = letra(24, forte = true))
        Text("de ${litros(r.agua.metaMl)}", maxLines = 1, style = letra(13, brancoSuave))
        Spacer(GlanceModifier.height(6.dp))
        LinearProgressIndicator(fracao, GlanceModifier.fillMaxWidth().height(6.dp), ColorProvider(Paleta.porId(r.aparencia.cor).destaque), trilho)
        Spacer(GlanceModifier.height(8.dp))
        BotaoCopo(copoMl, r.aparencia, GlanceModifier.fillMaxWidth())
    } else Row(base(r.aparencia).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(litros(r.aguaMl), GlanceModifier.defaultWeight(), maxLines = 1, style = letra(14, forte = true))
        BotaoCopo(copoMl, r.aparencia)
    }
}

/** "1,25 L": curto, para caber no widget. */
private fun litros(ml: Int) = RegrasAgua.texto(ml).replace(Regex(" litros?"), " L")

@Composable
private fun BotaoCopo(ml: Int, a: Aparencia, modifier: GlanceModifier = GlanceModifier) {
    val cores = CoresApp.de(Paleta.porId(a.cor), false)
    Row(
        modifier.background(ColorProvider(cores.destaque)).cornerRadius(20.dp).padding(horizontal = 10.dp).height(40.dp)
            .clickable(actionRunCallback<BeberAcao>(actionParametersOf(BeberAcao.ML to ml))).semantics { contentDescription = "Somar um copo de $ml ml" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(ImageProvider(R.drawable.ic_copo), null, GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(ColorProvider(cores.noDestaque)))
        Spacer(GlanceModifier.width(4.dp))
        Text("+$ml", maxLines = 1, style = letra(15, ColorProvider(cores.noDestaque), forte = true))
    }
}
