package io.github.mssmrc.macros.dados

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.mssmrc.macros.dados.drive.EstadoDrive
import io.github.mssmrc.macros.dados.ia.AjusteIA
import io.github.mssmrc.macros.dados.ia.IAs
import io.github.mssmrc.macros.dados.ia.MotivoIA
import io.github.mssmrc.macros.dados.ia.ProvedorIA
import io.github.mssmrc.macros.dados.ia.VagaIA
import io.github.mssmrc.macros.dados.versao.EstadoVersao
import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.agua.RegrasAgua
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.peso.LembretePeso
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

val Context.armazemPreferencias by preferencesDataStore("preferencias")

/** Chaves de IA. Arquivo separado porque fica fora ate do backup automatico do Android (res/xml/regras_*.xml). */
val Context.armazemChaves by preferencesDataStore("chaves")

enum class ModoTema(val nome: String) { AUTOMATICO("Automático"), CLARO("Claro"), ESCURO("Escuro") }

/** [cor] guarda o id de uma Paleta (ui/tema/Paleta.kt). */
data class Aparencia(val modo: ModoTema = ModoTema.AUTOMATICO, val cor: String = "beterraba")

/** [parte]: por cento das calorias do treino que entra na meta. [origem]: unico app aceito; nulo aceita todos. */
data class AjusteTreinos(val parte: Int = 50, val origem: String? = null, val ultimaLeitura: Instant? = null)

/** Perfil e ajustes simples, em DataStore. */
class Preferencias(private val armazem: DataStore<Preferences>, private val chaves: DataStore<Preferences> = armazem) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val perfil: Flow<Perfil?> = armazem.data.map { p -> p[PERFIL]?.let { json.decodeFromString(Perfil.serializer(), it) } }
        .distinctUntilChanged()

    val aparencia: Flow<Aparencia> = armazem.data.map { p ->
        Aparencia(ModoTema.entries.firstOrNull { it.name == p[MODO] } ?: ModoTema.AUTOMATICO, p[COR] ?: Aparencia().cor)
    }.distinctUntilChanged()

    /** Nulo quando desligado. Ate a 0.5.0 era so ligado ou desligado, toda segunda. */
    val lembretePeso: Flow<LembretePeso?> = armazem.data.map { p ->
        p[LEMBRETE_PESAGEM]?.let { json.decodeFromString(LembretePeso.serializer(), it) } ?: if (p[LEMBRETE_PESO_ANTIGO] == true) LembretePeso() else null
    }.distinctUntilChanged()

    /** Aviso de segunda com o resumo da semana. */
    val avisoResumo: Flow<Boolean> = armazem.data.map { it[RESUMO_AVISO] == LIGADO }.distinctUntilChanged()
    /** Segunda-feira do ultimo resumo que a pessoa fechou. */
    val resumoVisto: Flow<String?> = armazem.data.map { it[RESUMO_VISTO] }.distinctUntilChanged()
    /** Peso desejado em que a pessoa preferiu nao passar a manter. */
    val chegadaAdiada: Flow<String?> = armazem.data.map { it[CHEGADA_ADIADA] }.distinctUntilChanged()

    suspend fun salvarAvisoResumo(ligado: Boolean) = gravar { it[RESUMO_AVISO] = if (ligado) LIGADO else "nao" }
    suspend fun salvarResumoVisto(inicio: String) = gravar { it[RESUMO_VISTO] = inicio }
    /** Dia em que a pessoa preferiu manter a gordura do perfil. */
    val gorduraAdiada: Flow<LocalDate?> = armazem.data.map { p -> p[GORDURA_ADIADA]?.let(LocalDate::parse) }.distinctUntilChanged()

    suspend fun salvarGorduraAdiada(dia: LocalDate) = gravar { it[GORDURA_ADIADA] = dia.toString() }
    suspend fun salvarChegadaAdiada(peso: String) = gravar { it[CHEGADA_ADIADA] = peso }

    val ultimoBackup: Flow<String?> = armazem.data.map { it[ULTIMO_BACKUP] }.distinctUntilChanged()

    val drive: Flow<EstadoDrive> = armazem.data.map { p ->
        EstadoDrive(p[DRIVE_LIGADO] ?: false, p[DRIVE_EMAIL], p[DRIVE_ULTIMA]?.let(Instant::ofEpochMilli), p[DRIVE_PAUSADO] ?: false)
    }.distinctUntilChanged()

    val treinos: Flow<AjusteTreinos> = armazem.data.map { p ->
        AjusteTreinos(p[TREINO_PARTE]?.toIntOrNull()?.coerceIn(0, 100) ?: AjusteTreinos().parte, p[TREINO_ORIGEM], p[TREINO_LEITURA]?.let(Instant::ofEpochMilli))
    }.distinctUntilChanged()

    suspend fun salvarParteTreino(parte: Int) = gravar { it[TREINO_PARTE] = parte.toString() }
    suspend fun salvarOrigemTreino(origem: String?) = gravar { if (origem == null) it.remove(TREINO_ORIGEM) else it[TREINO_ORIGEM] = origem }
    suspend fun salvarLeituraTreinos(quando: Instant) = gravar { it[TREINO_LEITURA] = quando.toEpochMilli() }

    val agua: Flow<AjusteAgua> = armazem.data.map { p ->
        AjusteAgua(
            p[AGUA_COPO]?.toIntOrNull()?.coerceIn(RegrasAgua.COPO) ?: AjusteAgua().copoMl,
            p[AGUA_META]?.toIntOrNull()?.coerceIn(RegrasAgua.META) ?: AjusteAgua().metaMl,
            p[AGUA_LEMBRETE] == LIGADO,
        )
    }.distinctUntilChanged()

    suspend fun salvarAgua(a: AjusteAgua) = gravar { it[AGUA_COPO] = a.copoMl.toString(); it[AGUA_META] = a.metaMl.toString(); it[AGUA_LEMBRETE] = if (a.lembrete) LIGADO else "nao" }

    /** A chave fica criptografada por um segredo que so existe neste celular, e nunca entra no backup. */
    val ia: Flow<IAs> = combine(armazem.data, chaves.data) { p, c ->
        fun ajuste(vaga: VagaIA, provedor: ProvedorIA) = AjusteIA(provedor, c[chaveIA(vaga, provedor)], p[modeloIA(vaga, provedor)])
        val reserva = ProvedorIA.entries.firstOrNull { it.id == p[IA_RESERVA] }?.let { provedor ->
            // Quem ja tem a chave desse provedor nao precisa cola-la de novo.
            ajuste(VagaIA.RESERVA, provedor).let { if (it.ligada) it else it.copy(chave = c[chaveIA(VagaIA.PRINCIPAL, provedor)], chaveEmprestada = true) }
        }
        IAs(ajuste(VagaIA.PRINCIPAL, ProvedorIA.porId(p[IA_PROVEDOR])), reserva, MotivoIA.entries.firstOrNull { it.name == p[IA_FALHA] })
    }.distinctUntilChanged()

    /** Nulo so vale para a reserva: nenhuma. */
    suspend fun salvarProvedorIA(vaga: VagaIA, provedor: ProvedorIA?) = gravar {
        val onde = if (vaga == VagaIA.PRINCIPAL) IA_PROVEDOR else IA_RESERVA
        if (provedor == null) it.remove(onde) else it[onde] = provedor.id
        it.remove(IA_FALHA)
    }
    suspend fun salvarChaveIA(vaga: VagaIA, provedor: ProvedorIA, cifrada: String?) {
        chaves.edit { if (cifrada == null) it.remove(chaveIA(vaga, provedor)) else it[chaveIA(vaga, provedor)] = cifrada }
    }

    suspend fun salvarModeloIA(vaga: VagaIA, provedor: ProvedorIA, modelo: String?) =
        gravar { if (modelo == null) it.remove(modeloIA(vaga, provedor)) else it[modeloIA(vaga, provedor)] = modelo }

    suspend fun salvarFalhaIA(motivo: MotivoIA?) = gravar { if (motivo == null) it.remove(IA_FALHA) else it[IA_FALHA] = motivo.name }

    val versao: Flow<EstadoVersao> = armazem.data.map { p ->
        EstadoVersao(p[VERSAO_ULTIMA], p[VERSAO_CONFERIDA]?.let(Instant::ofEpochMilli), p[VERSAO_DISPENSADA])
    }.distinctUntilChanged()

    suspend fun salvarVersao(ultima: String, quando: Instant) = gravar { it[VERSAO_ULTIMA] = ultima; it[VERSAO_CONFERIDA] = quando.toEpochMilli() }
    suspend fun dispensarVersao(versao: String) = gravar { it[VERSAO_DISPENSADA] = versao }

    suspend fun ligarDrive(email: String?) = gravar { p ->
        p[DRIVE_LIGADO] = true
        p[DRIVE_PAUSADO] = false
        if (email == null) p.remove(DRIVE_EMAIL) else p[DRIVE_EMAIL] = email
    }
    suspend fun pausarDrive() = gravar { if (it[DRIVE_LIGADO] == true) it[DRIVE_PAUSADO] = true }
    suspend fun desligarDrive() = gravar { p -> listOf(DRIVE_LIGADO, DRIVE_EMAIL, DRIVE_ULTIMA, DRIVE_PAUSADO).forEach { p.remove(it) } }
    suspend fun salvarCopiaNoDrive(quando: Instant) = gravar { it[DRIVE_ULTIMA] = quando.toEpochMilli(); it[DRIVE_PAUSADO] = false }

    /** Nome sorteado que separa as copias deste celular das de outros. */
    suspend fun instalacao(): String {
        gravar { if (it[INSTALACAO] == null) it[INSTALACAO] = UUID.randomUUID().toString() }
        return checkNotNull(armazem.data.first()[INSTALACAO])
    }

    suspend fun salvarPerfil(perfil: Perfil) = gravar { it[PERFIL] = json.encodeToString(Perfil.serializer(), perfil) }
    suspend fun salvarModo(modo: ModoTema) = gravar { it[MODO] = modo.name }
    suspend fun salvarCor(cor: String) = gravar { it[COR] = cor }
    suspend fun salvarLembretePeso(l: LembretePeso?) = gravar {
        it.remove(LEMBRETE_PESO_ANTIGO)
        if (l == null) it.remove(LEMBRETE_PESAGEM) else it[LEMBRETE_PESAGEM] = json.encodeToString(LembretePeso.serializer(), l)
    }
    suspend fun salvarUltimoBackup(data: String) = gravar { it[ULTIMO_BACKUP] = data }

    /** O que vai no backup alem do perfil. */
    suspend fun exportar(): Map<String, String> = armazem.data.first().let { p ->
        NO_BACKUP.mapNotNull { c -> p[c]?.let { c.name to it } }.toMap()
    }

    suspend fun importar(perfil: Perfil?, valores: Map<String, String>) = gravar { p ->
        if (perfil == null) p.remove(PERFIL) else p[PERFIL] = json.encodeToString(Perfil.serializer(), perfil)
        NO_BACKUP.forEach { c -> valores[c.name]?.let { p[c] = it } }
    }

    private suspend fun gravar(mudar: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        armazem.edit { mudar(it) }
    }

    private companion object {
        fun chaveIA(v: VagaIA, p: ProvedorIA) = stringPreferencesKey("${v.prefixo}Chave-${p.id}")
        fun modeloIA(v: VagaIA, p: ProvedorIA) = stringPreferencesKey("${v.prefixo}Modelo-${p.id}")
        val IA_RESERVA = stringPreferencesKey("iaReservaProvedor")
        val IA_FALHA = stringPreferencesKey("iaFalhaPrincipal")
        val IA_PROVEDOR = stringPreferencesKey("iaProvedor")
        val AGUA_COPO = stringPreferencesKey("aguaCopo")
        val AGUA_LEMBRETE = stringPreferencesKey("aguaLembrete")
        val AGUA_META = stringPreferencesKey("aguaMeta")
        val PERFIL = stringPreferencesKey("perfil")
        val MODO = stringPreferencesKey("modo")
        val COR = stringPreferencesKey("cor")
        val LEMBRETE_PESO_ANTIGO = booleanPreferencesKey("lembretePeso")
        val LEMBRETE_PESAGEM = stringPreferencesKey("lembretePesagem")
        const val LIGADO = "sim"
        val RESUMO_AVISO = stringPreferencesKey("resumoAviso")
        val RESUMO_VISTO = stringPreferencesKey("resumoVisto")
        val GORDURA_ADIADA = stringPreferencesKey("gorduraAdiada")
        val CHEGADA_ADIADA = stringPreferencesKey("chegadaAdiada")
        val DRIVE_LIGADO = booleanPreferencesKey("driveLigado")
        val DRIVE_EMAIL = stringPreferencesKey("driveEmail")
        val DRIVE_ULTIMA = longPreferencesKey("driveUltimaCopia")
        val DRIVE_PAUSADO = booleanPreferencesKey("drivePausado")
        val TREINO_PARTE = stringPreferencesKey("treinoParte")
        val TREINO_ORIGEM = stringPreferencesKey("treinoOrigem")
        val TREINO_LEITURA = longPreferencesKey("treinoLeitura")
        val VERSAO_ULTIMA = stringPreferencesKey("versaoUltima")
        val VERSAO_CONFERIDA = longPreferencesKey("versaoConferida")
        val VERSAO_DISPENSADA = stringPreferencesKey("versaoDispensada")
        val INSTALACAO = stringPreferencesKey("instalacao")
        val ULTIMO_BACKUP = stringPreferencesKey("ultimoBackup")

        /** Ajustes que vao no backup. */
        val NO_BACKUP = listOf(MODO, COR, TREINO_PARTE, TREINO_ORIGEM, AGUA_COPO, AGUA_META, AGUA_LEMBRETE, LEMBRETE_PESAGEM, RESUMO_AVISO)
    }
}
