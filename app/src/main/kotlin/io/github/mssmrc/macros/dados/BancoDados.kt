package io.github.mssmrc.macros.dados

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.mssmrc.macros.nucleo.alimento.Catalogo
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.RegrasRefeicao
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDate

/**
 * Banco local. Ao mudar uma tabela, aumente [version] e inclua a migracao em autoMigrations ou [MIGRACOES];
 * o esquema de cada versao fica salvo em app/schemas. Passo a passo em docs/manutencao.md.
 */
@Database(
    entities = [
        RefeicaoEntidade::class, RegistroEntidade::class, PesagemEntidade::class,
        MeuAlimentoEntidade::class, PratoFavoritoEntidade::class, TreinoEntidade::class,
        CopoEntidade::class, MedidaEntidade::class, ReceitaEntidade::class,
    ],
    version = 4,
    // Tabela ou coluna nova: o Room escreve a migracao sozinho, comparando os arquivos de app/schemas.
    autoMigrations = [AutoMigration(1, 2), AutoMigration(2, 3)],
)
@TypeConverters(Conversores::class)
abstract class BancoDados : RoomDatabase() {
    abstract fun refeicoes(): RefeicaoDao
    abstract fun registros(): RegistroDao
    abstract fun pesagens(): PesagemDao
    abstract fun meusAlimentos(): MeuAlimentoDao
    abstract fun pratos(): PratoFavoritoDao
    abstract fun treinos(): TreinoDao
    abstract fun agua(): AguaDao
    abstract fun medidas(): MedidaDao
    abstract fun receitas(): ReceitaDao

    companion object {
        private val MIGRACOES = arrayOf<Migration>(
            // A 0.5.0 so guardava a cintura; agora ela e uma das medidas.
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `medidas` (`data` TEXT NOT NULL, `parte` TEXT NOT NULL, `cm` REAL NOT NULL, PRIMARY KEY(`data`, `parte`))")
                    db.execSQL("INSERT INTO medidas (data, parte, cm) SELECT data, 'CINTURA', cm FROM cinturas")
                    db.execSQL("DROP TABLE cinturas")
                }
            },
        )

        fun abrir(contexto: Context): BancoDados =
            configurar(Room.databaseBuilder(contexto, BancoDados::class.java, "macros.db"))

        fun configurar(construtor: Builder<BancoDados>): BancoDados = construtor
            .addMigrations(*MIGRACOES)
            .addCallback(CriarRefeicoesPadrao)
            .build()
    }

    private object CriarRefeicoesPadrao : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) = RegrasRefeicao.PADRAO.forEach {
            db.execSQL(
                "INSERT INTO refeicoes (id, nome, horario, lembrete, arquivada) VALUES (?, ?, ?, 0, 0)",
                arrayOf<Any>(it.id, it.nome, it.horario),
            )
        }
    }
}

class Conversores {
    @TypeConverter fun deData(d: LocalDate): String = d.toString()
    @TypeConverter fun paraData(s: String): LocalDate = LocalDate.parse(s)

    @TypeConverter fun deMedidas(m: List<Medida>): String = Catalogo.escreverMedidas(m)
    @TypeConverter fun paraMedidas(s: String): List<Medida> = Catalogo.lerMedidas(s)

    @TypeConverter fun deItens(i: List<ItemComida>): String = Json.encodeToString(itens, i)
    @TypeConverter fun paraItens(s: String): List<ItemComida> = json.decodeFromString(itens, s)

    private companion object {
        val itens = ListSerializer(ItemComida.serializer())
        val json = Json { ignoreUnknownKeys = true }
    }
}
