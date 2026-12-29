package io.github.mssmrc.macros.nucleo.alimento

import kotlinx.serialization.Serializable

/** Quanto foi comido: 3 x "colher de sopa". */
@Serializable
data class Porcao(val quantidade: Double, val medida: Medida) {
    val gramas get() = quantidade * medida.gramas
}

/** Decide a porcao que aparece quando o usuario toca em um alimento. */
object SugestaoPorcao {
    /** Medidas que valem para qualquer liquido, mesmo que o catalogo nao traga. */
    private val volumes = listOf(
        Medida("colher de chá", 5.0), Medida("colher de sopa", 15.0), Medida("dose", 50.0),
        Medida("xícara", 200.0), Medida("copo", 200.0), Medida("lata", 350.0), Medida("garrafa", 500.0),
        Medida("litro", 1000.0),
    )

    /** Acima disso, um numero sem unidade e lido como gramas ou ml ("150 arroz"). */
    private const val LIMITE_CONTAGEM = 20.0

    fun sugerir(alimento: Alimento, lido: TextoLido?, ultima: Porcao? = null): Porcao {
        val quantidade = lido?.quantidade ?: return ultima ?: inicial(alimento)
        val unidade = lido.unidade
        val medida = if (unidade != null) comUnidade(alimento, unidade) else semUnidade(alimento, quantidade)
        return Porcao(quantidade, medida)
    }

    private fun comUnidade(alimento: Alimento, unidade: String): Medida = when (unidade) {
        "g", "ml" -> alimento.medidaBase
        else -> alimento.medidas.firstOrNull { it.nome == unidade }
            ?: volumes.takeIf { alimento.liquido }?.firstOrNull { it.nome == unidade }
            ?: alimento.todasMedidas.first()
    }

    private fun semUnidade(alimento: Alimento, quantidade: Double): Medida {
        val unidade = alimento.medidas.firstOrNull { it.nome == "unidade" }
        val contaPequenos = unidade != null && unidade.gramas <= 10
        return when {
            quantidade >= LIMITE_CONTAGEM && !contaPequenos -> alimento.medidaBase
            else -> unidade ?: alimento.todasMedidas.first()
        }
    }

    /** Sem quantidade digitada e sem uso anterior. */
    private fun inicial(alimento: Alimento): Porcao {
        val medida = alimento.medidas.firstOrNull() ?: return Porcao(100.0, alimento.medidaBase)
        val quantidade = when (medida.nome) {
            // Arroz, legumes e pratos prontos costumam ser servidos com varias colheres.
            "colher de sopa" -> if (medida.gramas >= 20 && alimento.porCem.kcal < 250) 4.0 else 1.0
            "folha", "fatia" -> if (medida.gramas <= 15) 3.0 else 1.0
            "unidade" -> if (medida.gramas <= 10) 5.0 else 1.0
            "quadradinho" -> 4.0
            else -> 1.0
        }
        return Porcao(quantidade, medida)
    }
}
