package io.github.mssmrc.macros.nucleo.alimento

import kotlin.math.ln
import kotlin.math.min

/**
 * Busca por digitacao, sem internet. Ignora acento, plural e ordem das palavras.
 *
 * Primeiro tenta achar todas as palavras. Se nada aparecer, aceita um erro de digitacao
 * e, por ultimo, mostra o que casar com a maior parte das palavras.
 */
class BuscaAlimentos(alimentos: List<Alimento>) {
    private class Entrada(val alimento: Alimento) {
        val nome = Texto.palavras(alimento.nome).map(Texto::singular)
        val apelidos = Texto.palavras(alimento.apelidos).map(Texto::singular)
        val cru = nome.any { it == "cru" || it == "crua" }
    }

    private val entradas = alimentos.map(::Entrada)

    /** [usos]: quantas vezes cada alimento (id) ja foi registrado. Os mais usados sobem. */
    fun buscar(consulta: String, usos: Map<String, Int> = emptyMap(), limite: Int = 30): List<Alimento> {
        val palavras = Texto.palavras(consulta).filter { it !in IGNORADAS }.map(Texto::singular)
        if (palavras.isEmpty()) return emptyList()

        val exata = classificar(palavras, usos, palavras.size, ::prefixo)
        val achados = exata.ifEmpty { classificar(palavras, usos, palavras.size, ::parecida) }
            .ifEmpty { classificar(palavras, usos, (palavras.size + 1) / 2, ::parecida) }
        return achados.take(limite)
    }

    private fun classificar(
        palavras: List<String>,
        usos: Map<String, Int>,
        minimo: Int,
        casa: (String, String) -> Boolean,
    ): List<Alimento> = entradas.mapNotNull { e ->
        var pontos = 0.0
        var achadas = 0
        for (p in palavras) {
            val posicao = e.nome.indexOfFirst { casa(it, p) }
            when {
                posicao >= 0 -> {
                    achadas++
                    pontos += posicao.coerceAtMost(3) * 0.6
                    if (e.nome[posicao] != p) pontos += 0.4
                }
                p in e.apelidos -> { achadas++; pontos += 1.0 }
                e.apelidos.any { casa(it, p) } -> { achadas++; pontos += 2.0 }
                else -> pontos += 4.0
            }
        }
        if (achadas < minimo) return@mapNotNull null
        pontos -= e.alimento.comum * 1.5
        if (e.alimento.ehDoUsuario) pontos -= 1.5
        if (e.cru && "cru" !in palavras && "crua" !in palavras) pontos += 1.0
        pontos -= min(2.5, ln(1.0 + (usos[e.alimento.id] ?: 0)))
        pontos += e.nome.size * 0.1
        e.alimento to pontos
    }.sortedBy { it.second }.map { it.first }

    private fun prefixo(palavra: String, digitada: String) = palavra.startsWith(digitada)

    /** Aceita uma letra trocada, faltando ou sobrando em palavras com 4 letras ou mais. */
    private fun parecida(palavra: String, digitada: String): Boolean {
        if (palavra.startsWith(digitada)) return true
        if (digitada.length < 4 || palavra.length < digitada.length - 1) return false
        return (digitada.length - 1..digitada.length + 1).any { n ->
            n <= palavra.length && distanciaAteUm(palavra.substring(0, n), digitada)
        }
    }

    private fun distanciaAteUm(a: String, b: String): Boolean {
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        val restoA = a.substring(i)
        val restoB = b.substring(i)
        return when {
            restoA.isEmpty() || restoB.isEmpty() -> restoA.length + restoB.length <= 1
            else -> restoA.drop(1) == restoB.drop(1) || restoA.drop(1) == restoB || restoA == restoB.drop(1)
        }
    }

    private companion object {
        val IGNORADAS = setOf("de", "da", "do", "das", "dos", "e", "a", "o", "ao", "com", "no", "na", "em", "um", "uma")
    }
}
