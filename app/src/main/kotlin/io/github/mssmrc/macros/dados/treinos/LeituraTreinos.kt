package io.github.mssmrc.macros.dados.treinos

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.mssmrc.macros.MacrosApp
import io.github.mssmrc.macros.widget.atualizarWidgets
import java.util.concurrent.TimeUnit

/** Le os treinos de hora em hora, quando a pessoa permitiu a leitura com o app fechado. */
class LeituraTreinos(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val treinos = (applicationContext as MacrosApp).dependencias.treinos
        // Falha aqui nao incomoda: o app le de novo daqui a uma hora ou ao abrir.
        try {
            if (treinos.fonte.leEmSegundoPlano()) {
                treinos.sincronizar(TreinoRepositorio.DIAS_AUTOMATICO)
                atualizarWidgets(applicationContext)
            }
        } catch (_: FalhaLeitura) {
        }
        return Result.success()
    }

    companion object {
        private const val NOME = "leitura-treinos"

        fun agendar(contexto: Context, ligado: Boolean) {
            val trabalhos = WorkManager.getInstance(contexto)
            if (ligado) trabalhos.enqueueUniquePeriodicWork(NOME, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<LeituraTreinos>(1, TimeUnit.HOURS).build())
            else trabalhos.cancelUniqueWork(NOME)
        }
    }
}
