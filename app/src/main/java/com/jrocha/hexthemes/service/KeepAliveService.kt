package com.jrocha.hexthemes.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jrocha.hexthemes.MainActivity
import com.jrocha.hexthemes.R
import android.app.PendingIntent

/** Serviço em primeiro plano opcional: mantém o app vivo e mostra o progresso da geração. */
class KeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: "Editor ativo"
        val pct = intent?.getIntExtra(EXTRA_PCT, -1) ?: -1
        val n = notification(text, pct)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else startForeground(ID, n)
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
        }
        return START_STICKY
    }

    private fun notification(text: String, pct: Int): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("JR Temas")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .apply { if (pct in 0..100) setProgress(100, pct, false) }
            .build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    companion object {
        private const val CHANNEL = "keepalive"
        private const val ID = 42
        const val ACTION_STOP = "stop"
        const val EXTRA_TEXT = "text"
        const val EXTRA_PCT = "pct"

        /** Inicia o serviço ou atualiza a notificação (pct 0..100, -1 = sem barra). */
        fun start(ctx: Context, text: String = "Editor ativo", pct: Int = -1) {
            val i = Intent(ctx, KeepAliveService::class.java)
                .putExtra(EXTRA_TEXT, text).putExtra(EXTRA_PCT, pct)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, KeepAliveService::class.java).setAction(ACTION_STOP))
        }
    }
}
