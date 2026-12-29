package io.github.mssmrc.macros.dados

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

val Context.armazemPreferencias by preferencesDataStore("preferencias")

enum class ModoTema(val nome: String) { AUTOMATICO("Automático"), CLARO("Claro"), ESCURO("Escuro") }

/** [cor] guarda o id de uma Paleta (ui/tema/Paleta.kt). */
data class Aparencia(val modo: ModoTema = ModoTema.AUTOMATICO, val cor: String = "beterraba")

/** Perfil e ajustes simples, em DataStore. */
class Preferencias(private val armazem: DataStore<Preferences>) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val perfil: Flow<Perfil?> = armazem.data.map { p -> p[PERFIL]?.let { json.decodeFromString(Perfil.serializer(), it) } }
        .distinctUntilChanged()

    val aparencia: Flow<Aparencia> = armazem.data.map { p ->
        Aparencia(ModoTema.entries.firstOrNull { it.name == p[MODO] } ?: ModoTema.AUTOMATICO, p[COR] ?: Aparencia().cor)
    }.distinctUntilChanged()

    val lembretePeso: Flow<Boolean> = armazem.data.map { it[LEMBRETE_PESO] ?: false }.distinctUntilChanged()

    val ultimoBackup: Flow<String?> = armazem.data.map { it[ULTIMO_BACKUP] }.distinctUntilChanged()

    suspend fun salvarPerfil(perfil: Perfil) = gravar { it[PERFIL] = json.encodeToString(Perfil.serializer(), perfil) }
    suspend fun salvarModo(modo: ModoTema) = gravar { it[MODO] = modo.name }
    suspend fun salvarCor(cor: String) = gravar { it[COR] = cor }
    suspend fun salvarLembretePeso(ligado: Boolean) = gravar { it[LEMBRETE_PESO] = ligado }
    suspend fun salvarUltimoBackup(data: String) = gravar { it[ULTIMO_BACKUP] = data }

    /** O que vai no backup alem do perfil. */
    suspend fun exportar(): Map<String, String> = armazem.data.first().let { p ->
        listOf(MODO, COR).mapNotNull { c -> p[c]?.let { c.name to it } }.toMap()
    }

    suspend fun importar(perfil: Perfil?, valores: Map<String, String>) = gravar { p ->
        if (perfil == null) p.remove(PERFIL) else p[PERFIL] = json.encodeToString(Perfil.serializer(), perfil)
        listOf(MODO, COR).forEach { c -> valores[c.name]?.let { p[c] = it } }
    }

    private suspend fun gravar(mudar: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        armazem.edit { mudar(it) }
    }

    private companion object {
        val PERFIL = stringPreferencesKey("perfil")
        val MODO = stringPreferencesKey("modo")
        val COR = stringPreferencesKey("cor")
        val LEMBRETE_PESO = booleanPreferencesKey("lembretePeso")
        val ULTIMO_BACKUP = stringPreferencesKey("ultimoBackup")
    }
}
