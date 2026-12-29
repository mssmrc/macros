package io.github.mssmrc.macros.ui.componentes

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import io.github.mssmrc.macros.nucleo.perfil.Sexo

private val CINTURA = floatArrayOf(10f, 11.5f, 13.5f, 17f, 21f)
private val OMBRO = floatArrayOf(21f, 20f, 19.5f, 20.5f, 22f)
private val QUADRIL = floatArrayOf(12f, 13f, 14.5f, 17f, 20f)

/** Silhueta desenhada por medidas; [nivel] vai de 0 (mais magra) a 4. */
@Composable
fun FiguraCorporal(nivel: Int, sexo: Sexo, cor: Color, modifier: Modifier = Modifier) {
    val caminho = remember(nivel, sexo) {
        val mulher = sexo == Sexo.FEMININO
        val w = CINTURA[nivel]
        val s = OMBRO[nivel] - if (mulher) 3 else 0
        val q = QUADRIL[nivel] + if (mulher) 3 else 0
        val a = 6 + nivel * 0.6f
        PathParser().parsePathString(
            "M23 10a7 7 0 1 0 14 0a7 7 0 1 0 -14 0" +
                "M${30 - s} 28Q30 18 ${30 + s} 28Q${30 + s + a * .5f} 45 ${30 + s + a * .6f} 62L${30 + s - 1} 62Q${30 + s - 2} 48 ${30 + s - a} 38" +
                "Q${30 + w} 48 ${30 + w} 55Q${30 + q} 62 ${30 + q} 70L${30 + q * .6f} 106H31.5L30 78 28.5 106H${30 - q * .6f}L${30 - q} 70" +
                "Q${30 - q} 62 ${30 - w} 55Q${30 - w} 48 ${30 - s + a} 38Q${30 - s + 2} 48 ${30 - s + 1} 62L${30 - s - a * .6f} 62Q${30 - s - a * .5f} 45 ${30 - s} 28Z",
        ).toPath()
    }
    Canvas(modifier) {
        val escala = minOf(size.width / 64f, size.height / 110f)
        translate((size.width - 60f * escala) / 2, 0f) {
            scale(escala, pivot = Offset.Zero) { drawPath(caminho, cor) }
        }
    }
}
