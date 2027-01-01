package io.github.mssmrc.macros

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.datastore.preferences.core.edit
import io.github.mssmrc.macros.dados.armazemPreferencias
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * Usa o app de verdade, do cadastro ate o registro, como uma pessoa faria.
 * Cada passo salva uma imagem em app/build/telas para conferir o visual.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
open class FluxoTest {
    protected open val pastaDasFotos = "claro"

    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private fun esperar(texto: String) = app.waitUntilAtLeastOneExists(hasText(texto, substring = true), 15_000)
    private fun tocar(texto: String) { esperar(texto); app.onAllNodesWithText(texto).onFirst().performClick() }
    private fun rolarETocar(texto: String) { esperar(texto); app.onAllNodesWithText(texto).onFirst().performScrollTo().performClick() }
    private fun digitar(rotulo: String, texto: String) = app.onNode(hasSetTextAction() and hasText(rotulo, substring = true)).performTextInput(texto)
    private fun buscar(texto: String) = app.onNodeWithContentDescription("Digite um alimento").performTextInput(texto)

    private fun foto(nome: String) {
        app.waitForIdle()
        val pasta = File("build/telas/$pastaDasFotos").apply { mkdirs() }
        // Folhas e avisos abrem em outra janela: cada janela vira uma imagem.
        app.onAllNodes(isRoot()).fetchSemanticsNodes().forEachIndexed { i, no ->
            val tela = (no.root as ViewRootForTest).view.rootView
            val imagem = Bitmap.createBitmap(tela.width, tela.height, Bitmap.Config.ARGB_8888)
            app.runOnUiThread { tela.draw(Canvas(imagem)) }
            File(pasta, if (i == 0) "$nome.png" else "$nome-janela$i.png").outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** Os dois avisos da tela Hoje, com dados prontos: uma versao nova e um mes de peso caindo rapido. */
    @Test fun `avisos da tela hoje`() {
        val dep = (app.activity.application as MacrosApp).dependencias
        val hoje = LocalDate.now()
        runBlocking {
            dep.preferencias.salvarVersao("99.0.0", Instant.now())
            dep.perfil.salvar(Perfil(Sexo.FEMININO, LocalDate.of(1992, 3, 4), 165.0, 28.0))
            for (i in 0..28 step 2) dep.perfil.pesar(hoje.minusDays(28L - i), 70.0 - i * 0.08)
            val comida = Alimento("meu:1", "Comida", Alimento.GRUPO_USUARIO, Nutrientes(1600.0, 100.0, 180.0, 50.0), medidas = listOf(Medida("dia", 100.0)))
            for (i in 1L..20L) dep.diario.adicionar(hoje.minusDays(i), 1, listOf(ItemComida.de(comida, Porcao(1.0, comida.medidas.first()))))
        }
        esperar("Versão 99.0.0 disponível"); esperar("Acertar sua meta?"); foto("24-avisos")
        rolarETocar("Agora não"); app.waitUntilDoesNotExist(hasText("Versão 99.0.0 disponível"), 5_000)
        app.onNode(hasText("Usar ", substring = true)).performScrollTo().performClick()
        app.waitUntilDoesNotExist(hasText("Acertar sua meta?"), 5_000)
        tocar("Perfil"); esperar("Voltar à meta calculada"); app.onNodeWithText("Voltar à meta calculada").performScrollTo(); foto("25-corrigida")
    }

    /** As preferencias vivem no processo inteiro; sem limpar, o tema de um teste vaza para o proximo. */
    @After fun limpar() = runBlocking<Unit> { app.activity.armazemPreferencias.edit { it.clear() } }

    @Test fun `do cadastro ao primeiro dia registrado`() {
        esperar("Qual é o seu objetivo?"); tocar("Perder"); foto("01-inicio")
        tocar("Continuar"); tocar("Masculino")
        digitar("Nascimento", "01051990"); digitar("Altura", "178"); digitar("Peso", "80,4"); foto("02-dados")
        tocar("Continuar"); app.onNodeWithContentDescription("Cerca de 22% de gordura").performClick(); foto("03-gordura")
        tocar("Continuar"); tocar("Caminho um pouco"); foto("04-rotina")
        tocar("Continuar"); foto("05-meta"); tocar("Começar")

        esperar("Refeições"); foto("06-hoje-vazio")
        app.onNodeWithContentDescription("Registrar comida").performClick()
        buscar("2 ovos"); esperar("Ovo, cozido"); foto("07-busca"); tocar("Ovo, cozido")
        app.waitUntilAtLeastOneExists(hasContentDescription("Quantidade")); foto("08-porcao")
        buscar("150 g de arroz"); tocar("Arroz branco, cozido"); esperar("No prato, 2 itens"); esperar("escumadeira"); foto("09-prato")
        rolarETocar("Salvar como prato favorito"); digitar("Nome do prato", "Ovo com arroz"); foto("10-favorito"); tocar("Salvar prato")
        app.waitUntilDoesNotExist(hasText("Nome do prato"), 5_000)
        tocar("Almoço"); tocar("Salvar"); app.waitUntilDoesNotExist(hasText("Registrar comida"), 5_000)

        // Texto exato: "338 kcal" tambem aparece no prato favorito, antes de o almoco atualizar.
        app.waitUntilAtLeastOneExists(hasText("338 kcal"), 15_000); tocar("Almoço"); foto("11-hoje"); esperar("2 unidades, 100 g")
        rolarETocar("Pratos favoritos que ainda cabem"); foto("12-hoje-fim")

        rolarETocar("Bebi um copo de 250 ml"); esperar("meta de 2 litros"); esperar("250 ml")
        rolarETocar("Mudar o copo e a meta"); foto("12a-copo"); rolarETocar("Salvar"); app.waitUntilDoesNotExist(hasText("Tamanho do copo"), 5_000)
        app.onNodeWithText("Fibras e sódio").performScrollTo(); foto("12d-fibras")

        rolarETocar("Registrar treino"); rolarETocar("Corrida"); digitar("Minutos", "30"); foto("12b-treino"); rolarETocar("Salvar treino")
        esperar("= saldo de"); rolarETocar("Corrida"); esperar("Descontar do dia"); foto("12c-treino-aberto")
        rolarETocar("Fechar"); app.waitUntilDoesNotExist(hasText("Descontar do dia"), 5_000)

        tocar("Progresso"); esperar("Meta da semana"); foto("13-progresso")
        tocar("Pesar hoje"); foto("14-pesar"); tocar("Salvar")
        rolarETocar("Medir hoje"); digitar("Cintura", "88,5"); rolarETocar("Salvar"); esperar("88,5 cm")
        app.onNodeWithText("Macros").performScrollTo(); foto("14b-macros")
        tocar("Alimentos"); esperar("Ovo com arroz"); foto("15-alimentos")
        rolarETocar("Cadastrar alimento"); digitar("Nome", "Granola da feira"); digitar("Calorias", "420"); digitar("Proteína", "10"); foto("16-novo-alimento")
        rolarETocar("Salvar"); esperar("Granola da feira")

        rolarETocar("Criar receita"); esperar("Nova receita"); buscar("300 g de arroz"); tocar("Arroz branco, cozido"); tocar("Continuar")
        digitar("Nome da receita", "Arroz de forno"); digitar("Rende quantas", "4"); esperar("Cada porção: 75 g"); foto("16b-receita"); rolarETocar("Salvar receita")
        esperar("por porção, rende 4")

        app.onNodeWithContentDescription("Registrar comida").performClick(); esperar("Código"); foto("16c-registrar")
        buscar("arroz de forno"); tocar("Arroz de forno"); esperar("1 porção, 75 g")
        app.onNodeWithContentDescription("Registrar por foto").performClick(); esperar("Conectar uma IA"); foto("16d-sem-ia"); rolarETocar("Conectar uma IA")
        esperar("Chave do Gemini"); foto("16e-ia"); app.onNodeWithContentDescription("Voltar").performScrollTo().performClick()
        esperar("No prato, 1 item"); app.onNodeWithContentDescription("Voltar").performClick(); tocar("Sair")

        tocar("Perfil"); esperar("Sua meta"); foto("17-perfil")
        rolarETocar("Definida por mim"); esperar("Sua meta do dia")
        app.onNode(hasSetTextAction() and hasText("Calorias", substring = true)).performTextReplacement("1200"); esperar("O mínimo para você")
        app.onNode(hasSetTextAction() and hasText("Calorias", substring = true)).performTextReplacement("2100"); foto("17c-meta"); rolarETocar("Usar esta meta")
        esperar("Mudar calorias e macros"); esperar("2.100"); foto("17d-meta-manual")
        app.onNodeWithText("Meta conferida pelo seu peso").performScrollTo(); foto("17a-correcao")
        app.onNodeWithContentDescription("Configurações").performScrollTo().performClick(); esperar("Seus dados"); foto("17b-ajustes")
        rolarETocar("Aparência"); esperar("Cor do app"); tocar("Escuro"); tocar("Mirtilo"); Thread.sleep(300); foto("18-aparencia")
        app.onNodeWithContentDescription("Voltar").performClick()
        rolarETocar("Backup e conta Google"); esperar("Entrar com o Google"); foto("20-backup")
        app.onNodeWithContentDescription("Voltar").performClick()
        rolarETocar("Treinos e relógio"); esperar("Quanto do treino conta"); foto("21-relogio")
        app.onNodeWithContentDescription("Voltar").performClick()
        rolarETocar("Sobre o app"); esperar("Procurar versão nova"); foto("23-sobre")
        app.onNodeWithContentDescription("Voltar").performClick()
        rolarETocar("Exportar registros"); foto("22b-exportar"); tocar("Planilha (CSV)"); esperar("Duas planilhas")
        rolarETocar("Fechar"); app.waitUntilDoesNotExist(hasText("Duas planilhas", substring = true), 5_000)
        rolarETocar("Contar um problema"); digitar("O que aconteceu", "O botão não abre"); foto("22-problema"); rolarETocar("Fechar")
        app.waitUntilDoesNotExist(hasText("O que aconteceu", substring = true), 5_000)
        rolarETocar("Refeições e lembretes"); esperar("Suas refeições"); tocar("Jantar"); foto("19-refeicao")
        app.onNodeWithText("Editar refeição").assertExists()
    }
}

/** O mesmo caminho em celular pequeno, modo escuro e letra grande, onde os textos costumam estourar. */
@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xhdpi")
class FluxoTelaPequenaTest : FluxoTest() {
    override val pastaDasFotos = "pequena-escura"

    init { RuntimeEnvironment.setFontScale(1.3f) }
}
