package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.alimento.*
import org.junit.Assert.assertEquals
import org.junit.Test

class QuantidadeTest {
    private val alimentos = Catalogo.carregar()
    private val busca = BuscaAlimentos(alimentos)

    @Test fun `le quantidade, unidade e alimento`() {
        val casos = mapOf(
            "2 ovos" to TextoLido(2.0, null, "ovos"),
            "150 g de arroz" to TextoLido(150.0, "g", "arroz"),
            "150g arroz" to TextoLido(150.0, "g", "arroz"),
            "arroz 150g" to TextoLido(150.0, "g", "arroz"),
            "0,5 kg de patinho" to TextoLido(500.0, "g", "patinho"),
            "1 litro de leite" to TextoLido(1000.0, "ml", "leite"),
            "3 colheres de feijão" to TextoLido(3.0, "colher de sopa", "feijao"),
            "3 colheres de sopa de feijão" to TextoLido(3.0, "colher de sopa", "feijao"),
            "1 colher de chá de azeite" to TextoLido(1.0, "colher de chá", "azeite"),
            "2 xícaras de chá verde" to TextoLido(2.0, "xícara", "cha verde"),
            "meia xícara de leite" to TextoLido(0.5, "xícara", "leite"),
            "1 e meia xícara de leite" to TextoLido(1.5, "xícara", "leite"),
            "1 xícara e meia de leite" to TextoLido(1.5, "xícara", "leite"),
            "1/2 mamão" to TextoLido(0.5, null, "mamao"),
            "uma banana" to TextoLido(1.0, null, "banana"),
            "dois pães de queijo" to TextoLido(2.0, null, "paes de queijo"),
            "2 filés de frango" to TextoLido(2.0, "filé", "frango"),
            "1 lata de atum" to TextoLido(1.0, "lata", "atum"),
            "umbu" to TextoLido(null, null, "umbu"),
            "gelatina" to TextoLido(null, null, "gelatina"),
            "arroz tipo 2" to TextoLido(null, null, "arroz tipo 2"),
            "2 goiabas" to TextoLido(2.0, null, "goiabas"),
            "3 laranjas" to TextoLido(3.0, null, "laranjas"),
            "2" to TextoLido(null, null, "2"),
        )
        casos.forEach { (texto, esperado) -> assertEquals(texto, esperado, LeitorQuantidade.ler(texto)) }
    }

    private fun porcao(texto: String): String {
        val lido = LeitorQuantidade.ler(texto)
        val a = busca.buscar(lido.alimento).first()
        val p = SugestaoPorcao.sugerir(a, lido)
        return "${Texto.numero(p.quantidade)} ${Texto.pluralMedida(p.medida.nome, p.quantidade)} = ${Texto.numero(p.gramas)}"
    }

    @Test fun `escolhe a medida certa para o alimento`() {
        val casos = mapOf(
            "2 ovos" to "2 unidades = 100", "150 arroz" to "150 g = 150", "3 colheres de feijão" to "3 colheres de sopa = 75",
            "300 ml de leite" to "300 ml = 300", "1 lata de cerveja" to "1 lata = 350", "30 uvas" to "30 unidades = 240",
            "2 pão de forma" to "2 fatias = 50", "1 garrafa de leite" to "1 garrafa = 500", "arroz" to "4 colheres de sopa = 100",
            "azeite" to "1 colher de sopa = 8", "1/2 abacate" to "0,5 unidade = 200", "banana" to "1 unidade = 75",
        )
        casos.forEach { (texto, esperado) -> assertEquals(texto, esperado, porcao(texto)) }
    }

    @Test fun `lembra a ultima porcao, mas a quantidade digitada vence`() {
        val arroz = alimentos.first { it.nome == "Arroz branco, cozido" }
        val ultima = Porcao(130.0, Medida.GRAMA)
        assertEquals(ultima, SugestaoPorcao.sugerir(arroz, LeitorQuantidade.ler("arroz"), ultima))
        assertEquals(50.0, SugestaoPorcao.sugerir(arroz, LeitorQuantidade.ler("2 colheres de arroz"), ultima).gramas, 0.0)
    }

    @Test fun `plural das medidas`() {
        assertEquals("colheres de sopa", Texto.pluralMedida("colher de sopa", 2.0))
        assertEquals("pires", Texto.pluralMedida("pires", 2.0))
        assertEquals("filés", Texto.pluralMedida("filé", 3.0))
        assertEquals("unidade", Texto.pluralMedida("unidade", 0.5))
        assertEquals("1,5", Texto.numero(1.5))
        assertEquals("200", Texto.numero(200.0))
        assertEquals("0", Texto.numero(-0.01))
    }
}
