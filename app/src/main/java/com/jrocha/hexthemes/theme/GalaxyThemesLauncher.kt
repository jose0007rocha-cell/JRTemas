package com.jrocha.hexthemes.theme

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

sealed class LaunchResult {
    object Launched : LaunchResult()
    object NotInstalled : LaunchResult()
    data class Failed(val reason: String) : LaunchResult()
}

/**
 * Entrega o pacote ao Galaxy Themes (com.samsung.android.themestore) por Intent.
 * Não instala nada em silêncio e não contorna as verificações da Samsung:
 * se o Galaxy Themes recusar o pacote, é ele quem mostra o erro ao usuário.
 */
object GalaxyThemesLauncher {
    const val PKG = "com.samsung.android.themestore"

    fun isInstalled(ctx: Context) = runCatching { ctx.packageManager.getPackageInfo(PKG, 0) }.isSuccess

    fun open(ctx: Context, file: File): LaunchResult {
        if (!isInstalled(ctx)) return LaunchResult.NotInstalled
        return try {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/zip")
                setPackage(PKG)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            LaunchResult.Launched
        } catch (e: ActivityNotFoundException) {
            // O Galaxy Themes não declara handler para este pacote: abre ao menos o app.
            val main = ctx.packageManager.getLaunchIntentForPackage(PKG)
            if (main != null) {
                ctx.startActivity(main.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                LaunchResult.Failed("O Galaxy Themes não abriu o pacote diretamente. Abri o app; importe o arquivo salvo por lá.")
            } else LaunchResult.Failed("Galaxy Themes indisponível.")
        } catch (e: Exception) {
            LaunchResult.Failed(e.message ?: "Erro desconhecido ao abrir o Galaxy Themes")
        }
    }

    fun share(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, "Compartilhar tema").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
