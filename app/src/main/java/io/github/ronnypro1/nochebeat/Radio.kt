package io.github.ronnypro1.nochebeat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.shape.RoundedCornerShape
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
import android.content.Context
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Collections
import java.util.Locale

/** Una emisora de radio por internet. */
data class Station(
    val id: String,
    val name: String,
    val url: String,
    val country: String,
    val tags: String,
    val icon: String = "",
    val site: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("url", url).put("country", country).put("tags", tags)
        .put("icon", icon).put("site", site)

    /**
     * Direcciones donde probar el logo, una por línea y por orden: la del directorio y, si se
     * permite, el ícono del sitio web de la emisora que da Google.
     */
    fun logos(allowGoogle: Boolean): String {
        val list = mutableListOf<String>()
        if (icon.isNotEmpty()) list += icon
        if (allowGoogle) {
            val host = runCatching { URL(if (site.startsWith("http")) site else "http://$site").host }.getOrNull()
            if (host != null && host.contains('.')) {
                list += "https://t1.gstatic.com/faviconV2?client=SOCIAL&type=FAVICON" +
                    "&fallback_opts=TYPE,SIZE,URL&size=128&url=" + URLEncoder.encode("http://$host", "UTF-8")
            }
        }
        return list.joinToString("\n")
    }

    companion object {
        fun fromJson(json: JSONObject) = Station(
            json.getString("id"), json.getString("name"), json.getString("url"),
            json.optString("country"), json.optString("tags"), json.optString("icon"),
            json.optString("site"),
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
    fun find(name: String, countryCode: String?, tag: String?): List<Station>? {
        val filters = StringBuilder("hidebroken=true&order=clickcount&reverse=true&limit=60")
        if (name.isNotEmpty()) filters.append("&name=").append(URLEncoder.encode(name, "UTF-8"))
        if (!countryCode.isNullOrEmpty()) filters.append("&countrycode=").append(countryCode)
        if (!tag.isNullOrEmpty()) filters.append("&tagExact=true&tag=").append(URLEncoder.encode(tag, "UTF-8"))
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
                            item.optString("favicon").takeIf { it.startsWith("http") } ?: "",
                            item.optString("homepage"),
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

private val iconCache = LruCache<String, ImageBitmap>(100)
private val failedLogos: MutableSet<String> = Collections.synchronizedSet(HashSet())

/** Baja un archivo pequeño siguiendo redirecciones (también de http a https); null si falla. */
private fun fetchBytes(start: String): ByteArray? {
    var address = start
    for (attempt in 0 until 5) {
        val connection = try {
            URL(address).openConnection() as HttpURLConnection
        } catch (_: Exception) {
            return null
        }
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) NocheBeat")
            val code = connection.responseCode
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                val next = connection.getHeaderField("Location") ?: return null
                address = URL(URL(address), next).toString()
                continue
            }
            if (code != 200) return null
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            connection.inputStream.use { input ->
                while (out.size() < 1_000_000) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                }
            }
            return out.toByteArray()
        } catch (_: Exception) {
            return null
        } finally {
            connection.disconnect()
        }
    }
    return null
}

private fun decodeLogo(bytes: ByteArray): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / sample > 256) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}

/** El logo de una dirección: primero del teléfono si ya se bajó antes, si no de internet. */
private fun loadLogo(directory: File, url: String): ImageBitmap? {
    val file = File(directory, "logo_" + Integer.toHexString(url.hashCode()))
    if (file.exists()) {
        val saved = runCatching { decodeLogo(file.readBytes()) }.getOrNull()
        if (saved != null) return saved
        file.delete()
    }
    val bytes = fetchBytes(url) ?: return null
    val image = decodeLogo(bytes) ?: return null
    runCatching {
        directory.mkdirs()
        file.writeBytes(bytes)
    }
    return image
}

/**
 * El logo de una emisora, o null mientras baja o si no hay. [url] puede traer varias
 * direcciones, una por línea: se prueba cada una hasta que alguna sirva.
 */
@Composable
fun rememberRemoteImage(url: String?): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(url?.let { iconCache.get(it) }, url) {
        if (url.isNullOrBlank()) {
            value = null
            return@produceState
        }
        val cached = iconCache.get(url)
        if (cached != null) {
            value = cached
            return@produceState
        }
        value = null
        val loaded = withContext(Dispatchers.IO) {
            val directory = File(context.cacheDir, "logos")
            url.split('\n').filter { it.isNotBlank() && it !in failedLogos }.firstNotNullOfOrNull { candidate ->
                val result = loadLogo(directory, candidate)
                if (result == null) failedLogos.add(candidate)
                result
            }
        }
        if (loaded != null) iconCache.put(url, loaded)
        value = loaded
    }
    return image
}

/** Está conectado solo por datos móviles (no por Wi-Fi). */
private fun onMobileData(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
        !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

/** Géneros del filtro: la etiqueta que usa el directorio y el nombre en español. */
private val Genres = listOf(
    "pop" to "Pop", "rock" to "Rock", "jazz" to "Jazz", "salsa" to "Salsa",
    "reggaeton" to "Reguetón", "latin" to "Latina", "electronic" to "Electrónica",
    "hip hop" to "Hip hop", "classical" to "Música clásica", "news" to "Noticias",
    "country" to "Country", "oldies" to "Oldies", "christian" to "Cristiana",
)

/** Listas de emisoras ya pedidas, guardadas en el teléfono (se pueden borrar sin problema). */
private object RadioCache {
    private const val FRESH_MS = 6 * 60 * 60 * 1000L // seis horas

    private fun file(context: Context, key: String) =
        File(File(context.cacheDir, "radio"), "list_" + Integer.toHexString(key.hashCode()))

    /** La lista guardada y si todavía es reciente; null si no hay. */
    fun read(context: Context, key: String): Pair<List<Station>, Boolean>? = runCatching {
        val json = JSONObject(file(context, key).readText())
        val array = json.getJSONArray("stations")
        val list = List(array.length()) { Station.fromJson(array.getJSONObject(it)) }
        list to (System.currentTimeMillis() - json.getLong("time") < FRESH_MS)
    }.getOrNull()

    fun write(context: Context, key: String, list: List<Station>) {
        runCatching {
            val file = file(context, key)
            file.parentFile?.mkdirs()
            file.writeText(
                JSONObject()
                    .put("time", System.currentTimeMillis())
                    .put("stations", JSONArray(list.map { it.toJson() }))
                    .toString(),
            )
        }
    }
}

private const val FAVORITES = 0
private const val POPULAR = 1
private const val COUNTRY = 2

/** Pestaña Radio: buscar emisoras por internet, guardarlas y escucharlas en vivo. */
@Composable
fun RadioScreen(state: PlayerState, preferences: Preferences) {
    var mode by rememberSaveable { mutableStateOf(if (preferences.radioFavorites.isEmpty()) POPULAR else FAVORITES) }
    var query by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Station>?>(null) }
    var offline by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    // El país elegido; si aún no eligió, el del idioma del teléfono.
    val country = preferences.radioCountry.ifEmpty { Locale.getDefault().country }
    var picking by remember { mutableStateOf(false) }
    var genre by rememberSaveable { mutableStateOf("") }
    var arranging by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Station?>(null) } // espera el permiso por datos móviles
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val searching = query.isNotBlank() || mode != FAVORITES
    val start: (Station) -> Unit = { station ->
        state.playStation(station, station.logos(preferences.radioGoogleLogos))
        preferences.saveLastStation(station)
        scope.launch(Dispatchers.IO) { RadioDirectory.registerClick(station.id) }
    }

    LaunchedEffect(mode, query, attempt, country, genre) {
        if (!searching) return@LaunchedEffect
        offline = false
        val place = if (mode == COUNTRY) country else null
        // Las listas sin texto escrito se guardan en el teléfono: salen al instante y,
        // mientras sean recientes, no se vuelven a pedir a internet.
        val key = if (query.isBlank()) "$place|$genre" else null
        val cached = key?.let { withContext(Dispatchers.IO) { RadioCache.read(context, it) } }
        found = cached?.first
        if (cached != null && cached.second) return@LaunchedEffect
        if (query.isNotBlank()) delay(500) // espera a que termine de escribir
        val list = withContext(Dispatchers.IO) { RadioDirectory.find(query.trim(), place, genre.ifEmpty { null }) }
        if (list == null) {
            if (cached == null) offline = true // si había lista guardada, se queda esa
        } else {
            found = list
            if (key != null) withContext(Dispatchers.IO) { RadioCache.write(context, key, list) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        SearchField(query, { query = it }, t("Buscar emisora"))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            Pill(t("Favoritas"), mode == FAVORITES) { mode = FAVORITES }
            Pill(t("Populares"), mode == POPULAR) { mode = POPULAR }
            Pill(countryName(country) + " ▾", mode == COUNTRY) {
                // Si ya está elegido el país, tocar de nuevo deja cambiarlo.
                if (mode == COUNTRY || country.isEmpty()) picking = true else mode = COUNTRY
            }
        }
        if (searching) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
                Pill(t("Todos"), genre.isEmpty()) { genre = "" }
                Genres.forEach { (tag, name) ->
                    Pill(t(name), genre == tag) { genre = if (genre == tag) "" else tag }
                }
            }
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
            else -> {
                val canArrange = !searching && list.size > 1
                if (canArrange) {
                    TextButton(onClick = { arranging = !arranging }) {
                        Text(if (arranging) t("Listo") else t("Ordenar favoritas"))
                    }
                }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.id }) { station ->
                        val index = list.indexOf(station)
                        StationRow(
                            station,
                            logos = station.logos(preferences.radioGoogleLogos),
                            playing = state.mediaId == "radio:" + station.id,
                            favorite = preferences.radioFavorites.any { it.id == station.id },
                            arranging = arranging && canArrange,
                            canUp = index > 0,
                            canDown = index < list.size - 1,
                            onPlay = {
                                if (preferences.radioDataWarning && onMobileData(context)) pending = station
                                else start(station)
                            },
                            onFavorite = { preferences.toggleStation(station) },
                            onMove = { delta -> preferences.moveStation(station.id, delta) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
    pending?.let { station ->
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = lerp(Base, Accent, 0.08f),
            shape = RoundedCornerShape(28.dp),
            title = { Text(t("Estás con datos móviles"), color = Soft, fontWeight = FontWeight.Bold) },
            text = {
                Text(t("La radio gasta datos: unos 30 a 60 MB por hora. Puedes apagar este aviso en Ajustes."), color = Muted)
            },
            confirmButton = {
                TextButton(onClick = { pending = null; start(station) }) { Text(t("Escuchar igual")) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(t("Cancelar")) } },
        )
    }
    if (picking) {
        CountryPicker(
            selected = country,
            onPick = { code ->
                preferences.changeRadioCountry(code)
                mode = COUNTRY
                picking = false
            },
            onClose = { picking = false },
        )
    }
}

/** Nombre del país en el idioma de la app. */
private fun countryName(code: String): String {
    if (code.isEmpty()) return t("País")
    val language = Locale.forLanguageTag(if (I18n.english) "en" else "es")
    return Locale.Builder().setRegion(code).build().getDisplayCountry(language).ifEmpty { code }
}

/** Hoja para elegir el país de las emisoras, con buscador. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountryPicker(selected: String, onPick: (String) -> Unit, onClose: () -> Unit) {
    var filter by remember { mutableStateOf("") }
    val all = remember {
        Locale.getISOCountries().map { it to countryName(it) }.filter { it.second != it.first }
            .sortedBy { it.second.lowercase() }
    }
    val shown = all.filter { it.second.contains(filter.trim(), ignoreCase = true) }
    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = lerp(Base, Accent, 0.08f),
        contentColor = Soft,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxHeight(0.8f).padding(horizontal = 16.dp)) {
            Text(t("Elegir país"), color = Soft, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                modifier = Modifier.padding(bottom = 8.dp))
            SearchField(filter, { filter = it }, t("Buscar país"))
            LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp)) {
                items(shown, key = { it.first }) { (code, name) ->
                    Text(
                        name,
                        color = if (code == selected) Accent else Soft,
                        fontWeight = if (code == selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(code) }.padding(vertical = 14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StationRow(
    station: Station,
    logos: String,
    playing: Boolean,
    favorite: Boolean,
    arranging: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onMove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().clickable(enabled = !arranging, onClick = onPlay).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val logo = rememberRemoteImage(logos.ifEmpty { null })
        Box(Modifier.padding(end = 12.dp).size(44.dp).clip(RoundedCornerShape(10.dp))) {
            if (logo != null) {
                Image(logo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Image(painterResource(R.drawable.logo), null, Modifier.fillMaxSize())
            }
        }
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
        if (arranging) {
            TextButton(onClick = { onMove(-1) }, enabled = canUp, modifier = Modifier.size(44.dp),
                contentPadding = PaddingValues(0.dp)) {
                Text("▲", color = if (canUp) Soft else Muted.copy(alpha = 0.3f))
            }
            TextButton(onClick = { onMove(1) }, enabled = canDown, modifier = Modifier.size(44.dp),
                contentPadding = PaddingValues(0.dp)) {
                Text("▼", color = if (canDown) Soft else Muted.copy(alpha = 0.3f))
            }
        } else {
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
}
