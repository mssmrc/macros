package io.github.mssmrc.macros.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.mssmrc.macros.R
import io.github.mssmrc.macros.dados.Aparencia
import io.github.mssmrc.macros.dados.ModoTema

/** Cores ja resolvidas para o modo claro ou escuro. As telas so usam estas, nunca valores soltos. */
@Immutable
data class CoresApp(
    val fundo: Color,
    val cartao: Color,
    val linha: Color,
    val texto: Color,
    val textoSuave: Color,
    val cabecalho: Color,
    val botao: Color,
    val noBotao: Color,
    val destaque: Color,
    val noDestaque: Color,
    val suave: Color,
    val erro: Color,
    // Fixas em todas as paletas, para cada macro ser sempre reconhecido.
    val proteina: Color,
    val carbo: Color,
    val gordura: Color,
) {
    companion object {
        /** Macros sobre o cabecalho, que e escuro nos dois modos. */
        val ProteinaClara = Color(0xFFFF85B5)
        val CarboClara = Color(0xFFFFC83D)
        val GorduraClara = Color(0xFFA5D462)

        fun de(p: Paleta, escuro: Boolean) = if (escuro) CoresApp(
            fundo = misturar(p.escura, 0.15f, Color(0xFF110E10)),
            cartao = misturar(p.escura, 0.26f, Color(0xFF221D20)),
            linha = misturar(p.escura, 0.34f, Color(0xFF3D363A)),
            texto = Color(0xFFFBF4F7),
            textoSuave = Color(0xFFC4B6BD),
            cabecalho = p.escura,
            botao = p.destaque,
            noBotao = p.profunda,
            destaque = p.destaque,
            noDestaque = p.profunda,
            suave = misturar(p.destaque, 0.20f, Color(0xFF1C1719)),
            erro = Color(0xFFFFB4AB),
            proteina = ProteinaClara, carbo = CarboClara, gordura = GorduraClara,
        ) else CoresApp(
            fundo = Color.White,
            cartao = misturar(p.forte, 0.07f, Color.White),
            linha = misturar(p.forte, 0.16f, Color.White),
            texto = misturar(p.profunda, 0.70f, Color(0xFF0C080A)),
            textoSuave = misturar(p.forte, 0.20f, Color(0xFF5C565A)),
            cabecalho = p.forte,
            botao = p.forte,
            noBotao = Color.White,
            destaque = p.destaque,
            noDestaque = p.profunda,
            suave = misturar(p.destaque, 0.24f, Color.White),
            erro = Color(0xFFB3261E),
            proteina = Color(0xFFC2256E), carbo = Color(0xFFEDA400), gordura = Color(0xFF5B8A28),
        )

        private fun misturar(a: Color, parte: Float, b: Color) = Color(
            red = a.red * parte + b.red * (1 - parte),
            green = a.green * parte + b.green * (1 - parte),
            blue = a.blue * parte + b.blue * (1 - parte),
        )
    }
}

private val LocalCores = staticCompositionLocalOf { CoresApp.de(Paleta.BETERRABA, false) }

object Tema {
    val cores: CoresApp @Composable get() = LocalCores.current
}

private val Gabarito = FontFamily(
    listOf(400, 500, 600, 700, 800).map {
        Font(R.font.gabarito, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    },
)

private fun estilo(tamanho: Int, peso: Int, linha: Double = 1.3) =
    TextStyle(fontFamily = Gabarito, fontSize = tamanho.sp, fontWeight = FontWeight(peso), lineHeight = (tamanho * linha).sp)

private val Tipografia = Typography(
    displayMedium = estilo(46, 800, 1.0),
    displaySmall = estilo(32, 800, 1.05),
    headlineSmall = estilo(24, 700, 1.1),
    titleLarge = estilo(21, 700, 1.15),
    titleMedium = estilo(19, 700, 1.2),
    titleSmall = estilo(16, 600, 1.25),
    bodyLarge = estilo(16, 400, 1.4),
    bodyMedium = estilo(14, 400, 1.35),
    bodySmall = estilo(13, 400, 1.3),
    labelLarge = estilo(16, 700, 1.2),
    labelMedium = estilo(15, 600, 1.2),
    labelSmall = estilo(13, 500, 1.2),
)

@Composable
fun TemaMacros(aparencia: Aparencia = Aparencia(), conteudo: @Composable () -> Unit) {
    val escuro = modoEscuro(aparencia.modo)
    val c = CoresApp.de(Paleta.porId(aparencia.cor), escuro)
    val base = if (escuro) darkColorScheme() else lightColorScheme()
    val esquema = base.copy(
        primary = c.botao, onPrimary = c.noBotao,
        primaryContainer = c.destaque, onPrimaryContainer = c.noDestaque,
        tertiaryContainer = c.destaque, onTertiaryContainer = c.noDestaque,
        secondary = c.destaque, onSecondary = c.noDestaque,
        secondaryContainer = c.destaque, onSecondaryContainer = c.noDestaque,
        background = c.fundo, onBackground = c.texto,
        surface = c.fundo, onSurface = c.texto,
        surfaceVariant = c.cartao, onSurfaceVariant = c.textoSuave,
        surfaceContainerLowest = c.fundo, surfaceContainerLow = c.fundo, surfaceContainer = c.cartao,
        surfaceContainerHigh = c.fundo, surfaceContainerHighest = c.cartao,
        outline = c.textoSuave, outlineVariant = c.linha, error = c.erro,
    )
    CompositionLocalProvider(LocalCores provides c) {
        MaterialTheme(colorScheme = esquema, typography = Tipografia) {
            CompositionLocalProvider(LocalContentColor provides c.texto, content = conteudo)
        }
    }
}

@Composable
fun modoEscuro(modo: ModoTema) = when (modo) {
    ModoTema.AUTOMATICO -> isSystemInDarkTheme()
    ModoTema.CLARO -> false
    ModoTema.ESCURO -> true
}
