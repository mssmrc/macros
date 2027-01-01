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
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.MacrosApp
import io.github.mssmrc.macros.MainActivity
import io.github.mssmrc.macros.R
import io.github.mssmrc.macros.nucleo.agua.LembreteAgua
import io.github.mssmrc.macros.nucleo.agua.RegrasAgua
import io.github.mssmrc.macros.ui.progresso.textoResumo
import io.github.mssmrc.macros.widget.atualizarWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** Toca na hora da refeicao. Se ela ja foi registrada hoje, nao incomoda. */
class LembreteReceptor : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intent: Intent) = emSegundoPlano(contexto) { app ->
        if (intent.action == BEBI) { beberUmCopo(contexto, app.dependencias); return@emSegundoPlano }
        val id = intent.getLongExtra(Agendador.EXTRA_ID, 0)
        val nome = intent.getStringExtra(Agendador.EXTRA_NOME).orEmpty()
        if (id == Agendador.ID_PESO) {
            notificar(contexto, id, "Hora de se pesar", "Em jejum, de preferência. Se tiver uma fita, meça também a cintura e o pescoço.", id)
        } else if (id == Agendador.ID_RESUMO) {
            // Com poucos dias registrados nao ha media que preste: nao avisa.
            app.dependencias.semana.semanaPassada.first()?.let { notificar(contexto, id, "Resumo da sua semana", textoResumo(it), id) }
        } else if (id == Agendador.ID_AGUA) {
            conferirAgua(contexto, app.dependencias)
        } else if (app.dependencias.diario.itensDaRefeicao(LocalDate.now(), id).isEmpty()) {
            notificar(contexto, id, nome, "Toque para registrar o que você comeu.", id)
        }
        app.dependencias.lembretes.reagendar()
    }
}

private suspend fun conferirAgua(contexto: Context, dep: Dependencias) {
    val ajuste = dep.agua.ajuste.first()
    val bebido = dep.agua.copos(LocalDate.now()).first().sumOf { it.ml }
    if (!LembreteAgua.atrasado(bebido, ajuste, LocalTime.now())) return
    val texto = if (bebido == 0) "Você ainda não registrou água hoje. A meta é de ${RegrasAgua.texto(ajuste.metaMl)}."
    else "Até agora foram ${RegrasAgua.texto(bebido)}, de uma meta de ${RegrasAgua.texto(ajuste.metaMl)}."
    notificar(contexto, Agendador.ID_AGUA, "Hora de beber água", texto, Agendador.ID_AGUA) {
        val bebi = Intent(contexto, LembreteReceptor::class.java).setAction(BEBI)
        addAction(0, "Bebi ${RegrasAgua.texto(ajuste.copoMl)}", PendingIntent.getBroadcast(contexto, 0, bebi, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        // O aviso seguinte vem em tres horas; este ja nao ajuda.
        setTimeoutAfter(3 * 60 * 60 * 1000L)
    }
}

/** Botao do aviso de agua: soma um copo sem abrir o app. */
private suspend fun beberUmCopo(contexto: Context, dep: Dependencias) {
    dep.agua.beber(LocalDate.now(), dep.agua.ajuste.first().copoMl)
    NotificationManagerCompat.from(contexto).cancel(Agendador.ID_AGUA.toInt())
    atualizarWidgets(contexto)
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
private const val BEBI = "io.github.mssmrc.macros.BEBI"
private const val CANAL = "lembretes"

/** [abrirEm]: refeicao a registrar ou um dos ids do [Agendador]; nulo so abre o app. */
private fun notificar(contexto: Context, id: Long, titulo: String, texto: String, abrirEm: Long?, completar: NotificationCompat.Builder.() -> Unit = {}) {
    val permitido = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    if (!permitido) return
    val gerente = NotificationManagerCompat.from(contexto)
    gerente.createNotificationChannel(NotificationChannel(CANAL, "Lembretes", NotificationManager.IMPORTANCE_DEFAULT))
    val abrir = Intent(contexto, MainActivity::class.java)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    abrirEm?.let { abrir.putExtra(MainActivity.EXTRA_REGISTRAR, it) }
    gerente.notify(
        id.toInt(),
        NotificationCompat.Builder(contexto, CANAL)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(contexto, id.toInt(), abrir, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .apply(completar)
            .build(),
    )
}
