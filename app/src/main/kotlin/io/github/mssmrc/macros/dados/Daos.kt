package io.github.mssmrc.macros.dados

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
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
