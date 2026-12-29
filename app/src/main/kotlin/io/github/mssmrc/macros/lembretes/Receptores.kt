package io.github.mssmrc.macros.lembretes

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.mssmrc.macros.MacrosApp
import io.github.mssmrc.macros.MainActivity
import io.github.mssmrc.macros.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Toca na hora da refeicao. Se ela ja foi registrada hoje, nao incomoda. */
class LembreteReceptor : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intent: Intent) = emSegundoPlano(contexto) { app ->
        val id = intent.getLongExtra(Agendador.EXTRA_ID, 0)
        val nome = intent.getStringExtra(Agendador.EXTRA_NOME).orEmpty()
        if (id == Agendador.ID_PESO) {
            notificar(contexto, id, "Hora de se pesar", "Em jejum, uma vez por semana já basta.", null)
        } else if (app.dependencias.diario.itensDaRefeicao(LocalDate.now(), id).isEmpty()) {
            notificar(contexto, id, nome, "Toque para registrar o que você comeu.", id)
        }
        app.dependencias.lembretes.reagendar()
    }
}

/** Alarmes somem quando o celular reinicia, o app atualiza ou o fuso muda. */
class ReinicioReceptor : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intent: Intent) = emSegundoPlano(contexto) { it.dependencias.lembretes.reagendar() }
}

private fun BroadcastReceiver.emSegundoPlano(contexto: Context, tarefa: suspend (MacrosApp) -> Unit) {
    val pendente = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try { tarefa(contexto.applicationContext as MacrosApp) } finally { pendente.finish() }
    }
}

fun avisarBackupParado(contexto: Context) =
    notificar(contexto, ID_BACKUP, "O backup no Drive parou", "Abra Perfil, Backup e entre com o Google de novo.", null)

private const val ID_BACKUP = -2L
private const val CANAL = "lembretes"

private fun notificar(contexto: Context, id: Long, titulo: String, texto: String, refeicaoId: Long?) {
    val permitido = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    if (!permitido) return
    val gerente = NotificationManagerCompat.from(contexto)
    gerente.createNotificationChannel(NotificationChannel(CANAL, "Lembretes", NotificationManager.IMPORTANCE_DEFAULT))
    val abrir = Intent(contexto, MainActivity::class.java)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    refeicaoId?.let { abrir.putExtra(MainActivity.EXTRA_REGISTRAR, it) }
    gerente.notify(
        id.toInt(),
        NotificationCompat.Builder(contexto, CANAL)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(contexto, id.toInt(), abrir, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .build(),
    )
}
