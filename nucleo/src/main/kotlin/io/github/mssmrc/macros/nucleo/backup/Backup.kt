package io.github.mssmrc.macros.nucleo.backup

import io.github.mssmrc.macros.nucleo.agua.Copo
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.diario.PratoFavorito
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.diario.Registro
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.peso.CinturaAntiga
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.receita.Receita
import io.github.mssmrc.macros.nucleo.treino.Treino
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Tudo que o usuario criou. O catalogo de alimentos vem com o app e nao entra. */
@Serializable
data class Backup(
    val app: String = APP,
    val versao: Int = ArquivoBackup.VERSAO,
    val criadoEm: String,
    val perfil: Perfil? = null,
    val refeicoes: List<Refeicao> = emptyList(),
    val registros: List<Registro> = emptyList(),
    val pesagens: List<Pesagem> = emptyList(),
    val meusAlimentos: List<Alimento> = emptyList(),
    val pratosFavoritos: List<PratoFavorito> = emptyList(),
    val treinos: List<Treino> = emptyList(),
    val agua: List<Copo> = emptyList(),
    val receitas: List<Receita> = emptyList(),
    val medidas: List<MedidaCorpo> = emptyList(),
    /** So em backups da 0.5.0; use [todasAsMedidas]. */
    val cinturas: List<CinturaAntiga> = emptyList(),
    val preferencias: Map<String, String> = emptyMap(),
) {
    val todasAsMedidas get() = medidas + cinturas.map { MedidaCorpo(it.data, ParteCorpo.CINTURA, it.cm) }

    companion object { const val APP = "macros" }
}

class BackupInvalido(mensagem: String, causa: Throwable? = null) : Exception(mensagem, causa)

/**
 * Le e grava o backup em JSON.
 *
 * Campo novo com valor padrao nao exige nada. Se um campo mudar de nome ou de sentido,
 * aumente [VERSAO] e inclua a conversao em [migracoes], para que backups antigos continuem abrindo.
 */
object ArquivoBackup {
    const val VERSAO = 1

    /** Chave: versao de origem. Valor: conversao para a versao seguinte. */
    private val migracoes: Map<Int, (JsonObject) -> JsonObject> = emptyMap()

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

    fun gravar(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    fun ler(texto: String): Backup = try {
        var objeto = json.parseToJsonElement(texto).jsonObject
        if (objeto["app"]?.jsonPrimitive?.content != Backup.APP) throw BackupInvalido("O arquivo não é um backup deste app.")
        var versao = objeto["versao"]?.jsonPrimitive?.int ?: throw BackupInvalido("O backup não informa a versão.")
        if (versao > VERSAO) throw BackupInvalido("O backup foi feito em uma versão mais nova do app. Atualize e tente de novo.")
        while (versao < VERSAO) {
            objeto = migracoes[versao]?.invoke(objeto) ?: throw BackupInvalido("Versão de backup sem suporte: $versao")
            versao++
        }
        json.decodeFromJsonElement(Backup.serializer(), JsonObject(objeto + ("versao" to JsonPrimitive(VERSAO))))
    } catch (e: SerializationException) {
        throw BackupInvalido("O arquivo de backup está incompleto ou danificado.", e)
    } catch (e: IllegalArgumentException) {
        throw BackupInvalido("O arquivo de backup está incompleto ou danificado.", e)
    } catch (e: java.time.DateTimeException) {
        throw BackupInvalido("O backup tem uma data inválida.", e)
    }
}
