package com.jrocha.hexthemes.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/** Atalhos para bateria e autostart. Nada aqui usa root ou contorna o sistema. */
object SystemSettingsHelper {

    fun isIgnoringBattery(ctx: Context) =
        ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

    /** Pede ao sistema a isenção (o usuário confirma num diálogo do Android). */
    fun requestIgnoreBattery(ctx: Context) {
        val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }.onFailure {
            ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun cn(p: String, c: String) = ComponentName(p, c)

    private val byManufacturer: Map<String, List<ComponentName>> = mapOf(
        "samsung" to listOf(
            cn("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
            cn("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity")
        ),
        "xiaomi" to listOf(cn("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        "redmi" to listOf(cn("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        "poco" to listOf(cn("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        "huawei" to listOf(cn("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
        "honor" to listOf(cn("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
        "oppo" to listOf(
            cn("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            cn("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")
        ),
        "realme" to listOf(cn("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
        "vivo" to listOf(
            cn("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            cn("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")
        ),
        "asus" to listOf(cn("com.asus.mobilemanager", "com.asus.mobilemanager.powersaver.PowerSaverSettings"))
    )

    fun manufacturer(): String = Build.MANUFACTURER.lowercase()

    /** Tenta abrir a tela de autostart do fabricante; cai nos detalhes do app se não existir. */
    fun openAutoStart(ctx: Context): Boolean {
        for (c in byManufacturer[manufacturer()].orEmpty()) {
            val ok = runCatching {
                ctx.startActivity(Intent().setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (ok) return true
        }
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return false
    }
}
