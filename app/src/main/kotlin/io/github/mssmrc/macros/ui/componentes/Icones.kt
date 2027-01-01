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
    val Engrenagem = icone("M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M10.1 5.3L10.4 2.5L13.6 2.5L13.9 5.3L15.5 5.9L17.5 4.2L19.8 6.5L18.1 8.5L18.7 10.1L21.5 10.4L21.5 13.6L18.7 13.9L18.1 15.5L19.8 17.5L17.5 19.8L15.5 18.1L13.9 18.7L13.6 21.5L10.4 21.5L10.1 18.7L8.5 18.1L6.5 19.8L4.2 17.5L5.9 15.5L5.3 13.9L2.5 13.6L2.5 10.4L5.3 10.1L5.9 8.5L4.2 6.5L6.5 4.2L8.5 5.9z")
    val Camera = icone("M4 8h3l2-3h6l2 3h3v11H4zM8.500 13a3.500 3.500 0 1 0 7 0a3.500 3.500 0 1 0 -7 0")
    val Microfone = icone("M12 3a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5 11a7 7 0 0 0 14 0M12 18v3")
    val Codigo = icone("M4 6v12M7.500 6v12M11 6v12M13.500 6v12M17 6v12M20 6v12")
    val Lapis = icone("M4 20l1-4L16 5l3 3L8 19zM14 7l3 3")
    val Copo = icone("M6 4h12l-1.500 16h-9zM7 10h10")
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
