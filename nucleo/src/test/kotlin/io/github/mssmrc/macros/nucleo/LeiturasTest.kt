package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.alimento.Catalogo
import io.github.mssmrc.macros.nucleo.alimento.CodigoBarras
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.alimento.ProdutoOpenFoodFacts
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.ia.ComidaPorIA
import io.github.mssmrc.macros.nucleo.ia.RespostaIAInvalida
import io.github.mssmrc.macros.nucleo.ia.RotuloPorIA
import io.github.mssmrc.macros.nucleo.receita.Receita
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Respostas de fora (IA e base de produtos) e receitas. */
class LeiturasTest {
    private val catalogo = Catalogo.carregar()
    private fun numero(id: String) = catalogo.indexOfFirst { it.id == id } + 1
    private val ovo = catalogo.first { it.nome.startsWith("Ovo, cozido") }

    @Test fun `comida da IA usa os valores da tabela do app`() {
        val itens = ComidaPorIA.ler(
            """Aqui está: ```json
            {"itens":[{"numero":${numero(ovo.id)},"nome":"ovos","gramas":100},{"numero":${numero("taco:1")},"nome":"arroz","gramas":"152.6","kcal":9999},
            {"numero":null,"nome":"Pão de queijo recheado","gramas":80,"kcal":300,"proteina":7,"carbo":33,"gordura":15},
            {"numero":99999,"nome":"Sem valores","gramas":50},{"numero":null,"nome":"Absurdo","gramas":50,"kcal":5000},{"numero":1,"gramas":-3}]}
            ```""", catalogo,
        )
        assertEquals(listOf(ovo.id, "taco:1", "ia:pao de queijo recheado"), itens.map { it.alimentoId })
        assertEquals("unidade", itens[0].porcao.medida.nome)
        assertEquals(2.0, itens[0].porcao.quantidade, 0.0)
        assertEquals(Porcao(153.0, Medida.GRAMA), itens[1].porcao)
        assertEquals(124.0, itens[1].porCem.kcal, 0.0)
        assertEquals(listOf(false, false, true), itens.map(ComidaPorIA::estimado))
        assertTrue(ComidaPorIA.ler("""{"itens":[]}""", catalogo).isEmpty())
        for (ruim in listOf("", "não sei", "{\"itens\":[{]}")) assertThrows(RespostaIAInvalida::class.java) { ComidaPorIA.ler(ruim, catalogo) }
    }

    @Test fun `pedido leva a tabela e as observacoes`() {
        val p = ComidaPorIA.pedido(catalogo, "sem óleo", temFoto = true)
        assertTrue("\n1 ${catalogo[0].nome}\n" in p.instrucoes)
        assertTrue("sem óleo" in p.pedido)
    }

    @Test fun `rotulo vira alimento para conferir`() {
        val a = RotuloPorIA.ler("""{"legivel":true,"nome":"Aveia X","kcal":379,"proteina":13.9,"carbo":66.6,"gordura":8.5,"fibra":9.1,"sodio":5,"medida":"colher de sopa","medidaGramas":15}""")!!
        assertEquals(379.0, a.porCem.kcal, 0.0); assertEquals(5.0, a.porCem.sodio, 0.0); assertEquals(listOf(Medida("colher de sopa", 15.0)), a.medidas)
        assertNull(RotuloPorIA.ler("""{"legivel":false}"""))
        assertNull(RotuloPorIA.ler("""{"kcal":379,"proteina":80,"carbo":66}"""))
    }

    @Test fun `codigo de barras confere o digito`() {
        assertEquals("7891000100103", CodigoBarras.ler("7891000100103"))
        assertEquals("0036000291452", CodigoBarras.ler("036000291452"))
        assertEquals("96385074", CodigoBarras.ler("9638 5074"))
        assertNull(CodigoBarras.ler("7891000100104"))
        assertNull(CodigoBarras.ler("https://x"))
    }

    @Test fun `produto da open food facts`() {
        val p = ProdutoOpenFoodFacts.ler("7891000100103", """{"code":"7891000100103","status":1,"product":{"product_name":"Leite Condensado","brands":"Moça, Nestlé","quantity":"395 g","serving_quantity":"20",
            "nutriments":{"energy-kcal_100g":325,"proteins_100g":7.5,"carbohydrates_100g":"55","fat_100g":8.3,"sodium_100g":0.1}}}""")!!
        assertEquals("Leite Condensado, Moça", p.alimento.nome)
        assertEquals(100.0, p.alimento.porCem.sodio, 0.001)
        assertEquals(listOf(Medida("porção", 20.0)), p.alimento.medidas)
        assertFalse(p.alimento.liquido); assertTrue(p.temNutrientes)
        val semTabela = ProdutoOpenFoodFacts.ler("1", """{"product":{"product_name":"Suco","quantity":"1 L","nutriments":{}}}""")!!
        assertFalse(semTabela.temNutrientes); assertTrue(semTabela.alimento.liquido)
        val soKj = ProdutoOpenFoodFacts.ler("1", """{"product":{"product_name":"Suco","nutriments":{"energy_100g":418.4}}}""")!!
        assertEquals(100.0, soKj.alimento.porCem.kcal, 0.01)
        assertNull(ProdutoOpenFoodFacts.ler("1", """{"status":0,"status_verbose":"product not found"}"""))
        assertNull(ProdutoOpenFoodFacts.ler("1", "<html>"))
    }

    @Test fun `receita vira alimento por porcao`() {
        val r = Receita(4, "Omelete", listOf(ItemComida.de(ovo, Porcao(200.0, Medida.GRAMA))), porcoes = 2.0, pesoPronto = 160.0)
        val a = r.paraAlimento()
        assertEquals("receita:4", a.id)
        assertEquals(Medida("porção", 80.0), a.medidas.single())
        // Uma porcao tem metade dos ingredientes, mesmo que a agua tenha evaporado.
        assertEquals(ovo.porCem.kcal, ItemComida.de(a, Porcao(1.0, a.medidas.single())).nutrientes.kcal, 0.01)
        assertEquals(ovo.porCem.kcal, r.porPorcao.kcal, 0.01)
    }

    @Test fun `catalogo tem sodio`() = assertTrue(catalogo.first { it.nome.startsWith("Pão francês") }.porCem.sodio > 600)
}
