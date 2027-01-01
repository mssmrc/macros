package io.github.mssmrc.macros

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.glance.GlanceId
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mssmrc.macros.dados.armazemPreferencias
import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.widget.AguaWidget
import io.github.mssmrc.macros.widget.BeberAcao
import io.github.mssmrc.macros.widget.ResumoWidget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/** Desenha os widgets como a tela inicial faria e toca no botao de copo. Imagens em app/build/telas/widgets. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetTest {
    private val app = ApplicationProvider.getApplicationContext<MacrosApp>()
    private val dep = app.dependencias
    private val hoje = LocalDate.now()

    private object Id : GlanceId

    @After fun limpar(): Unit = runBlocking { app.armazemPreferencias.edit { it.clear() } }

    private fun textos(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> (0 until v.childCount).flatMap { textos(v.getChildAt(it)) }
        else -> emptyList()
    }

    private suspend fun desenhar(widget: GlanceAppWidget, nome: String, largura: Int, altura: Int, copo: Int? = null): List<String> {
        val estado = mutablePreferencesOf().also { if (copo != null) it[AguaWidget.COPO] = copo }
        val visual = widget.compose(app, size = DpSize(largura.dp, altura.dp), state = estado)
        val moldura = FrameLayout(app)
        moldura.addView(visual.apply(app, moldura))
        val d = app.resources.displayMetrics.density
        val (w, h) = (largura * d).toInt() to (altura * d).toInt()
        moldura.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        moldura.layout(0, 0, w, h)
        val imagem = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        moldura.draw(Canvas(imagem))
        File("build/telas/widgets").apply { mkdirs() }.resolve("$nome.png").outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return textos(moldura)
    }

    @Test fun `mostra o dia e o botao soma o copo escolhido`() = runBlocking {
        assertTrue("Abra o app para criar sua meta." in desenhar(ResumoWidget(), "resumo-vazio", 260, 130))
        dep.perfil.salvar(Perfil(Sexo.MASCULINO, LocalDate.of(1990, 1, 1), 178.0))
        dep.perfil.pesar(hoje, 80.0)
        dep.agua.ajustar(AjusteAgua(300, 2000))
        val antes = dep.agua.copos(hoje).first().sumOf { it.ml }

        BeberAcao().onAction(app, Id, actionParametersOf(BeberAcao.ML to 750))
        assertEquals(antes + 750, dep.agua.copos(hoje).first().sumOf { it.ml })

        val resumo = desenhar(ResumoWidget(), "resumo", 300, 135)
        assertTrue("$resumo", "kcal cabem hoje" in resumo && "+300" in resumo && "0,75 L" in resumo && "Proteína" in resumo)
        desenhar(ResumoWidget(), "resumo-estreito", 190, 132)
        desenhar(ResumoWidget(), "resumo-baixo", 185, 102)
        val agua = desenhar(AguaWidget(), "agua", 150, 150, copo = 750)
        assertTrue("$agua", "750 ml" in agua && "de 2 L" in agua && "+750" in agua)
        assertTrue("+300" in desenhar(AguaWidget(), "agua-baixo", 150, 56))
    }
}
