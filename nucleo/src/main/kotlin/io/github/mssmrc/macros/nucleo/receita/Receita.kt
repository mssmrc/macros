package io.github.mssmrc.macros.nucleo.receita

import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.somar
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import kotlinx.serialization.Serializable

/**
 * Comida feita em casa: a soma dos ingredientes, dividida em porcoes.
 * Na busca e nos registros ela e um alimento como outro qualquer, criado por [paraAlimento].
 */
@Serializable
data class Receita(
    val id: Long,
    val nome: String,
    val itens: List<ItemComida>,
    /** Em quantas porcoes a receita e dividida. */
    val porcoes: Double,
    /** Peso depois de pronta. Nulo usa a soma dos ingredientes, sem contar a agua que evaporou. */
    val pesoPronto: Double? = null,
) {
    val total get() = itens.map { it.nutrientes }.somar()
    val peso get() = pesoPronto ?: itens.sumOf { it.porcao.gramas }
    val porPorcao get() = total * (1 / porcoes)

    fun paraAlimento() = Alimento(
        id = PREFIXO + id, nome = nome, grupo = GRUPO, porCem = total * (100 / peso),
        medidas = listOf(Medida("porção", peso / porcoes)), fonte = "Sua receita",
    )

    companion object {
        const val PREFIXO = "receita:"
        const val GRUPO = "Minhas receitas"
    }
}
