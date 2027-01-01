package io.github.mssmrc.macros

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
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
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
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

    /** Quem chegou ao peso em uma segunda-feira cheia de novidades: manter, resumo da semana e ideias. */
    @Test fun `chegada ao peso e resumo da semana`() {
        val dep = (app.activity.application as MacrosApp).dependencias
        val hoje = LocalDate.now()
        runBlocking {
            dep.perfil.salvar(Perfil(Sexo.FEMININO, LocalDate.of(1992, 3, 4), 165.0, 28.0, objetivo = Objetivo.PERDER, pesoDesejadoKg = 62.0))
            for (i in listOf(35L, 20L, 7L, 0L)) dep.perfil.pesar(hoje.minusDays(i), 61.0 + i * 0.05)
            for ((i, cm) in listOf(60L to 84.0, 30L to 81.5, 0L to 79.0)) dep.perfil.medir(hoje.minusDays(i), mapOf(ParteCorpo.CINTURA to cm, ParteCorpo.QUADRIL to cm + 20))
            val frango = Alimento("meu:1", "Peito de frango", Alimento.GRUPO_USUARIO, Nutrientes(160.0, 32.0, 0.0, 3.0), medidas = listOf(Medida("filé", 120.0)))
            val arroz = Alimento("meu:2", "Arroz com feijão", Alimento.GRUPO_USUARIO, Nutrientes(110.0, 4.0, 21.0, 1.0), medidas = listOf(Medida("escumadeira", 100.0)))
            for (i in 1L..13L) dep.diario.adicionar(hoje.minusDays(i), 1, listOf(ItemComida.de(frango, Porcao(3.0, frango.medidas.first())), ItemComida.de(arroz, Porcao(7.0, arroz.medidas.first()))))
            dep.diario.adicionar(hoje, 1, listOf(ItemComida.de(frango, Porcao(1.0, frango.medidas.first())), ItemComida.de(arroz, Porcao(2.0, arroz.medidas.first()))))
            dep.agua.beber(hoje.minusDays(7), 1800)
        }
        esperar("Você chegou aos 62 kg"); esperar("Ideias para o que ainda cabe"); foto("26-chegada")
        app.onNodeWithText("Outra quantidade").performScrollTo(); foto("27-ideias")
        tocar("Progresso"); rolarETocar("Semana"); esperar("Semana passada"); foto("28a-topo"); app.onNodeWithText("Macros").performScrollTo(); foto("28-semana")
        app.onNodeWithContentDescription("Voltar").performScrollTo().performClick(); esperar("Você chegou aos 62 kg"); foto("28c-progresso")
        rolarETocar("Medidas"); esperar("Últimas medidas"); foto("28b-medidas"); rolarETocar("Cintura"); esperar("a menos desde"); foto("29-cintura")
        rolarETocar("Fechar"); app.waitUntilDoesNotExist(hasText("Fechar"), 5_000); app.onNodeWithContentDescription("Voltar").performClick()
        tocar("Hoje"); rolarETocar("Passar a manter"); app.waitUntilDoesNotExist(hasText("Você chegou aos 62 kg"), 5_000)
    }

    /** Dois meses perdendo peso, com a fita toda semana: a previsao usa o ritmo real e a gordura nova e oferecida. */
    @Test fun `previsao no ritmo real e composicao do corpo`() {
        val dep = (app.activity.application as MacrosApp).dependencias
        val hoje = LocalDate.now()
        runBlocking {
            dep.perfil.salvar(Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, 27.0, objetivo = Objetivo.PERDER, pesoDesejadoKg = 78.0))
            val balanca = listOf(0.0, 0.4, -0.3, 0.2, -0.2, 0.3, 0.0, -0.3, 0.1)
            for (i in 0..8) {
                val dia = hoje.minusDays(7L * (8 - i))
                dep.perfil.pesar(dia, 89.0 - i * 0.55 + balanca[i])
                dep.perfil.medir(dia, mapOf(ParteCorpo.CINTURA to 97.0 - i, ParteCorpo.PESCOCO to 39.0))
            }
            val comida = Alimento("meu:1", "Comida", Alimento.GRUPO_USUARIO, Nutrientes(1550.0, 140.0, 130.0, 50.0), medidas = listOf(Medida("dia", 100.0)))
            for (i in 1L..25L) dep.diario.adicionar(hoje.minusDays(i), 1, listOf(ItemComida.de(comida, Porcao(1.0, comida.medidas.first()))))
        }
        esperar("25 dias registrando"); esperar("Atualizar sua gordura corporal?"); app.onNode(hasText("Atualizar sua", substring = true)).performScrollTo(); foto("30-gordura")
        app.onAllNodesWithText("Progresso").onFirst().performClick(); esperar("No seu ritmo"); foto("31-previsao")
        tocar("Gordura e massa magra"); esperar("de cintura"); foto("32-composicao")
        tocar("Hoje"); app.onNode(hasText("Usar ", substring = true)).performScrollTo().performClick()
        app.waitUntilDoesNotExist(hasText("Atualizar sua gordura corporal?"), 5_000)
    }

    /** As preferencias vivem no processo inteiro; sem limpar, o tema de um teste vaza para o proximo. */
    @After fun limpar() = runBlocking<Unit> { app.activity.armazemPreferencias.edit { it.clear() } }

    @Test fun `do cadastro ao primeiro dia registrado`() {
        esperar("Qual é o seu objetivo?"); tocar("Perder"); foto("01-inicio")
        tocar("Continuar"); tocar("Masculino")
        digitar("Nascimento", "01051990"); digitar("Altura", "178"); digitar("Peso atual", "80,4"); foto("02-dados")
        tocar("Continuar"); app.onNodeWithContentDescription("Cerca de 22% de gordura").performClick(); foto("03-gordura")
        tocar("Continuar"); tocar("Caminho um pouco"); foto("04-rotina")
        tocar("Continuar"); esperar("Peso desejado e ritmo"); foto("04b-peso-desejado")
        rolarETocar("Usar a sugestão: 75 kg"); esperar("Seguindo a meta à risca"); foto("04c-peso-escolhido")
        rolarETocar("Rápido"); app.onNode(hasText("para perder cerca de", substring = true)).performScrollTo(); foto("04d-rapido"); rolarETocar("Leve"); rolarETocar("Moderado")
        tocar("Continuar"); esperar("Sua meta por dia"); foto("05-meta"); tocar("Começar")

        esperar("Refeições"); foto("06-hoje-vazio")
        app.onNodeWithContentDescription("Registrar comida").performClick()
        buscar("2 ovos"); esperar("Ovo, cozido"); foto("07-busca"); tocar("Ovo, cozido")
        app.waitUntilAtLeastOneExists(hasContentDescription("Quantidade")); foto("08-porcao")
        buscar("150 g de arroz"); tocar("Arroz branco, cozido"); esperar("No prato, 2 itens"); esperar("escumadeira"); foto("09-prato")
        rolarETocar("Salvar como prato favorito"); digitar("Nome do prato", "Ovo com arroz"); foto("10-favorito"); tocar("Salvar prato")
        app.waitUntilDoesNotExist(hasText("Nome do prato"), 5_000)
        tocar("Almoço"); tocar("Salvar"); app.waitUntilDoesNotExist(hasText("Registrar comida"), 5_000)

        // Texto exato: "338 kcal" tambem aparece no prato favorito, antes de o almoco atualizar.
        app.waitUntilAtLeastOneExists(hasText("338 kcal"), 15_000); rolarETocar("Almoço"); foto("11-hoje"); esperar("2 unidades, 100 g")
        rolarETocar("Ideias para o que ainda cabe"); foto("12-hoje-fim")

        rolarETocar("Bebi um copo de 250 ml"); esperar("meta de 2 litros"); esperar("250 ml")
        rolarETocar("Copo, meta e lembrete"); app.onNodeWithContentDescription("Lembrete de água").performScrollTo().performClick(); foto("12a-copo"); rolarETocar("Salvar"); app.waitUntilDoesNotExist(hasText("Tamanho do copo"), 5_000)
        app.onNodeWithText("Fibras e sódio").performScrollTo(); foto("12d-fibras")

        rolarETocar("Registrar treino"); rolarETocar("Corrida"); digitar("Minutos", "30"); foto("12b-treino"); rolarETocar("Salvar treino")
        esperar("= saldo de"); rolarETocar("Corrida"); esperar("Descontar do dia"); foto("12c-treino-aberto")
        rolarETocar("Fechar"); app.waitUntilDoesNotExist(hasText("Descontar do dia"), 5_000)

        tocar("Progresso"); esperar("Seguindo a meta"); foto("13-progresso")
        tocar("Registrar"); esperar("Registrar hoje"); foto("14-registrar")
        rolarETocar("Lembrete de peso e medidas"); esperar("Próximo aviso"); foto("14e-lembrete"); tocar("Quinzenal"); foto("14f-quinzenal"); app.onAllNodesWithText("Salvar").onLast().performScrollTo().performClick()
        esperar("A cada duas semanas"); digitar("Cintura", "88,5"); digitar("Pescoço", "38"); rolarETocar("Medir outras partes"); digitar("Braço", "33"); foto("14c-medir"); rolarETocar("Salvar")
        app.waitUntilDoesNotExist(hasText("Registrar hoje"), 5_000); esperar("Cintura: 88,5 cm")
        tocar("Gordura e massa magra"); esperar("de gordura e"); foto("14h-composicao")
        rolarETocar("Medidas"); esperar("Últimas medidas"); foto("14g-medidas"); rolarETocar("Cintura"); esperar("aparece a curva"); foto("14d-historico"); rolarETocar("Fechar")
        app.waitUntilDoesNotExist(hasText("aparece a curva", substring = true), 5_000); app.onNodeWithContentDescription("Voltar").performClick()
        rolarETocar("Semana"); esperar("Meta da semana"); foto("14a-semana"); app.onNodeWithText("Macros").performScrollTo(); foto("14b-macros"); app.onNodeWithContentDescription("Voltar").performScrollTo().performClick()
        tocar("Alimentos"); esperar("Ovo com arroz"); foto("15-alimentos")
        rolarETocar("Cadastrar alimento"); digitar("Nome", "Granola da feira"); digitar("Calorias", "420"); digitar("Proteína", "10"); foto("16-novo-alimento")
        rolarETocar("Salvar"); esperar("Granola da feira")

        rolarETocar("Criar receita"); esperar("Nova receita"); buscar("300 g de arroz"); tocar("Arroz branco, cozido"); tocar("Continuar")
        digitar("Nome da receita", "Arroz de forno"); digitar("Rende quantas", "4"); esperar("Cada porção: 75 g"); foto("16b-receita"); rolarETocar("Salvar receita")
        esperar("por porção, rende 4")

        app.onNodeWithContentDescription("Registrar comida").performClick(); esperar("Código"); foto("16c-registrar")
        buscar("arroz de forno"); tocar("Arroz de forno"); esperar("1 porção, 75 g")
        app.onNodeWithContentDescription("Registrar por foto").performClick(); esperar("Conectar uma IA"); foto("16d-sem-ia"); rolarETocar("Conectar uma IA")
        esperar("Chave do Gemini"); foto("16e-ia")
        rolarETocar("Reserva"); esperar("Nenhuma"); rolarETocar("DeepSeek"); esperar("Chave do DeepSeek"); foto("16f-ia-reserva"); app.onNodeWithText("O que é enviado").performScrollTo(); foto("16g-ia-fim")
        app.onNodeWithContentDescription("Voltar").performScrollTo().performClick()
        esperar("No prato, 1 item"); app.onNodeWithContentDescription("Voltar").performClick(); tocar("Sair")

        tocar("Perfil"); esperar("Sua meta"); foto("17-perfil")
        rolarETocar("Leve"); esperar("200 g por semana"); foto("17f-ritmo"); rolarETocar("Moderado")
        app.onNodeWithText("Peso desejado").performScrollTo(); foto("17e-peso")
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
        rolarETocar("Exportar registros"); foto("22b-exportar"); tocar("Planilha (CSV)"); esperar("Uma planilha por dia")
        rolarETocar("Fechar"); app.waitUntilDoesNotExist(hasText("Uma planilha por dia", substring = true), 5_000)
        rolarETocar("Contar um problema"); digitar("O que aconteceu", "O botão não abre"); foto("22-problema"); rolarETocar("Fechar")
        app.waitUntilDoesNotExist(hasText("O que aconteceu", substring = true), 5_000)
        rolarETocar("Refeições e lembretes"); esperar("Suas refeições"); app.onNodeWithContentDescription("Lembrete de água").performScrollTo().assertIsOn(); foto("19a-lembretes"); app.onNodeWithText("Jantar").performScrollTo(); tocar("Jantar"); foto("19-refeicao")
        app.onNodeWithText("Editar refeição").assertExists()
    }
}

/** O mesmo caminho em celular pequeno, modo escuro e letra grande, onde os textos costumam estourar. */
@Config(qualifiers = "pt-rBR-w320dp-h640dp-night-xhdpi")
class FluxoTelaPequenaTest : FluxoTest() {
    override val pastaDasFotos = "pequena-escura"

    init { RuntimeEnvironment.setFontScale(1.3f) }
}
