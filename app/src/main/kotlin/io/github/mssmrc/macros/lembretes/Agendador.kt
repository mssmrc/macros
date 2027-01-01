package io.github.mssmrc.macros.lembretes

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.mssmrc.macros.dados.DiarioRepositorio
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.nucleo.agua.LembreteAgua
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.peso.Frequencia
import io.github.mssmrc.macros.nucleo.peso.LembretePeso
import kotlinx.coroutines.flow.first
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Agenda os avisos no proprio celular, sem servidor. Cada alarme toca uma vez e, ao tocar,
 * o LembreteReceptor chama [reagendar] para o proximo dia.
 */
class Agendador(
    private val contexto: Context,
    private val diario: DiarioRepositorio,
    private val preferencias: Preferencias,
) {
    private val alarmes = contexto.getSystemService(AlarmManager::class.java)

    suspend fun reagendar(agora: ZonedDateTime = ZonedDateTime.now()) {
        diario.refeicoes.first().forEach { r ->
            val aviso = intencao(r.id, r.nome)
            if (r.lembrete && !r.arquivada) agendar(proximoHorario(agora, r), aviso) else alarmes.cancel(aviso)
        }
        val peso = intencao(ID_PESO, "")
        preferencias.lembretePeso.first()?.let { agendar(it.proximo(agora), peso) } ?: alarmes.cancel(peso)
        val resumo = intencao(ID_RESUMO, "")
        if (preferencias.avisoResumo.first()) agendar(AVISO_RESUMO.proximo(agora), resumo) else alarmes.cancel(resumo)
        val agua = intencao(ID_AGUA, "")
        if (preferencias.agua.first().lembrete) agendar(LembreteAgua.proximo(agora), agua) else alarmes.cancel(agua)
    }

    /**
     * Avisa em ate 10 minutos depois do horario. Com o celular parado ha muito tempo o Android pode atrasar mais.
     * Alarme exato exigiria uma permissao que nao vale o incomodo.
     */
    private fun agendar(quando: ZonedDateTime, aviso: PendingIntent) =
        alarmes.setWindow(AlarmManager.RTC_WAKEUP, quando.toInstant().toEpochMilli(), JANELA_MS, aviso)

    fun cancelar(refeicaoId: Long) = alarmes.cancel(intencao(refeicaoId, ""))

    private fun intencao(id: Long, nome: String) = PendingIntent.getBroadcast(
        contexto,
        id.toInt(),
        Intent(contexto, LembreteReceptor::class.java).putExtra(EXTRA_ID, id).putExtra(EXTRA_NOME, nome),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val EXTRA_ID = "refeicaoId"
        const val EXTRA_NOME = "nome"
        const val ID_PESO = -1L
        const val ID_RESUMO = -3L
        const val ID_AGUA = -4L
        /** Segunda de manha, com a semana anterior completa. */
        private val AVISO_RESUMO = LembretePeso(Frequencia.SEMANAL, diaSemana = 1, horario = "09:00")
        private const val JANELA_MS = 10 * 60 * 1000L

        fun proximoHorario(agora: ZonedDateTime, refeicao: Refeicao): ZonedDateTime {
            val hoje = agora.with(LocalTime.parse(refeicao.horario))
            return if (hoje.isAfter(agora)) hoje else hoje.plusDays(1)
        }
    }
}
