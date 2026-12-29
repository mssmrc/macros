package io.github.mssmrc.macros.nucleo.alimento

/**
 * O que o usuario digitou, separado em quantidade, unidade e alimento.
 * [unidade] vem normalizada ("colher de sopa", "g", "ml") ou nula.
 */
data class TextoLido(val quantidade: Double?, val unidade: String?, val alimento: String)

/** Entende "2 ovos", "150 g de arroz", "meia xícara de leite", "3 colheres de feijão", "arroz 150g". */
object LeitorQuantidade {
    private class Unidade(val nome: String, val padrao: String, val fator: Double = 1.0)

    /** "xícara de chá verde" e a bebida; "xícara de chá de arroz" e a medida. */
    private const val BEBIDA_CHA = "(?:verde|preto|mate|de (?:erva|camomila|hortela|boldo|hibisco|gengibre))"

    /** Para aceitar uma palavra nova de unidade, inclua aqui. O padrao casa com o texto sem acento. */
    private val unidades = listOf(
        Unidade("g", "kg|quilos?", 1000.0),
        Unidade("g", "g|gr|gramas?"),
        Unidade("ml", "l|litros?", 1000.0),
        Unidade("ml", "ml|mls|mililitros?"),
        Unidade("colher de chá", "colher(?:es)?(?: de | )cha(?! $BEBIDA_CHA)"),
        Unidade("colher de sopa", "colher(?:es)?(?: de sopa| cheias?)?"),
        Unidade("xícara", "xicaras?(?: de cha(?! $BEBIDA_CHA))?"),
    ) + listOf(
        "concha", "copo", "fatia", "filé", "bife", "pedaço", "escumadeira", "pote", "lata", "garrafa",
        "folha", "taça", "dose", "scoop", "pegador", "quadradinho", "pacote", "tablete", "ramo",
        "punhado", "bola", "caixinha", "posta", "unidade", "prato",
    ).map { Unidade(it, Texto.normalizar(it) + "(?:s|es)?") } + Unidade("pires", "pires")

    private val numerosPorExtenso = mapOf(
        "um" to 1.0, "uma" to 1.0, "dois" to 2.0, "duas" to 2.0, "tres" to 3.0, "quatro" to 4.0,
        "cinco" to 5.0, "seis" to 6.0, "sete" to 7.0, "oito" to 8.0, "nove" to 9.0, "dez" to 10.0,
        "meio" to 0.5, "meia" to 0.5,
    )

    private const val NUMERO = """\d+\s*/\s*\d+|\d+(?:[.,]\d+)?"""
    private val grupoUnidade = unidades.joinToString("|") { "(?:${it.padrao})" }
    private val extenso = numerosPorExtenso.keys.joinToString("|")

    private val noInicio = Regex(
        """^($NUMERO|(?:$extenso)\b)(\s+e\s+mei[oa]\b)?\s*(?:($grupoUnidade)(?![a-z]))?(\s+e\s+mei[oa]\b)?\s*(?:d[eoa]s?\s+)?(.*)$""",
    )
    private val noFim = Regex("""^(.+?)[\s,]+($NUMERO)\s*($grupoUnidade)$""")

    fun ler(texto: String): TextoLido {
        val t = Texto.normalizar(texto).replace(Regex("\\s+"), " ")
        noFim.find(t)?.let { m ->
            val (alimento, numero, unidade) = m.destructured
            return montar(valor(numero), unidade, alimento)
        }
        noInicio.find(t)?.let { m ->
            val (numero, meio1, unidade, meio2, alimento) = m.destructured
            if (alimento.isNotBlank()) {
                val meio = if (meio1.isNotBlank() || meio2.isNotBlank()) 0.5 else 0.0
                return montar(valor(numero) + meio, unidade, alimento)
            }
        }
        return TextoLido(null, null, t)
    }

    private fun montar(quantidade: Double, unidade: String, alimento: String): TextoLido {
        val u = unidades.firstOrNull { unidade.isNotEmpty() && Regex(it.padrao).matches(unidade) }
        return TextoLido(quantidade * (u?.fator ?: 1.0), u?.nome, alimento.trim())
    }

    private fun valor(s: String): Double {
        numerosPorExtenso[s]?.let { return it }
        val partes = s.split('/').map { it.trim().replace(',', '.').toDouble() }
        return if (partes.size == 2 && partes[1] != 0.0) partes[0] / partes[1] else partes[0]
    }
}
