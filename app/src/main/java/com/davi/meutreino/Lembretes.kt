package com.davi.meutreino

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Alarmes diários do próprio celular: funcionam sem internet. */
object Lembretes {
    const val TOCAR = "com.davi.meutreino.TOCAR"
    const val FEITO = "com.davi.meutreino.FEITO"
    const val EXTRA_DIA = "dia"
    private const val CANAL = "rotina"

    private fun uri(chave: String): Uri = Uri.Builder().scheme("meutreino").authority("lembrete").appendPath(chave).build()

    fun chave(i: Intent): String? = i.data?.lastPathSegment

    private fun intencao(ctx: Context, acao: String, chave: String) =
        Intent(ctx, LembreteReceiver::class.java).setAction(acao).setData(uri(chave))

    /** Agenda o próximo toque de cada lembrete. Chamar de novo só substitui o alarme anterior. */
    fun agendar(ctx: Context, data: AppData) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val agora = LocalDateTime.now()
        data.lembretes().forEach { (chave, hora) ->
            var quando = agora.toLocalDate().atTime(parseHora(hora))
            if (!quando.isAfter(agora)) quando = quando.plusDays(1)
            val ms = quando.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val pi = PendingIntent.getBroadcast(
                ctx, 0, intencao(ctx, TOCAR, chave), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val exato = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exato) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    // Sem permissão de notificação o Android só ignora o aviso; a tela Hoje pede a permissão.
    @SuppressLint("MissingPermission")
    fun avisar(ctx: Context, chave: String, aviso: Aviso) {
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, "Rotina", NotificationManager.IMPORTANCE_HIGH)
        )
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val abrir = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), flags)
        val n = NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(R.drawable.ic_lembrete)
            .setContentTitle(aviso.titulo)
            .setContentText(aviso.texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(aviso.texto))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(abrir)
            .setAutoCancel(true)
        if (aviso.podeMarcar) {
            val feito = intencao(ctx, FEITO, chave).putExtra(EXTRA_DIA, hoje())
            n.addAction(0, "Marcar como feito", PendingIntent.getBroadcast(ctx, 0, feito, flags))
        }
        NotificationManagerCompat.from(ctx).notify(chave, 1, n.build())
    }

    fun fechar(ctx: Context, chave: String) = NotificationManagerCompat.from(ctx).cancel(chave, 1)
}

/** Recebe os alarmes, o botão "Marcar como feito" e os eventos que apagam alarmes (reinício, atualização, fuso). */
class LembreteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store.get(context)
        store.checkNewDay()
        val chave = Lembretes.chave(intent)
        when (intent.action) {
            Lembretes.TOCAR -> if (chave != null) {
                store.data.avisoPara(chave, LocalDate.now())?.let { Lembretes.avisar(context, chave, it) }
            }
            Lembretes.FEITO -> if (chave != null) {
                // Aviso de ontem não marca o dia de hoje
                if (intent.getStringExtra(Lembretes.EXTRA_DIA) == hoje()) {
                    store.update { it.marcarPeloAviso(chave, LocalDate.now()) }
                }
                Lembretes.fechar(context, chave)
                return
            }
        }
        Lembretes.agendar(context, store.data)
    }
}
