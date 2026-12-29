package io.github.mssmrc.macros.nucleo.treino

import io.github.mssmrc.macros.nucleo.DataIso
import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.roundToInt

/** [met]: intensidade media, em multiplos do gasto em repouso. So e usado quando falta a caloria medida. */
enum class TipoTreino(val nome: String, val met: Double) {
    CAMINHADA("Caminhada", 3.5),
    CORRIDA("Corrida", 8.5),
    MUSCULACAO("Musculação", 4.0),
    BICICLETA("Bicicleta", 7.0),
    FUNCIONAL("Funcional ou HIIT", 7.0),
    NATACAO("Natação", 6.0),
    FUTEBOL("Futebol", 7.0),
    LUTA("Luta ou boxe", 8.0),
    DANCA("Dança", 5.5),
    ELIPTICO("Elíptico", 5.0),
    ESCADA("Escada", 8.0),
    REMO("Remo", 6.0),
    TRILHA("Trilha", 6.0),
    RAQUETE("Tênis ou raquete", 6.5),
    BASQUETE("Basquete", 6.5),
    VOLEI("Vôlei", 4.0),
    YOGA("Yoga ou pilates", 2.5),
    OUTRO("Outro treino", 4.0);

    companion object {
        fun porId(id: String) = entries.firstOrNull { it.name == id } ?: OUTRO
    }
}

/** Um treino digitado ou lido do relogio. */
@Serializable
data class Treino(
    val id: String,
    @Serializable(with = DataIso::class) val data: LocalDate,
    /** Momento do inicio, em milissegundos. */
    val inicio: Long,
    val tipo: String,
    val minutos: Int,
    /** Calorias gastas ALEM do repouso. Nulo quando ninguem mediu: o app estima pelo tipo e pelo tempo. */
    val kcal: Double? = null,
    /** Pacote do app que gravou o treino, ou [MANUAL]. */
    val origem: String = MANUAL,
    /** A pessoa pediu para nao contar. */
    val ignorado: Boolean = false,
) {
    val manual get() = origem == MANUAL
    val fim get() = inicio + minutos * 60_000L

    companion object { const val MANUAL = "manual" }
}

/** [kcal] e o gasto do treino; [contadas] e a parte que entra na meta do dia. */
data class TreinoContado(val treino: Treino, val kcal: Int, val contadas: Int, val estimado: Boolean, val repetido: Boolean)

/** Quanto do treino vira comida. As razoes do desconto estao em docs/calculos.md. */
object CalculadoraTreinos {
    const val PARTE_PADRAO = 0.5
    private const val SOBREPOSICAO_REPETIDO = 0.5

    /** Gasto alem do repouso: um MET ja esta na taxa basal. */
    fun estimar(tipo: TipoTreino, minutos: Int, pesoKg: Double): Double = (tipo.met - 1) * pesoKg * minutos / 60

    /** @param origemUnica usa so os treinos deste app, alem dos digitados. Nulo aceita todos. */
    fun contar(treinos: List<Treino>, pesoKg: Double, parte: Double, origemUnica: String? = null): List<TreinoContado> {
        val aceitos = mutableListOf<Treino>()
        val candidatos = treinos.filter { !it.ignorado && (it.manual || origemUnica == null || it.origem == origemUnica) }
        // O mais completo primeiro: com caloria medida e mais longo.
        candidatos.sortedWith(compareByDescending<Treino> { it.kcal != null }.thenByDescending { it.minutos })
            .forEach { t -> if (aceitos.none { mesmoTreino(it, t) }) aceitos += t }
        val ids = aceitos.map { it.id }.toSet()
        return treinos.sortedBy { it.inicio }.map { t ->
            val kcal = t.kcal ?: estimar(TipoTreino.porId(t.tipo), t.minutos, pesoKg)
            TreinoContado(
                t, kcal.roundToInt(), if (t.id in ids) (kcal * parte).roundToInt() else 0,
                estimado = t.kcal == null, repetido = !t.ignorado && t.id !in ids,
            )
        }
    }

    /** O mesmo treino gravado por dois apps. Treino digitado nao tem hora certa e nunca e comparado. */
    private fun mesmoTreino(a: Treino, b: Treino): Boolean {
        if (a.manual || b.manual || a.origem == b.origem) return false
        val comum = minOf(a.fim, b.fim) - maxOf(a.inicio, b.inicio)
        return comum > SOBREPOSICAO_REPETIDO * minOf(a.fim - a.inicio, b.fim - b.inicio)
    }
}
