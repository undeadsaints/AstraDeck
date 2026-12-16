package com.astradeck.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Hands a verified APK to Android's own package installer. Astra never
 * performs a silent install; the system confirmation sheet stays in control.
 */
object ApkInstaller {
    const val APK_MIME = "application/vnd.android.package-archive"

    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun permissionIntent(context: Context): Intent =
        Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun install(context: Context, file: File): Result<Unit> {
        if (!file.isFile) return Result.failure(IllegalStateException("APK file is missing"))
        if (!canInstall(context)) {
            return Result.failure(
                IllegalStateException(
                    "Android has not allowed Astra to install unknown apps. Open the install permission and try again.",
                ),
            )
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.files",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }
    }
}
