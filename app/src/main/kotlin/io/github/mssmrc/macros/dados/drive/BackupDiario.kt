package io.github.mssmrc.macros.dados.drive

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.mssmrc.macros.MacrosApp
import io.github.mssmrc.macros.lembretes.avisarBackupParado
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Copia diaria no Drive, feita pelo Android quando houver internet. */
class BackupDiario(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val drive = (applicationContext as MacrosApp).dependencias.drive
        val antes = drive.estado.first()
        if (!antes.ligado || antes.pausado) return Result.success()
        return try {
            drive.fazerBackup()
            Result.success()
        } catch (_: IOException) {
            if (runAttemptCount < TENTATIVAS) Result.retry() else Result.success()
        } catch (_: PrecisaEntrar) {
            parou()
        } catch (e: ErroDrive) {
            if (e.motivo == MotivoDrive.SEM_PERMISSAO) parou() else Result.success()
        }
    }

    /** Avisa uma vez so: nas proximas o backup ja esta marcado como pausado. */
    private fun parou(): Result { avisarBackupParado(applicationContext); return Result.success() }

    companion object {
        private const val NOME = "backup-drive"
        private const val TENTATIVAS = 4

        fun agendar(contexto: Context, ligado: Boolean) {
            val trabalhos = WorkManager.getInstance(contexto)
            if (!ligado) { trabalhos.cancelUniqueWork(NOME); return }
            val pedido = PeriodicWorkRequestBuilder<BackupDiario>(1, TimeUnit.DAYS)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .setInitialDelay(1, TimeUnit.DAYS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            trabalhos.enqueueUniquePeriodicWork(NOME, ExistingPeriodicWorkPolicy.KEEP, pedido)
        }
    }
}
