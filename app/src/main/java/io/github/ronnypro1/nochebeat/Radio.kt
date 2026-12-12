package io.github.ronnypro1.nochebeat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** Una emisora de radio por internet. */
data class Station(val id: String, val name: String, val url: String, val country: String, val tags: String) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("url", url).put("country", country).put("tags", tags)

    companion object {
        fun fromJson(json: JSONObject) = Station(
            json.getString("id"), json.getString("name"), json.getString("url"),
            json.optString("country"), json.optString("tags"),
        )
    }
}

/**
 * Directorio abierto de emisoras: radio-browser.info (gratis, sin clave). Tiene varios
 * servidores; si uno no responde se prueba el siguiente.
 */
object RadioDirectory {
    private val servers = listOf(
        "https://all.api.radio-browser.info",
        "https://de1.api.radio-browser.info",
        "https://de2.api.radio-browser.info",
        "https://fi1.api.radio-browser.info",
    )

    private fun get(path: String): String? {
        for (server in servers) {
            val connection = runCatching { URL(server + path).openConnection() as HttpURLConnection }
                .getOrNull() ?: continue
            connection.connectTimeout = 6000
            connection.readTimeout = 8000
            connection.setRequestProperty("User-Agent", "NocheBeat/Android")
            try {
                if (connection.responseCode == 200) {
                    return connection.inputStream.bufferedReader().use { it.readText() }
                }
            } catch (_: Exception) {
                // Prueba con el siguiente servidor.
            } finally {
                connection.disconnect()
            }
        }
        return null
    }

    /**
     * Busca por nombre (vacío = las más escuchadas), opcionalmente de un país
     * (código de dos letras). Devuelve null si no hubo conexión.
     */
    fun find(name: String, countryCode: String?): List<Station>? {
        val filters = StringBuilder("hidebroken=true&order=clickcount&reverse=true&limit=60")
        if (name.isNotEmpty()) filters.append("&name=").append(URLEncoder.encode(name, "UTF-8"))
        if (!countryCode.isNullOrEmpty()) filters.append("&countrycode=").append(countryCode)
        val text = get("/json/stations/search?$filters") ?: return null
        return runCatching {
            val array = JSONArray(text)
            val seen = HashSet<String>()
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val url = item.optString("url_resolved").ifEmpty { item.optString("url") }
                    val title = item.optString("name").trim()
                    if (title.isEmpty() || !url.startsWith("http")) continue
                    if (!seen.add(title.lowercase())) continue
                    add(
                        Station(
                            item.getString("stationuuid"), title, url,
                            item.optString("country"),
                            item.optString("tags").split(',').filter { it.isNotBlank() }.take(2).joinToString(", "),
                        ),
                    )
                }
            }
        }.getOrNull()
    }

    /** Cuenta una escucha, como pide el directorio. Si falla, no pasa nada. */
    fun registerClick(id: String) {
        runCatching { get("/json/url/" + URLEncoder.encode(id, "UTF-8")) }
    }
}

private const val FAVORITES = 0
private const val POPULAR = 1
private const val MY_COUNTRY = 2

/** Pestaña Radio: buscar emisoras por internet, guardarlas y escucharlas en vivo. */
@Composable
fun RadioScreen(state: PlayerState, preferences: Preferences) {
    var mode by rememberSaveable { mutableStateOf(if (preferences.radioFavorites.isEmpty()) POPULAR else FAVORITES) }
    var query by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Station>?>(null) }
    var offline by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val country = remember { Locale.getDefault().country }
    val scope = rememberCoroutineScope()
    val searching = query.isNotBlank() || mode != FAVORITES

    LaunchedEffect(mode, query, attempt) {
        if (!searching) return@LaunchedEffect
        found = null
        offline = false
        if (query.isNotBlank()) delay(500) // espera a que termine de escribir
        val list = withContext(Dispatchers.IO) {
            RadioDirectory.find(query.trim(), if (mode == MY_COUNTRY) country else null)
        }
        if (list == null) offline = true else found = list
    }

    Column(Modifier.fillMaxSize()) {
        SearchField(query, { query = it }, t("Buscar emisora"))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            Pill(t("Favoritas"), mode == FAVORITES) { mode = FAVORITES }
            Pill(t("Populares"), mode == POPULAR) { mode = POPULAR }
            if (country.isNotEmpty()) Pill(t("Mi país"), mode == MY_COUNTRY) { mode = MY_COUNTRY }
        }
        if (state.radio && state.failed) {
            Text(t("No se pudo reproducir esta emisora. Prueba otra."), color = Color(0xFFFF5C6C), fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 6.dp))
        } else if (state.radio && state.buffering) {
            Text(t("Conectando…"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
        val list = if (searching) found else preferences.radioFavorites
        when {
            offline && searching -> Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(t("No se pudo conectar. Revisa tu internet."), color = Muted, textAlign = TextAlign.Center)
                Button(onClick = { attempt++ }, modifier = Modifier.padding(top = 12.dp)) { Text(t("Reintentar")) }
            }
            list == null -> Hint(t("Buscando emisoras…"))
            list.isEmpty() -> Hint(
                if (searching) t("No se encontraron emisoras.")
                else t("Aún no tienes emisoras favoritas. Busca una y toca el corazón."),
            )
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.id }) { station ->
                    StationRow(
                        station,
                        playing = state.mediaId == "radio:" + station.id,
                        favorite = preferences.radioFavorites.any { it.id == station.id },
                        onPlay = {
                            state.playStation(station)
                            scope.launch(Dispatchers.IO) { RadioDirectory.registerClick(station.id) }
                        },
                        onFavorite = { preferences.toggleStation(station) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StationRow(
    station: Station,
    playing: Boolean,
    favorite: Boolean,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                station.name,
                color = if (playing) Accent else Soft,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val details = listOf(station.country, station.tags).filter { it.isNotBlank() }.joinToString(" · ")
            if (details.isNotEmpty()) {
                Text(details, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onFavorite, modifier = Modifier.size(44.dp)) {
            Icon(
                painterResource(if (favorite) R.drawable.ic_heart_on else R.drawable.ic_heart),
                if (favorite) t("Quitar de favoritas") else t("Añadir a favoritas"),
                Modifier.size(22.dp),
                tint = if (favorite) Accent else Muted,
            )
        }
    }
}
