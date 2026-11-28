package com.jrocha.hexthemes.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jrocha.hexthemes.data.AppPrefs

/** Reinicia o serviço após o boot, apenas se o usuário ativou a opção. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && AppPrefs(ctx).keepAlive) {
            runCatching { KeepAliveService.start(ctx) }
        }
    }
}
