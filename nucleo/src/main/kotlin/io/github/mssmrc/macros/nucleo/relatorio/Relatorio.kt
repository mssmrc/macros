package io.github.mssmrc.macros.nucleo.relatorio

import io.github.mssmrc.macros.nucleo.agua.Copo
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.alimento.somar
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.diario.Registro
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class RefeicaoRelatorio(val nome: String, val itens: List<ItemComida>)

/** Um dia com alguma coisa registrada. */
data class DiaRelatorio(
    val data: LocalDate,
    val refeicoes: List<RefeicaoRelatorio>,
    val treinoKcal: Int,
    val aguaMl: Int,
    val pesoKg: Double?,
) {
    val comido: Nutrientes = refeicoes.flatMap { it.itens }.map { it.nutrientes }.somar()
    val saldo get() = comido.kcal.roundToInt() - treinoKcal
}

/** Registros de um periodo, prontos para virar CSV ou PDF. */
data class Relatorio(val de: LocalDate, val ate: LocalDate, val dias: List<DiaRelatorio>, val medidas: List<MedidaCorpo> = emptyList()) {
    private val comComida = dias.filter { it.refeicoes.isNotEmpty() }
    val diasComComida get() = comComida.size

    /** Media so dos dias com comida registrada. Nulo quando nao ha nenhum. */
    val media: Nutrientes? = comComida.takeIf { it.isNotEmpty() }?.map { it.comido }?.somar()?.times(1.0 / comComida.size)
    /** Centimetros por dia e parte, do dia mais antigo para o mais novo. */
    val medidasPorDia: Map<LocalDate, Map<ParteCorpo, Double>> = medidas.groupBy { it.data }.toSortedMap().mapValues { (_, m) -> m.associate { it.parte to it.cm } }
    val partesMedidas = ParteCorpo.entries.filter { p -> medidas.any { it.parte == p } }
    val pesos = dias.mapNotNull { d -> d.pesoKg?.let { d.data to it } }

    companion object {
        fun montar(
            de: LocalDate, ate: LocalDate, refeicoes: List<Refeicao>, registros: List<Registro>,
            treinoPorDia: Map<LocalDate, Int>, agua: List<Copo>, pesagens: List<Pesagem>, medidas: List<MedidaCorpo> = emptyList(),
        ): Relatorio {
            val periodo = de..ate
            val porDia = registros.filter { it.data in periodo }.groupBy { it.data }
            val aguaPorDia = agua.filter { it.data in periodo }.groupBy { it.data }.mapValues { (_, c) -> c.sumOf { it.ml } }
            val peso = pesagens.filter { it.data in periodo }.associate { it.data to it.kg }
            val treino = treinoPorDia.filterKeys { it in periodo }
            val ordem = refeicoes.sortedBy { it.horario }
            val dias = (porDia.keys + aguaPorDia.keys + peso.keys + treino.keys).sorted().map { dia ->
                val doDia = porDia[dia].orEmpty().groupBy({ it.refeicaoId }, { it.item })
                DiaRelatorio(
                    dia, ordem.mapNotNull { r -> doDia[r.id]?.let { RefeicaoRelatorio(r.nome, it) } },
                    treino[dia] ?: 0, aguaPorDia[dia] ?: 0, peso[dia],
                )
            }
            return Relatorio(de, ate, dias, medidas.filter { it.data in periodo })
        }
    }
}

/**
 * CSV para planilha em portugues: separado por ponto e virgula, com virgula nos decimais.
 * O caractere inicial faz o Excel reconhecer os acentos.
 */
object PlanilhaCsv {
    private const val MARCA_UTF8 = "\uFEFF"
    private val data = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun dias(r: Relatorio) = montar(
        listOf("Data", "Calorias comidas", "Calorias dos treinos", "Saldo", "Proteína (g)", "Carboidrato (g)", "Gordura (g)", "Fibra (g)", "Sódio (mg)", "Água (ml)", "Peso (kg)"),
        r.dias.map { d ->
            val comeu = d.refeicoes.isNotEmpty()
            fun macro(v: Double) = if (comeu) numero(v) else ""
            listOf(
                d.data.format(data), if (comeu) "${d.comido.kcal.roundToInt()}" else "", if (d.treinoKcal > 0) "${d.treinoKcal}" else "", if (comeu) "${d.saldo}" else "",
                macro(d.comido.proteina), macro(d.comido.carbo), macro(d.comido.gordura), macro(d.comido.fibra), if (comeu) "${d.comido.sodio.roundToInt()}" else "",
                if (d.aguaMl > 0) "${d.aguaMl}" else "", d.pesoKg?.let(::numero).orEmpty(),
            )
        },
    )

    fun alimentos(r: Relatorio) = montar(
        listOf("Data", "Refeição", "Alimento", "Quantidade", "Medida", "Peso ou volume", "Unidade", "Calorias", "Proteína (g)", "Carboidrato (g)", "Gordura (g)", "Fibra (g)", "Sódio (mg)"),
        r.dias.flatMap { d ->
            d.refeicoes.flatMap { ref ->
                ref.itens.map { i ->
                    val n = i.nutrientes
                    listOf(
                        d.data.format(data), texto(ref.nome), texto(i.nome), numero(i.porcao.quantidade), texto(Texto.pluralMedida(i.porcao.medida.nome, i.porcao.quantidade)),
                        numero(i.porcao.gramas), if (i.liquido) "ml" else "g", "${n.kcal.roundToInt()}", numero(n.proteina), numero(n.carbo), numero(n.gordura), numero(n.fibra), "${n.sodio.roundToInt()}",
                    )
                }
            }
        },
    )

    /** Uma linha por dia medido, so com as partes que a pessoa mede. */
    fun medidas(r: Relatorio) = montar(
        listOf("Data") + r.partesMedidas.map { "${it.nome} (cm)" },
        r.medidasPorDia.map { (dia, cm) -> listOf(dia.format(data)) + r.partesMedidas.map { cm[it]?.let(::numero).orEmpty() } },
    )

    private fun montar(titulos: List<String>, linhas: List<List<String>>) = (listOf(titulos) + linhas).joinToString("\r\n", MARCA_UTF8, "\r\n") { it.joinToString(";") }

    private fun numero(v: Double) = String.format(Locale.ROOT, "%.1f", v).removeSuffix(".0").replace('.', ',')

    /** Aspas quando preciso. Nome que comeca com sinal de formula ganha apostrofo, para a planilha nao o executar. */
    private fun texto(s: String): String {
        val limpo = if (s.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$s" else s
        return if (limpo.any { it in ";\"\r\n" }) "\"${limpo.replace("\"", "\"\"")}\"" else limpo
    }
}
