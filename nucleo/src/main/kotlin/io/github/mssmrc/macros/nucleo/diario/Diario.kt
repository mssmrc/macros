package io.github.mssmrc.macros.nucleo.diario

import io.github.mssmrc.macros.nucleo.DataIso
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.alimento.somar
import io.github.mssmrc.macros.nucleo.perfil.Metas
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * Alimento com a quantidade escolhida. Guarda uma copia dos valores por 100 g, para que
 * corrigir um alimento depois nao mude o que ja foi registrado.
 */
@Serializable
data class ItemComida(
    val alimentoId: String,
    val nome: String,
    val porCem: Nutrientes,
    val liquido: Boolean,
    val porcao: Porcao,
) {
    val nutrientes get() = porCem * (porcao.gramas / 100)

    companion object {
        fun de(alimento: Alimento, porcao: Porcao) =
            ItemComida(alimento.id, alimento.nome, alimento.porCem, alimento.liquido, porcao)
    }
}

/** Refeicao da rotina ("Almoço"). Vale para todos os dias; apagar uma refeicao com historico so a arquiva. */
@Serializable
data class Refeicao(
    val id: Long,
    val nome: String,
    /** "HH:mm", usado na ordem e nos lembretes. */
    val horario: String,
    val lembrete: Boolean = false,
    val arquivada: Boolean = false,
)

@Serializable
data class Registro(
    val id: Long,
    @Serializable(with = DataIso::class) val data: LocalDate,
    val refeicaoId: Long,
    val item: ItemComida,
)

@Serializable
data class PratoFavorito(val id: Long, val nome: String, val itens: List<ItemComida>) {
    val nutrientes get() = itens.map { it.nutrientes }.somar()
}

object RegrasRefeicao {
    const val MINIMO = 3

    val PADRAO = listOf(
        Refeicao(1, "Café da manhã", "07:30"),
        Refeicao(2, "Almoço", "12:30"),
        Refeicao(3, "Jantar", "19:30"),
    )

    fun podeRemover(refeicoes: List<Refeicao>) = refeicoes.count { !it.arquivada } > MINIMO

    /** Refeicoes ativas e as arquivadas que ainda tem comida registrada no dia. */
    fun doDia(refeicoes: List<Refeicao>, registros: List<Registro>): List<Refeicao> {
        val comComida = registros.mapTo(HashSet()) { it.refeicaoId }
        return refeicoes.filter { !it.arquivada || it.id in comComida }.sortedBy { it.horario }
    }
}

/** "Quanto ainda cabe hoje". Valores negativos significam que passou da meta. */
data class Restante(val kcal: Double, val proteina: Double, val carbo: Double, val gordura: Double) {
    companion object {
        fun de(metas: Metas, consumido: Nutrientes) = Restante(
            metas.kcal - consumido.kcal,
            metas.proteina - consumido.proteina,
            metas.carbo - consumido.carbo,
            metas.gordura - consumido.gordura,
        )
    }
}
