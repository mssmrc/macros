package io.github.mssmrc.macros.dados

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.mssmrc.macros.nucleo.agua.Copo
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.PratoFavorito
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.diario.Registro
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.receita.Receita
import io.github.mssmrc.macros.nucleo.treino.Treino
import java.time.LocalDate

// Tabelas do banco e a conversao de cada uma para as classes do nucleo. So os repositorios usam isto.

/** Mesmos campos de Nutrientes, sem amarrar o banco a mudancas do nucleo. */
data class NutrientesColunas(
    val kcal: Double,
    val proteina: Double,
    val carbo: Double,
    val gordura: Double,
    val fibra: Double,
    val alcool: Double,
    @ColumnInfo(defaultValue = "0") val sodio: Double,
) {
    fun paraNucleo() = Nutrientes(kcal, proteina, carbo, gordura, fibra, alcool, sodio)
}

fun Nutrientes.paraColunas() = NutrientesColunas(kcal, proteina, carbo, gordura, fibra, alcool, sodio)

@Entity(tableName = "refeicoes")
data class RefeicaoEntidade(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val nome: String,
    val horario: String,
    val lembrete: Boolean,
    val arquivada: Boolean,
) {
    fun paraNucleo() = Refeicao(id, nome, horario, lembrete, arquivada)
}

fun Refeicao.paraEntidade() = RefeicaoEntidade(id, nome, horario, lembrete, arquivada)

@Entity(tableName = "registros", indices = [Index("data", "refeicaoId"), Index("alimentoId")])
data class RegistroEntidade(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val data: LocalDate,
    val refeicaoId: Long,
    val alimentoId: String,
    val nome: String,
    @Embedded val porCem: NutrientesColunas,
    val liquido: Boolean,
    val quantidade: Double,
    val medida: String,
    @ColumnInfo(name = "gramasDaMedida") val gramasDaMedida: Double,
) {
    fun paraItem() = ItemComida(alimentoId, nome, porCem.paraNucleo(), liquido, Porcao(quantidade, Medida(medida, gramasDaMedida)))
    fun paraNucleo() = Registro(id, data, refeicaoId, paraItem())
}

fun ItemComida.paraEntidade(data: LocalDate, refeicaoId: Long, id: Long = 0) = RegistroEntidade(
    id, data, refeicaoId, alimentoId, nome, porCem.paraColunas(), liquido,
    porcao.quantidade, porcao.medida.nome, porcao.medida.gramas,
)

@Entity(tableName = "pesagens")
data class PesagemEntidade(@PrimaryKey val data: LocalDate, val kg: Double) {
    fun paraNucleo() = Pesagem(data, kg)
}

@Entity(tableName = "meus_alimentos")
data class MeuAlimentoEntidade(
    @PrimaryKey val id: String,
    val nome: String,
    @Embedded val porCem: NutrientesColunas,
    val liquido: Boolean,
    val medidas: List<Medida>,
) {
    fun paraNucleo() = Alimento(id, nome, Alimento.GRUPO_USUARIO, porCem.paraNucleo(), liquido, medidas, fonte = "Cadastrado por você")
}

fun Alimento.paraEntidade() = MeuAlimentoEntidade(id, nome, porCem.paraColunas(), liquido, medidas)

@Entity(tableName = "pratos_favoritos")
data class PratoFavoritoEntidade(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val nome: String,
    val itens: List<ItemComida>,
) {
    fun paraNucleo() = PratoFavorito(id, nome, itens)
}

@Entity(tableName = "treinos", indices = [Index("data")])
data class TreinoEntidade(
    @PrimaryKey val id: String,
    val data: LocalDate,
    val inicio: Long,
    val tipo: String,
    val minutos: Int,
    val kcal: Double?,
    val origem: String,
    val ignorado: Boolean,
) {
    fun paraNucleo() = Treino(id, data, inicio, tipo, minutos, kcal, origem, ignorado)
}

fun Treino.paraEntidade() = TreinoEntidade(id, data, inicio, tipo, minutos, kcal, origem, ignorado)

@Entity(tableName = "agua", indices = [Index("data")])
data class CopoEntidade(@PrimaryKey(autoGenerate = true) val id: Long, val data: LocalDate, val ml: Int) {
    fun paraNucleo() = Copo(id, data, ml)
}

@Entity(tableName = "medidas", primaryKeys = ["data", "parte"])
data class MedidaEntidade(val data: LocalDate, val parte: ParteCorpo, val cm: Double) {
    fun paraNucleo() = MedidaCorpo(data, parte, cm)
}

@Entity(tableName = "receitas")
data class ReceitaEntidade(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val nome: String,
    val itens: List<ItemComida>,
    val porcoes: Double,
    val pesoPronto: Double?,
) {
    fun paraNucleo() = Receita(id, nome, itens, porcoes, pesoPronto)
}

fun Receita.paraEntidade() = ReceitaEntidade(id, nome, itens, porcoes, pesoPronto)
