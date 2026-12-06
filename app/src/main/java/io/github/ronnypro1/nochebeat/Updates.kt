package io.github.ronnypro1.nochebeat

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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
