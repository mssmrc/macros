package io.github.mssmrc.macros.nucleo.ia

import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.ConferirNutrientes
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.roundToInt

/** O que vai para a IA: [instrucoes] fixas e o [pedido] da vez. */
class PedidoIA(val instrucoes: String, val pedido: String)

/** A IA respondeu algo que nao da para usar. */
class RespostaIAInvalida : Exception()

private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

/** Aceita a resposta com texto ou marcas de codigo em volta do JSON. */
private inline fun <reified T> lerJson(resposta: String): T {
    val inicio = resposta.indexOf('{')
    val fim = resposta.lastIndexOf('}')
    if (inicio < 0 || fim < inicio) throw RespostaIAInvalida()
    return try { json.decodeFromString<T>(resposta.substring(inicio, fim + 1)) } catch (_: SerializationException) { throw RespostaIAInvalida() } catch (_: IllegalArgumentException) { throw RespostaIAInvalida() }
}

/**
 * Comida por foto ou por texto. A IA so diz quais alimentos ve e quanto pesam; as calorias saem da
 * tabela do app. Os valores da IA so entram quando o alimento nao esta na tabela, e ficam marcados por [estimado].
 */
object ComidaPorIA {
    const val PREFIXO = "ia:"

    fun estimado(item: ItemComida) = item.alimentoId.startsWith(PREFIXO)

    fun pedido(alimentos: List<Alimento>, texto: String, temFoto: Boolean) = PedidoIA(
        instrucoes = """
            Você ajuda a registrar refeições no Brasil. Liste cada alimento ou bebida ${if (temFoto) "da foto" else "do texto"} e estime o peso da parte comestível, já pronta, em gramas (ou ml, se for líquido).
            Separe os componentes do prato: arroz, feijão e carne são três itens. Inclua óleo, molho ou açúcar só se aparecerem ou forem citados. Não invente itens.
            ${if (temFoto) "Use talheres, pratos e copos como escala. As observações da pessoa valem mais do que a foto." else "Sem quantidade no texto, use uma porção comum."}
            Para cada item, procure na TABELA o alimento mais parecido, com o mesmo preparo, e devolva o número dele. Só use null se nada na tabela servir.
            Com null, preencha os valores por 100 g: kcal, proteina, carbo, gordura e fibra em gramas, sodio em miligramas.
            Responda só com JSON, neste formato:
            {"itens":[{"numero":12,"nome":"Arroz branco","gramas":150,"liquido":false},{"numero":null,"nome":"Nome","gramas":80,"liquido":false,"kcal":250,"proteina":8,"carbo":30,"gordura":11,"fibra":2,"sodio":300}]}
            Sem comida, responda {"itens":[]}.

            TABELA
        """.trimIndent() + "\n" + alimentos.withIndex().joinToString("\n") { (i, a) -> "${i + 1} ${a.nome}" },
        pedido = when {
            !temFoto -> "O que a pessoa comeu: $texto"
            texto.isBlank() -> "Foto da refeição."
            else -> "Foto da refeição. Observações da pessoa: $texto"
        },
    )

    /** [alimentos] tem de ser a mesma lista do pedido. */
    fun ler(resposta: String, alimentos: List<Alimento>): List<ItemComida> = lerJson<Resposta>(resposta).itens.mapNotNull { i ->
        val gramas = i.gramas?.takeIf { it.isFinite() && it > 0 && it <= 5000 } ?: return@mapNotNull null
        i.numero?.let { alimentos.getOrNull(it - 1) }?.let { ItemComida.de(it, porcao(it, gramas)) } ?: desconhecido(i, gramas)
    }

    private fun desconhecido(i: Item, gramas: Double): ItemComida? {
        val nome = i.nome?.trim()?.take(60)?.takeIf { it.isNotEmpty() } ?: return null
        val macros = listOf(i.proteina, i.carbo, i.gordura).map { it ?: 0.0 }
        val kcal = i.kcal ?: Nutrientes.kcalDosMacros(macros[0], macros[1], macros[2])
        val porCem = Nutrientes(kcal, macros[0], macros[1], macros[2], i.fibra ?: 0.0, sodio = i.sodio ?: 0.0)
        if (i.kcal == null && macros.all { it == 0.0 } || !ConferirNutrientes.possivel(porCem)) return null
        return ItemComida(PREFIXO + Texto.normalizar(nome), nome, porCem, i.liquido, Porcao(gramas.roundToInt().toDouble(), if (i.liquido) Medida.MILILITRO else Medida.GRAMA))
    }

    /** "100 g de ovo" vira "2 unidades" quando a conta fecha; senao fica em g ou ml. */
    private fun porcao(a: Alimento, gramas: Double): Porcao {
        a.medidas.filter { it.nome in CONTAVEIS }.forEach { m ->
            val quantas = (gramas / m.gramas).roundToInt()
            if (quantas in 1..12 && abs(quantas * m.gramas - gramas) <= gramas * 0.1) return Porcao(quantas.toDouble(), m)
        }
        return Porcao(gramas.roundToInt().coerceAtLeast(1).toDouble(), a.medidaBase)
    }

    private val CONTAVEIS = setOf("unidade", "fatia", "lata", "copo", "porção", "filé", "bife")

    @Serializable private class Resposta(val itens: List<Item> = emptyList())
    @Serializable private class Item(
        val numero: Int? = null, val nome: String? = null, val gramas: Double? = null, val liquido: Boolean = false,
        val kcal: Double? = null, val proteina: Double? = null, val carbo: Double? = null, val gordura: Double? = null, val fibra: Double? = null, val sodio: Double? = null,
    )
}

/** Tabela nutricional da embalagem, para preencher o cadastro do alimento. A pessoa sempre confere antes de salvar. */
object RotuloPorIA {
    fun pedido() = PedidoIA(
        instrucoes = """
            Leia a tabela nutricional da embalagem na foto. Copie os números, sem estimar.
            Dê os valores por 100 g ou 100 ml. Se a tabela só trouxer a porção, converta.
            kcal, não kJ. proteina, carbo, gordura (gorduras totais) e fibra em gramas; sodio em miligramas.
            medida é a medida caseira do rótulo, no singular e sem número (ex.: fatia), e medidaGramas é quanto pesa 1 dela.
            Use null no que não aparecer. Responda só com JSON, neste formato:
            {"legivel":true,"nome":"Produto e marca","liquido":false,"kcal":379,"proteina":13.9,"carbo":66.6,"gordura":8.5,"fibra":9.1,"sodio":5,"medida":"colher de sopa","medidaGramas":15}
            Se não der para ler a tabela, responda {"legivel":false}.
        """.trimIndent(),
        pedido = "Foto do rótulo.",
    )

    /** Nulo se a foto nao mostra uma tabela legivel. */
    fun ler(resposta: String): Alimento? {
        val r = lerJson<Rotulo>(resposta)
        if (!r.legivel || r.kcal == null && r.proteina == null && r.carbo == null && r.gordura == null) return null
        val (p, c, g) = listOf(r.proteina, r.carbo, r.gordura).map { it ?: 0.0 }
        val porCem = Nutrientes(r.kcal ?: Nutrientes.kcalDosMacros(p, c, g), p, c, g, r.fibra ?: 0.0, sodio = r.sodio ?: 0.0)
        if (!ConferirNutrientes.possivel(porCem)) return null
        val medida = r.medida?.replace(Regex("[;=]"), " ")?.trim()?.take(30)?.takeIf { it.isNotEmpty() }
        val gramas = r.medidaGramas?.takeIf { it > 0 && it <= 2000 }
        return Alimento("", r.nome?.trim()?.take(80).orEmpty(), Alimento.GRUPO_USUARIO, porCem, r.liquido, if (medida != null && gramas != null) listOf(Medida(medida, gramas)) else emptyList())
    }

    @Serializable private class Rotulo(
        val legivel: Boolean = true, val nome: String? = null, val liquido: Boolean = false, val kcal: Double? = null, val proteina: Double? = null, val carbo: Double? = null,
        val gordura: Double? = null, val fibra: Double? = null, val sodio: Double? = null, val medida: String? = null, val medidaGramas: Double? = null,
    )
}
