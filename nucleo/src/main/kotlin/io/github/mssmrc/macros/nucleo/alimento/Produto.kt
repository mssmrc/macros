package io.github.mssmrc.macros.nucleo.alimento

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** Codigo de barras de produto: EAN-13, EAN-8 ou UPC-A. */
object CodigoBarras {
    /** O codigo so com numeros, ou nulo se o digito verificador nao bater. */
    fun ler(texto: String): String? {
        val n = texto.filter { !it.isWhitespace() }
        if (n.length !in listOf(8, 12, 13) || !n.all { it in '0'..'9' }) return null
        val soma = n.dropLast(1).reversed().mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 3 else 1 }.sum()
        // UPC-A e o EAN-13 com um zero na frente.
        return if ((10 - soma % 10) % 10 == n.last() - '0') n.padStart(if (n.length == 12) 13 else n.length, '0') else null
    }

    /** Id do alimento salvo a partir do codigo, para a segunda leitura funcionar sem internet. */
    fun idDoAlimento(codigo: String) = "${Alimento.PREFIXO_USUARIO}ean-$codigo"
}

/** Limites que pegam erro de digitacao, de leitura ou da base de produtos. Valores por 100 g ou 100 ml. */
object ConferirNutrientes {
    fun possivel(n: Nutrientes) = listOf(n.kcal, n.proteina, n.carbo, n.gordura, n.fibra, n.sodio).all { it.isFinite() && it >= 0 } &&
        n.proteina + n.carbo + n.gordura <= 105 && n.kcal <= 950 && n.sodio <= 40_000
}

/** Resposta da Open Food Facts (licenca ODbL) para um codigo de barras. */
object ProdutoOpenFoodFacts {
    const val CAMPOS = "product_name,product_name_pt,brands,quantity,product_quantity_unit,serving_quantity,nutriments"

    private val json = Json { ignoreUnknownKeys = true }

    /** Nulo se o produto nao existe na base. Sem tabela nutricional, vem com zeros e [temNutrientes] falso. */
    fun ler(codigo: String, resposta: String): Produto? {
        val raiz = try { json.parseToJsonElement(resposta).jsonObject } catch (_: SerializationException) { return null } catch (_: IllegalArgumentException) { return null }
        val p = raiz["product"] as? JsonObject ?: return null
        val marca = p.texto("brands")?.substringBefore(',')?.trim().orEmpty()
        val nome = (p.texto("product_name_pt") ?: p.texto("product_name") ?: marca).ifBlank { return null }
        val n = p["nutriments"] as? JsonObject
        fun valor(campo: String) = n?.numero("${campo}_100g")
        val (proteina, carbo, gordura) = listOf("proteins", "carbohydrates", "fat").map(::valor)
        val kcal = valor("energy-kcal") ?: valor("energy")?.let { it / KJ_POR_KCAL }
            ?: if (proteina != null && carbo != null && gordura != null) Nutrientes.kcalDosMacros(proteina, carbo, gordura) else null
        // A base guarda o sodio em gramas.
        val lidos = Nutrientes(kcal ?: 0.0, proteina ?: 0.0, carbo ?: 0.0, gordura ?: 0.0, valor("fiber") ?: 0.0, sodio = (valor("sodium") ?: 0.0) * 1000)
        val bom = kcal != null && ConferirNutrientes.possivel(lidos)
        val liquido = p.texto("product_quantity_unit")?.lowercase() in listOf("ml", "l") || Regex("\\d\\s*(ml|l|litros?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(p.texto("quantity").orEmpty())
        val porcao = p.numero("serving_quantity")?.takeIf { it > 0 && it <= 2000 }
        return Produto(
            Alimento(
                id = CodigoBarras.idDoAlimento(codigo),
                nome = if (marca.isEmpty() || Texto.normalizar(nome).contains(Texto.normalizar(marca))) nome else "$nome, $marca",
                grupo = Alimento.GRUPO_USUARIO, porCem = if (bom) lidos else Nutrientes.ZERO, liquido = liquido,
                medidas = listOfNotNull(porcao?.let { Medida("porção", it) }), fonte = "Open Food Facts",
            ),
            temNutrientes = bom,
        )
    }

    class Produto(val alimento: Alimento, val temNutrientes: Boolean)

    private const val KJ_POR_KCAL = 4.184
    private fun JsonObject.texto(campo: String) = (this[campo] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    private fun JsonObject.numero(campo: String) = texto(campo)?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
}
