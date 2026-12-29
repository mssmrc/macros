package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.alimento.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuscaTest {
    private val alimentos = Catalogo.carregar()
    private val busca = BuscaAlimentos(alimentos)

    private fun primeiro(texto: String) = busca.buscar(LeitorQuantidade.ler(texto).alimento).firstOrNull()?.nome

    @Test fun `o que se come no dia a dia aparece em primeiro`() {
        val casos = mapOf(
            "arroz" to "Arroz branco, cozido", "feijao" to "Feijão-carioca, cozido", "2 ovos" to "Ovo, cozido",
            "ovo frito" to "Ovo, frito", "pao" to "Pão francês", "peito de frango" to "Peito de frango sem pele, grelhado",
            "leite" to "Leite integral", "tilapia" to "Tilápia, assada", "pizza" to "Pizza de queijo",
            "whey" to "Whey protein, pó", "macarrao" to "Macarrão, cozido", "patinho moído" to "Patinho sem gordura, grelhado",
            "banana" to "Banana-prata", "carne moida" to "Acém moído, cozido", "agua" to "Água",
            "coca" to "Refrigerante de cola", "pasta de amendoim" to "Pasta de amendoim", "cerveja" to "Cerveja pilsen",
            "bolacha recheada" to "Biscoito recheado de chocolate", "batata doce" to "Batata-doce, cozida", "cafe" to "Café sem açúcar",
        )
        val errados = casos.mapNotNull { (q, esperado) -> primeiro(q).takeIf { it != esperado }?.let { "$q: veio $it, esperado $esperado" } }
        assertEquals(emptyList<String>(), errados)
    }

    @Test fun `acha enquanto digita, com plural, sem acento e fora de ordem`() {
        assertTrue(busca.buscar("fran").isNotEmpty())
        assertTrue(busca.buscar("paes").any { it.nome == "Pão francês" })
        assertTrue(busca.buscar("grelhado frango").first().nome.contains("frango"))
    }

    @Test fun `aceita erro de digitacao`() {
        assertEquals("Lasanha à bolonhesa", busca.buscar("lazanha").first().nome)
        assertTrue(busca.buscar("brocolis cosido").first().nome.startsWith("Brócolis"))
    }

    @Test fun `alimento mais usado sobe`() {
        val integral = alimentos.first { it.nome == "Arroz integral, cozido" }
        assertEquals(integral, busca.buscar("arroz", mapOf(integral.id to 8)).first())
    }

    @Test fun `texto vazio ou sem relacao nao mostra nada`() {
        assertTrue(busca.buscar("  ").isEmpty())
        assertTrue(busca.buscar("de").isEmpty())
        assertTrue(busca.buscar("xyzwk").isEmpty())
    }
}
