package io.github.mssmrc.macros.dados

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface RefeicaoDao {
    @Query("SELECT * FROM refeicoes ORDER BY horario, id")
    fun observar(): Flow<List<RefeicaoEntidade>>

    @Query("SELECT * FROM refeicoes ORDER BY horario, id")
    suspend fun listar(): List<RefeicaoEntidade>

    @Upsert suspend fun salvar(refeicao: RefeicaoEntidade)
    @Insert suspend fun inserir(refeicoes: List<RefeicaoEntidade>)
    @Query("DELETE FROM refeicoes WHERE id = :id") suspend fun apagar(id: Long)
    @Query("DELETE FROM refeicoes") suspend fun limpar()
}

data class KcalDoDia(val data: LocalDate, val kcal: Double)
/** Totais de um dia, so com o que os graficos mostram. */
data class MacrosDoDia(val data: LocalDate, val kcal: Double, val proteina: Double, val carbo: Double, val gordura: Double)
data class AguaDoDiaTotal(val data: LocalDate, val ml: Int)
data class UsoDoAlimento(val alimentoId: String, val vezes: Int)
data class RefeicaoFeita(val data: LocalDate, val refeicaoId: Long)

@Dao
interface RegistroDao {
    @Query("SELECT * FROM registros WHERE data = :dia ORDER BY id")
    fun observarDia(dia: LocalDate): Flow<List<RegistroEntidade>>

    @Query("SELECT * FROM registros WHERE data = :dia AND refeicaoId = :refeicaoId ORDER BY id")
    suspend fun daRefeicao(dia: LocalDate, refeicaoId: Long): List<RegistroEntidade>

    @Query("SELECT data, SUM(kcal * quantidade * gramasDaMedida / 100) AS kcal FROM registros WHERE data BETWEEN :de AND :ate GROUP BY data")
    fun observarKcalPorDia(de: LocalDate, ate: LocalDate): Flow<List<KcalDoDia>>

    @Query(
        "SELECT data, SUM(kcal * quantidade * gramasDaMedida / 100) AS kcal, SUM(proteina * quantidade * gramasDaMedida / 100) AS proteina, " +
            "SUM(carbo * quantidade * gramasDaMedida / 100) AS carbo, SUM(gordura * quantidade * gramasDaMedida / 100) AS gordura " +
            "FROM registros WHERE data BETWEEN :de AND :ate GROUP BY data ORDER BY data",
    )
    fun observarMacrosPorDia(de: LocalDate, ate: LocalDate): Flow<List<MacrosDoDia>>

    @Query("SELECT * FROM registros WHERE data BETWEEN :de AND :ate ORDER BY id")
    suspend fun doPeriodo(de: LocalDate, ate: LocalDate): List<RegistroEntidade>

    @Query("SELECT MIN(data) FROM registros") suspend fun primeiroDia(): LocalDate?

    @Query("SELECT DISTINCT data FROM registros")
    fun observarDias(): Flow<List<LocalDate>>

    @Query("SELECT alimentoId, COUNT(*) AS vezes FROM registros WHERE data >= :desde GROUP BY alimentoId ORDER BY vezes DESC")
    suspend fun usos(desde: LocalDate): List<UsoDoAlimento>

    @Query("SELECT alimentoId, COUNT(*) AS vezes FROM registros WHERE data >= :desde AND refeicaoId = :refeicaoId GROUP BY alimentoId ORDER BY vezes DESC")
    suspend fun usosNaRefeicao(desde: LocalDate, refeicaoId: Long): List<UsoDoAlimento>

    @Query("SELECT * FROM registros WHERE id IN (SELECT MAX(id) FROM registros GROUP BY alimentoId)")
    suspend fun ultimosPorAlimento(): List<RegistroEntidade>

    @Query("SELECT DISTINCT data, refeicaoId FROM registros WHERE data BETWEEN :de AND :ate ORDER BY data DESC, refeicaoId")
    suspend fun refeicoesFeitas(de: LocalDate, ate: LocalDate): List<RefeicaoFeita>

    @Query("SELECT COUNT(*) FROM registros WHERE refeicaoId = :refeicaoId")
    suspend fun quantosDaRefeicao(refeicaoId: Long): Int

    @Query("SELECT * FROM registros ORDER BY id") suspend fun listar(): List<RegistroEntidade>
    @Insert suspend fun inserir(registros: List<RegistroEntidade>)
    @Query("DELETE FROM registros WHERE data = :dia AND refeicaoId = :refeicaoId") suspend fun apagarDaRefeicao(dia: LocalDate, refeicaoId: Long)
    @Query("DELETE FROM registros") suspend fun limpar()

    @Transaction
    suspend fun substituirRefeicao(dia: LocalDate, refeicaoId: Long, registros: List<RegistroEntidade>) {
        apagarDaRefeicao(dia, refeicaoId)
        inserir(registros)
    }
}

@Dao
interface PesagemDao {
    @Query("SELECT * FROM pesagens ORDER BY data") fun observar(): Flow<List<PesagemEntidade>>
    @Query("SELECT * FROM pesagens ORDER BY data") suspend fun listar(): List<PesagemEntidade>
    @Upsert suspend fun salvar(pesagem: PesagemEntidade)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun inserir(pesagens: List<PesagemEntidade>)
    @Query("DELETE FROM pesagens WHERE data = :dia") suspend fun apagar(dia: LocalDate)
    @Query("DELETE FROM pesagens") suspend fun limpar()
}

@Dao
interface MeuAlimentoDao {
    @Query("SELECT * FROM meus_alimentos ORDER BY nome COLLATE NOCASE") fun observar(): Flow<List<MeuAlimentoEntidade>>
    @Query("SELECT * FROM meus_alimentos ORDER BY nome COLLATE NOCASE") suspend fun listar(): List<MeuAlimentoEntidade>
    @Upsert suspend fun salvar(alimento: MeuAlimentoEntidade)
    @Insert suspend fun inserir(alimentos: List<MeuAlimentoEntidade>)
    @Query("DELETE FROM meus_alimentos WHERE id = :id") suspend fun apagar(id: String)
    @Query("DELETE FROM meus_alimentos") suspend fun limpar()
}

@Dao
interface PratoFavoritoDao {
    @Query("SELECT * FROM pratos_favoritos ORDER BY nome COLLATE NOCASE") fun observar(): Flow<List<PratoFavoritoEntidade>>
    @Query("SELECT * FROM pratos_favoritos ORDER BY nome COLLATE NOCASE") suspend fun listar(): List<PratoFavoritoEntidade>
    @Upsert suspend fun salvar(prato: PratoFavoritoEntidade)
    @Insert suspend fun inserir(pratos: List<PratoFavoritoEntidade>)
    @Query("DELETE FROM pratos_favoritos WHERE id = :id") suspend fun apagar(id: Long)
    @Query("DELETE FROM pratos_favoritos") suspend fun limpar()
}

@Dao
interface TreinoDao {
    @Query("SELECT * FROM treinos WHERE data BETWEEN :de AND :ate ORDER BY inicio") fun observar(de: LocalDate, ate: LocalDate): Flow<List<TreinoEntidade>>
    @Query("SELECT DISTINCT origem FROM treinos ORDER BY origem") fun observarOrigens(): Flow<List<String>>
    @Query("SELECT * FROM treinos ORDER BY inicio") suspend fun listar(): List<TreinoEntidade>
    @Query("SELECT * FROM treinos WHERE origem != 'manual' AND inicio >= :desde") suspend fun lidosDesde(desde: Long): List<TreinoEntidade>
    @Upsert suspend fun salvar(treino: TreinoEntidade)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun inserir(treinos: List<TreinoEntidade>)
    @Query("UPDATE treinos SET ignorado = :ignorado WHERE id = :id") suspend fun ignorar(id: String, ignorado: Boolean)
    @Query("DELETE FROM treinos WHERE id = :id") suspend fun apagar(id: String)
    @Query("DELETE FROM treinos WHERE origem != 'manual' AND inicio >= :desde") suspend fun apagarLidosDesde(desde: Long)
    @Query("DELETE FROM treinos") suspend fun limpar()

    /** Troca os treinos lidos do periodo, sem perder o que a pessoa mandou ignorar. Devolve quantos sao novos. */
    @Transaction
    suspend fun trocarLidos(desde: Long, lidos: List<TreinoEntidade>): Int {
        val antes = lidosDesde(desde).associateBy { it.id }
        apagarLidosDesde(desde)
        inserir(lidos.map { it.copy(ignorado = antes[it.id]?.ignorado ?: false) })
        return lidos.count { it.id !in antes }
    }
}

@Dao
interface AguaDao {
    @Query("SELECT * FROM agua WHERE data = :dia ORDER BY id") fun observar(dia: LocalDate): Flow<List<CopoEntidade>>
    @Query("SELECT data, SUM(ml) AS ml FROM agua WHERE data BETWEEN :de AND :ate GROUP BY data") fun observarPorDia(de: LocalDate, ate: LocalDate): Flow<List<AguaDoDiaTotal>>
    @Query("SELECT * FROM agua ORDER BY id") suspend fun listar(): List<CopoEntidade>
    @Insert suspend fun inserir(copos: List<CopoEntidade>)
    @Query("DELETE FROM agua WHERE id = :id") suspend fun apagar(id: Long)
    @Query("DELETE FROM agua") suspend fun limpar()
}

@Dao
interface MedidaDao {
    @Query("SELECT * FROM medidas ORDER BY data") fun observar(): Flow<List<MedidaEntidade>>
    @Query("SELECT * FROM medidas ORDER BY data") suspend fun listar(): List<MedidaEntidade>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun inserir(medidas: List<MedidaEntidade>)
    @Query("DELETE FROM medidas WHERE data = :dia AND parte = :parte") suspend fun apagar(dia: LocalDate, parte: ParteCorpo)
    @Query("DELETE FROM medidas") suspend fun limpar()
}

@Dao
interface ReceitaDao {
    @Query("SELECT * FROM receitas ORDER BY nome COLLATE NOCASE") fun observar(): Flow<List<ReceitaEntidade>>
    @Query("SELECT * FROM receitas ORDER BY nome COLLATE NOCASE") suspend fun listar(): List<ReceitaEntidade>
    @Query("SELECT * FROM receitas WHERE id = :id") suspend fun uma(id: Long): ReceitaEntidade?
    @Upsert suspend fun salvar(receita: ReceitaEntidade)
    @Insert suspend fun inserir(receitas: List<ReceitaEntidade>)
    @Query("DELETE FROM receitas WHERE id = :id") suspend fun apagar(id: Long)
    @Query("DELETE FROM receitas") suspend fun limpar()
}
