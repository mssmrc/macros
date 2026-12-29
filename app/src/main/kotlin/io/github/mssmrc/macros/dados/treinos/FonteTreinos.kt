package io.github.mssmrc.macros.dados.treinos

import android.content.Context
import android.os.RemoteException
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import io.github.mssmrc.macros.nucleo.treino.TipoTreino
import io.github.mssmrc.macros.nucleo.treino.Treino
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class SituacaoFonte { SEM_SUPORTE, PRECISA_INSTALAR, SEM_PERMISSAO, PRONTA }

/** A fonte existe, mas nao respondeu agora. */
class FalhaLeitura(causa: Throwable) : Exception(causa)

/** De onde vem os treinos medidos. Outra fonte, alem do Health Connect, so precisa destas funcoes. Todas podem lancar [FalhaLeitura]. */
interface FonteTreinos {
    val permissoes: Set<String>
    suspend fun situacao(): SituacaoFonte
    suspend fun leEmSegundoPlano(): Boolean
    /** @param basalPorMinuto desconta o repouso quando o relogio so informa o gasto total. */
    suspend fun ler(de: Instant, ate: Instant, basalPorMinuto: Double): List<Treino>
}

/** Central de saude do Android. O Zepp, o Samsung Health e outros gravam nela, e o app so le. */
class HealthConnect(private val contexto: Context) : FonteTreinos {
    private val cliente by lazy { HealthConnectClient.getOrCreate(contexto) }
    private val disponivel get() = HealthConnectClient.getSdkStatus(contexto) == HealthConnectClient.SDK_AVAILABLE

    private val essencial = HealthPermission.getReadPermission(ExerciseSessionRecord::class)

    override val permissoes: Set<String>
        get() = buildSet {
            add(essencial)
            add(HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class))
            add(HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class))
            if (disponivel && temSegundoPlano()) add(HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND)
        }

    private fun temSegundoPlano() = cliente.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
        HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    override suspend fun situacao() = protegido { when (HealthConnectClient.getSdkStatus(contexto)) {
        HealthConnectClient.SDK_AVAILABLE ->
            if (essencial in cliente.permissionController.getGrantedPermissions()) SituacaoFonte.PRONTA else SituacaoFonte.SEM_PERMISSAO
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> SituacaoFonte.PRECISA_INSTALAR
        else -> SituacaoFonte.SEM_SUPORTE
    } }

    override suspend fun leEmSegundoPlano() = protegido {
        disponivel && HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in cliente.permissionController.getGrantedPermissions()
    }

    override suspend fun ler(de: Instant, ate: Instant, basalPorMinuto: Double): List<Treino> = protegido {
        val sessoes = mutableListOf<ExerciseSessionRecord>()
        var pagina: String? = null
        do {
            val r = cliente.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(de, ate), pageToken = pagina))
            sessoes += r.records
            pagina = r.pageToken
        } while (pagina != null)
        val permitidas = cliente.permissionController.getGrantedPermissions()
        sessoes.map { s ->
            val minutos = Duration.between(s.startTime, s.endTime).toMinutes().toInt().coerceAtLeast(1)
            Treino(
                id = s.metadata.id,
                data = s.startTime.atZone(s.startZoneOffset ?: ZoneId.systemDefault()).toLocalDate(),
                inicio = s.startTime.toEpochMilli(),
                tipo = tipo(s.exerciseType).name,
                minutos = minutos,
                kcal = calorias(s, minutos, basalPorMinuto, permitidas),
                origem = s.metadata.dataOrigin.packageName,
            )
        }
    }

    /** O Health Connect lanca varios tipos de erro; as telas so precisam saber que nao deu. */
    private inline fun <T> protegido(tarefa: () -> T): T = try {
        tarefa()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RemoteException) {
        throw FalhaLeitura(e)
    } catch (e: IOException) {
        throw FalhaLeitura(e)
    } catch (e: SecurityException) {
        throw FalhaLeitura(e)
    } catch (e: IllegalStateException) {
        throw FalhaLeitura(e)
    }

    /** Relogios gravam so as ativas, so o total ou os dois. Fica o maior gasto alem do repouso. */
    private suspend fun calorias(s: ExerciseSessionRecord, minutos: Int, basalPorMinuto: Double, permitidas: Set<String>): Double? {
        val medidas = buildSet {
            if (HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in permitidas) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            if (HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) in permitidas) add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
        }
        if (medidas.isEmpty()) return null
        val r = cliente.aggregate(AggregateRequest(medidas, TimeRangeFilter.between(s.startTime, s.endTime), setOf(DataOrigin(s.metadata.dataOrigin.packageName))))
        return gastoAlemDoRepouso(
            r[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories, r[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories, minutos, basalPorMinuto,
        )
    }

    companion object {
        const val PACOTE = "com.google.android.apps.healthdata"

        internal fun gastoAlemDoRepouso(ativas: Double?, total: Double?, minutos: Int, basalPorMinuto: Double): Double? =
            listOfNotNull(ativas, total?.let { it - basalPorMinuto * minutos }).maxOrNull()?.takeIf { it > 0 }

        internal fun tipo(t: Int): TipoTreino = when (t) {
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> TipoTreino.CAMINHADA
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> TipoTreino.CORRIDA
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> TipoTreino.MUSCULACAO
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> TipoTreino.BICICLETA
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP,
            ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS, ExerciseSessionRecord.EXERCISE_TYPE_EXERCISE_CLASS -> TipoTreino.FUNCIONAL
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> TipoTreino.NATACAO
            ExerciseSessionRecord.EXERCISE_TYPE_SOCCER -> TipoTreino.FUTEBOL
            ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS, ExerciseSessionRecord.EXERCISE_TYPE_BOXING -> TipoTreino.LUTA
            ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> TipoTreino.DANCA
            ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> TipoTreino.ELIPTICO
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING, ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> TipoTreino.ESCADA
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING, ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> TipoTreino.REMO
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> TipoTreino.TRILHA
            ExerciseSessionRecord.EXERCISE_TYPE_TENNIS, ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS, ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON,
            ExerciseSessionRecord.EXERCISE_TYPE_SQUASH, ExerciseSessionRecord.EXERCISE_TYPE_RACQUETBALL -> TipoTreino.RAQUETE
            ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL -> TipoTreino.BASQUETE
            ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL -> TipoTreino.VOLEI
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA, ExerciseSessionRecord.EXERCISE_TYPE_PILATES, ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> TipoTreino.YOGA
            else -> TipoTreino.OUTRO
        }

        /** Nome do app que gravou o treino, para mostrar na tela. */
        fun nomeDoApp(pacote: String): String = APPS[pacote] ?: "Outro app"

        private val APPS = mapOf(
            "com.huami.watch.hmwatchmanager" to "Zepp",
            "com.xiaomi.hm.health" to "Zepp Life",
            "com.xiaomi.wearable" to "Mi Fitness",
            "com.mi.health" to "Mi Fitness",
            "com.sec.android.app.shealth" to "Samsung Health",
            "com.google.android.apps.fitness" to "Google Fit",
            "com.fitbit.FitbitMobile" to "Fitbit",
            "com.garmin.android.apps.connectmobile" to "Garmin Connect",
            "com.strava" to "Strava",
            "com.huawei.health" to "Huawei Health",
        )
    }
}
