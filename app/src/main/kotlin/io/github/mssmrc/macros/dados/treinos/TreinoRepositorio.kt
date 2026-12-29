package io.github.mssmrc.macros.dados.treinos

import io.github.mssmrc.macros.dados.BancoDados
import io.github.mssmrc.macros.dados.PerfilRepositorio
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.dados.paraEntidade
import io.github.mssmrc.macros.nucleo.treino.CalculadoraTreinos
import io.github.mssmrc.macros.nucleo.treino.TipoTreino
import io.github.mssmrc.macros.nucleo.treino.Treino
import io.github.mssmrc.macros.nucleo.treino.TreinoContado
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Treinos digitados e lidos do relogio, e quanto cada um soma a meta do dia. */
class TreinoRepositorio(
    private val banco: BancoDados,
    private val perfil: PerfilRepositorio,
    private val preferencias: Preferencias,
    val fonte: FonteTreinos,
    private val agendarLeitura: (ligado: Boolean) -> Unit,
) {
    private val umaPorVez = Mutex()

    fun contados(de: LocalDate, ate: LocalDate): Flow<List<TreinoContado>> =
        combine(banco.treinos().observar(de, ate), perfil.pesoAtual, preferencias.treinos) { treinos, peso, ajuste ->
            CalculadoraTreinos.contar(treinos.map { it.paraNucleo() }, peso ?: PESO_SEM_DADO, ajuste.parte / 100.0, ajuste.origem)
        }

    fun kcalPorDia(de: LocalDate, ate: LocalDate): Flow<Map<LocalDate, Int>> =
        contados(de, ate).map { l -> l.groupBy { it.treino.data }.mapValues { (_, t) -> t.sumOf { it.contadas } }.filterValues { it > 0 } }

    /** Apps que ja gravaram treinos, para a pessoa escolher um. */
    val origens: Flow<List<String>> = banco.treinos().observarOrigens().map { l -> l.filter { it != Treino.MANUAL } }

    suspend fun adicionar(dia: LocalDate, tipo: TipoTreino, minutos: Int, kcal: Double?) = banco.treinos().salvar(
        Treino(UUID.randomUUID().toString(), dia, dia.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), tipo.name, minutos, kcal).paraEntidade(),
    )

    suspend fun ignorar(id: String, ignorado: Boolean) = banco.treinos().ignorar(id, ignorado)
    suspend fun apagar(id: String) = banco.treinos().apagar(id)

    /** Le os ultimos [dias] da fonte. Devolve quantos treinos novos apareceram. */
    suspend fun sincronizar(dias: Long, agora: Instant = Instant.now()): Int = umaPorVez.withLock {
        if (fonte.situacao() != SituacaoFonte.PRONTA) return 0
        val de = agora.minus(Duration.ofDays(dias))
        val basal = (perfil.metas.first()?.taxaBasal ?: 0) / MINUTOS_DO_DIA
        // Um treino que comecou antes do periodo ja foi lido inteiro na vez anterior.
        val lidos = fonte.ler(de, agora, basal).filter { it.inicio >= de.toEpochMilli() }
        val novos = banco.treinos().trocarLidos(de.toEpochMilli(), lidos.map { it.paraEntidade() })
        preferencias.salvarLeituraTreinos(agora)
        agendarLeitura(fonte.leEmSegundoPlano())
        novos
    }

    /** Ao abrir o app. Pula se acabou de ler. Sem conexao com o relogio, nao faz nada. */
    suspend fun sincronizarSePassouTempo(agora: Instant = Instant.now()) {
        val ultima = preferencias.treinos.first().ultimaLeitura
        if (ultima != null && Duration.between(ultima, agora).abs() < ESPERA) return
        try {
            sincronizar(DIAS_AUTOMATICO, agora)
        } catch (_: FalhaLeitura) {
            // Le de novo na proxima vez.
        }
    }

    companion object {
        const val DIAS_AUTOMATICO = 7L

        /** O Health Connect so entrega os ultimos 30 dias antes da primeira permissao. */
        const val DIAS_COMPLETO = 29L
        private const val MINUTOS_DO_DIA = 1440.0
        private const val PESO_SEM_DADO = 70.0
        private val ESPERA = Duration.ofMinutes(5)
    }
}
