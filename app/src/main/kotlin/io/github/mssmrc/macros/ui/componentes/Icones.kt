package io.github.mssmrc.macros.ui.componentes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Icones de traco em grade 24x24. Para criar um novo, cole o "d" do SVG. */
object Icones {
    val Hoje = icone("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M7.5 12a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0 -9 0")
    val Grafico = icone("M4 19V11M10 19V5M16 19v-6M21 19H3")
    val Mais = icone("M12 5v14M5 12h14")
    val Menos = icone("M5 12h14")
    val Fechar = icone("M7 7l10 10M17 7L7 17")
    val Perfil = icone("M8 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M4 21c0-4.5 3.5-7 8-7s8 2.5 8 7")
    val Fogo = icone("M12 3c1 4 6 6 6 11a6 6 0 0 1-12 0c0-2.5 1.5-4 2.5-5 .5 1.5 1 2 2 2.5C10 8 10.5 5 12 3z")
    val Busca = icone("M4 11a7 7 0 1 0 14 0a7 7 0 1 0 -14 0M20 20l-4-4")
    val Repetir = icone("M4 9a8 8 0 0 1 14-3l2 2M20 4v4h-4M20 15a8 8 0 0 1-14 3l-2-2M4 20v-4h4")
    val Talheres = icone("M5 3v7a2 2 0 0 0 4 0V3M7 12v9M17 3c-2 1-3 4-3 7h3zM17 3v18")
    val Voltar = icone("M15 5l-7 7 7 7")
    val Avancar = icone("M9 5l7 7-7 7")
    val Certo = icone("M5 12l5 5 9-10")
    val Estrela = icone("M12 4l2.4 5 5.6.7-4.100 3.800 1.100 5.500L12 16.300 7 19l1.100-5.500L4 9.700 9.600 9z")
    val Treino = icone("M4 9v6M7 6v12M17 6v12M20 9v6M7 12h10")
    val Engrenagem = icone("M9.500 12a2.500 2.500 0 1 0 5 0a2.500 2.500 0 1 0 -5 0M5.500 12a6.500 6.500 0 1 0 13 0a6.500 6.500 0 1 0 -13 0M12 2.500v3M12 18.500v3M2.500 12h3M18.500 12h3M5.300 5.300l2.100 2.100M16.600 16.600l2.100 2.100M5.300 18.700l2.100-2.100M16.600 7.400l2.100-2.100")
    val Lixeira = icone("M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5")

    private fun icone(caminho: String) = ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(caminho),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
