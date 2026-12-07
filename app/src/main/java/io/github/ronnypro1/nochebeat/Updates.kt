package io.github.ronnypro1.nochebeat

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

private const val LATEST = "https://api.github.com/repos/ronnypro1/nochebeat-android/releases/latest"

/** Una versión publicada en GitHub Releases. */
class Release(val version: String, val page: String, val apk: String?)

/**
 * Pregunta a GitHub cuál es la última versión publicada. No usa ninguna clave:
 * si el repositorio es privado, o no hay internet, devuelve null sin molestar.
 */
fun fetchLatest(): Release? {
    val connection = URL(LATEST).openConnection() as HttpURLConnection
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    connection.setRequestProperty("Accept", "application/vnd.github+json")
    try {
        if (connection.responseCode != 200) return null
        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        var apk: String? = null
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.getString("name").endsWith(".apk")) {
                    apk = asset.getString("browser_download_url")
                    break
                }
            }
        }
        return Release(json.getString("tag_name").removePrefix("v"), json.getString("html_url"), apk)
    } finally {
        connection.disconnect()
    }
}

fun installedVersion(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"

/** La versión nueva, o null si ya tienes la última (o no se pudo saber). */
fun checkForUpdate(context: Context): Release? =
    runCatching { fetchLatest() }.getOrNull()
        ?.takeIf { Core.isNewer(installedVersion(context), it.version) }

/**
 * Baja el APK de la versión nueva dentro de la app, sin abrir el navegador.
 * [onProgress] recibe un número de 0 a 1 (o -1 si GitHub no dice el tamaño).
 * Si la corrutina se cancela, la descarga se detiene y se borra lo bajado.
 */
suspend fun downloadApk(context: Context, release: Release, onProgress: (Float) -> Unit): File =
    withContext(Dispatchers.IO) {
        val link = release.apk ?: error("Esta versión no trae APK")
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val part = File(dir, "descarga.part")
        val target = File(dir, "NocheBeat-${release.version}.apk")
        val connection = URL(link).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        try {
            if (connection.responseCode != 200) error("GitHub respondió ${connection.responseCode}")
            val total = connection.contentLengthLong
            var done = 0L
            var last = -1
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        val percent = if (total > 0) (done * 100 / total).toInt() else -1
                        if (percent != last) {
                            last = percent
                            onProgress(if (total > 0) done.toFloat() / total else -1f)
                        }
                    }
                }
            }
            if (total > 0 && done != total) error("La descarga quedó incompleta")
            if (!part.renameTo(target)) error("No se pudo guardar el archivo")
            target
        } catch (e: Throwable) {
            part.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

/**
 * Abre el instalador de Android con el APK bajado. La primera vez Android pide
 * permitir "instalar apps desconocidas" a NocheBeat; en ese caso abre ese ajuste
 * y devuelve false (al volver, se toca Instalar otra vez).
 */
fun installApk(context: Context, file: File): Boolean {
    if (!context.packageManager.canRequestPackageInstalls()) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return false
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    context.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    return true
}
