package io.github.ronnypro1.nochebeat

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject

/** Una lista de reproducción: canciones por su `key`, en orden. */
data class Playlist(val name: String, val keys: List<String>)

/** Favoritos, listas y opciones, guardados en el dispositivo. */
class Preferences(context: Context) {
    private val appContext = context.applicationContext
    private val saved = context.getSharedPreferences("nochebeat", Context.MODE_PRIVATE)

    var favorites by mutableStateOf(saved.getStringSet("favorites", null)?.toSet() ?: emptySet())
        private set

    var showVoice by mutableStateOf(saved.getBoolean("show_voice", false))
        private set

    /** Avisar cuando haya una versión nueva en GitHub. */
    var checkUpdates by mutableStateOf(saved.getBoolean("check_updates", true))
        private set

    /** La versión nueva que ya se descartó con "Luego", para no insistir. */
    var dismissedUpdate by mutableStateOf(saved.getString("dismissed_update", "") ?: "")
        private set

    /** Forma del visualizador: 0 barras, 1 bloques, 2 anillo. */
    var visualShape by mutableStateOf(saved.getInt("visual_shape", 0))
        private set

    /** Color del visualizador: 0 mi color, 1 degradado, 2 arcoíris, 3 por altura. */
    var visualColor by mutableStateOf(saved.getInt("visual_color", 1))
        private set

    /** Widget en la pantalla de inicio disponible (encendido por defecto). */
    var widgetOn by mutableStateOf(saved.getBoolean("widget_enabled", true))
        private set

    var showVisualizer by mutableStateOf(saved.getBoolean("visualizer", true))
        private set

    /** Buscar en internet la letra de las canciones que no la traen. Apagado por defecto. */
    var onlineLyrics by mutableStateOf(saved.getBoolean("online_lyrics", false))
        private set

    var equalizerOn by mutableStateOf(saved.getBoolean("eq_on", false))
        private set

    // Ganancia en decibelios, de -12 a 12. El servicio lee estos mismos valores.
    var bass by mutableIntStateOf(saved.getInt("eq_low", 0))
        private set
    var middle by mutableIntStateOf(saved.getInt("eq_mid", 0))
        private set
    var treble by mutableIntStateOf(saved.getInt("eq_high", 0))
        private set

    /** Cómo se ordenan las canciones: 0 título, 1 artista, 2 recientes. */
    var sort by mutableIntStateOf(saved.getInt("sort", 0))
        private set

    /** Hora (en milisegundos) en que se pausa la música; 0 si no hay temporizador. */
    var sleepAt by mutableLongStateOf(saved.getLong("sleep_at", 0L))
        private set

    val lastKey: String? get() = saved.getString("last_key", null)
    val lastPosition: Long get() = saved.getLong("last_pos", 0L)

    var playlists by mutableStateOf(readPlaylists())
        private set

    /** El color fijo que se eligió en Ajustes. */
    var accentChoice by mutableStateOf(Color(saved.getInt("accent", NeonColors[0].color.toArgb())))
        private set

    /** Si está activo, el color sale de la carátula de la canción que suena. */
    var coverTheme by mutableStateOf(saved.getBoolean("cover_theme", true))
        private set

    /** Idioma: 0 automático (el del teléfono), 1 español, 2 English. Cambia en vivo. */
    var language by mutableIntStateOf(saved.getInt("language", I18n.AUTO))
        private set

    /** Fondo: 0 morado, 1 negro puro (AMOLED), 2 claro. */
    var backgroundMode by mutableIntStateOf(
        saved.getInt("background_mode", if (saved.getBoolean("black_bg", false)) 1 else 0),
    )
        private set

    /** Interfaz: 0 actual, 1 clásica, 2 reproductor primero, 3 inicio con secciones. */
    var layout by mutableIntStateOf(saved.getInt("layout", 0))
        private set

    // Los favoritos también se marcan desde el widget: la app los relee al cambiar.
    private val onSaved = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "favorites") favorites = saved.getStringSet("favorites", null)?.toSet() ?: emptySet()
    }

    init {
        I18n.mode = language
        saved.registerOnSharedPreferenceChangeListener(onSaved)
        useAccent(accentChoice)
        useBlackTheme(accentChoice == Color.Black)
        useBackground(backgroundMode)
    }

    /** Emisoras de radio guardadas. */
    var radioFavorites by mutableStateOf(readStations())
        private set

    private fun readStations(): List<Station> = runCatching {
        val array = JSONArray(saved.getString("radio_favorites", "[]"))
        List(array.length()) { Station.fromJson(array.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    /** País elegido para las emisoras (código de dos letras); vacío = el del teléfono. */
    var radioCountry by mutableStateOf(saved.getString("radio_country", "") ?: "")
        private set

    fun changeRadioCountry(code: String) {
        radioCountry = code
        saved.edit().putString("radio_country", code).apply()
    }

    fun toggleStation(station: Station) {
        radioFavorites = if (radioFavorites.any { it.id == station.id }) {
            radioFavorites.filter { it.id != station.id }
        } else radioFavorites + station
        saveStations()
    }

    /** Sube (-1) o baja (+1) una emisora favorita en la lista. */
    fun moveStation(id: String, delta: Int) {
        val from = radioFavorites.indexOfFirst { it.id == id }
        val to = from + delta
        if (from < 0 || to !in radioFavorites.indices) return
        radioFavorites = radioFavorites.toMutableList().apply { add(to, removeAt(from)) }
        saveStations()
    }

    private fun saveStations() {
        saved.edit()
            .putString("radio_favorites", JSONArray(radioFavorites.map { it.toJson() }).toString())
            .apply()
    }

    /** Avisar antes de escuchar la radio con datos móviles. */
    var radioDataWarning by mutableStateOf(saved.getBoolean("radio_data_warning", true))
        private set

    fun changeRadioDataWarning(on: Boolean) {
        radioDataWarning = on
        saved.edit().putBoolean("radio_data_warning", on).apply()
    }

    /** Buscar en Google el ícono del sitio de las emisoras que no traen logo. */
    var radioGoogleLogos by mutableStateOf(saved.getBoolean("radio_google_logos", true))
        private set

    fun changeRadioGoogleLogos(on: Boolean) {
        radioGoogleLogos = on
        saved.edit().putBoolean("radio_google_logos", on).apply()
    }

    /** La última emisora que se escuchó, para dejarla lista al abrir la app. */
    val lastWasRadio: Boolean get() = saved.getBoolean("last_is_radio", false)
    val lastStation: Station?
        get() = runCatching { Station.fromJson(JSONObject(saved.getString("last_radio", "") ?: "")) }.getOrNull()

    fun saveLastStation(station: Station) {
        saved.edit().putString("last_radio", station.toJson().toString()).putBoolean("last_is_radio", true).apply()
    }

    fun toggleFavorite(key: String) {
        favorites = if (key in favorites) favorites - key else favorites + key
        saved.edit().putStringSet("favorites", favorites).apply()
    }

    /** Canciones borradas en esta sesión, para quitarlas de las listas al instante. */
    var removedIds by mutableStateOf(setOf<Long>())
        private set

    /** Olvida una canción borrada del dispositivo: favoritos, listas y pantallas. */
    fun forget(song: Song) {
        removedIds = removedIds + song.id
        if (song.key in favorites) {
            favorites = favorites - song.key
            saved.edit().putStringSet("favorites", favorites).apply()
        }
        if (playlists.any { song.key in it.keys }) {
            savePlaylists(playlists.map { it.copy(keys = it.keys - song.key) })
        }
    }

    fun changeShowVoice(show: Boolean) {
        showVoice = show
        saved.edit().putBoolean("show_voice", show).apply()
    }

    fun changeVisualShape(shape: Int) {
        visualShape = shape
        saved.edit().putInt("visual_shape", shape).apply()
    }

    fun changeVisualColor(color: Int) {
        visualColor = color
        saved.edit().putInt("visual_color", color).apply()
    }

    fun changeWidget(on: Boolean) {
        widgetOn = on
        saved.edit().putBoolean("widget_enabled", on).apply()
    }

    fun changeVisualizer(show: Boolean) {
        showVisualizer = show
        saved.edit().putBoolean("visualizer", show).apply()
    }

    fun changeOnlineLyrics(on: Boolean) {
        onlineLyrics = on
        saved.edit().putBoolean("online_lyrics", on).apply()
    }

    fun changeCheckUpdates(on: Boolean) {
        checkUpdates = on
        saved.edit().putBoolean("check_updates", on).apply()
        UpdateWorker.schedule(appContext, on)
    }

    fun dismissUpdate(version: String) {
        dismissedUpdate = version
        saved.edit().putString("dismissed_update", version).apply()
    }

    fun changeSort(value: Int) {
        sort = value
        saved.edit().putInt("sort", value).apply()
    }

    /** Pausa la música dentro de [minutes] minutos; 0 quita el temporizador. */
    fun setSleep(minutes: Int) {
        sleepAt = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        saved.edit().putLong("sleep_at", sleepAt).apply()
    }

    fun saveLast(key: String, position: Long) {
        saved.edit().putString("last_key", key).putLong("last_pos", position)
            .putBoolean("last_is_radio", false).apply()
    }

    fun changeCoverTheme(on: Boolean) {
        coverTheme = on
        saved.edit().putBoolean("cover_theme", on).apply()
    }

    /** Elegir un color fijo apaga «Color según la carátula», como en Linux. */
    fun chooseAccent(color: Color) {
        accentChoice = color // la pantalla hace la transición hacia este color
        saved.edit().putInt("accent", color.toArgb()).apply()
        useBlackTheme(color == Color.Black)
        changeCoverTheme(false)
    }

    fun changeLayout(value: Int) {
        layout = value
        saved.edit().putInt("layout", value).apply()
    }

    fun changeBackground(mode: Int) {
        backgroundMode = mode
        saved.edit().putInt("background_mode", mode).apply()
        useBackground(mode)
    }

    fun changeLanguage(mode: Int) {
        language = mode
        saved.edit().putInt("language", mode).apply()
        I18n.mode = mode
    }

    fun changeEqualizer(on: Boolean) {
        equalizerOn = on
        saved.edit().putBoolean("eq_on", on).apply()
    }

    fun changeGains(low: Int, mid: Int, high: Int) {
        bass = low.coerceIn(-12, 12)
        middle = mid.coerceIn(-12, 12)
        treble = high.coerceIn(-12, 12)
        saved.edit()
            .putInt("eq_low", bass)
            .putInt("eq_mid", middle)
            .putInt("eq_high", treble)
            .apply()
    }

    /** Crea una lista; false si el nombre está vacío o ya existe. */
    fun createPlaylist(name: String, firstKey: String? = null): Boolean {
        val clean = name.trim().take(40)
        if (clean.isEmpty() || playlists.any { it.name.equals(clean, ignoreCase = true) }) {
            return false
        }
        savePlaylists(playlists + Playlist(clean, listOfNotNull(firstKey)))
        return true
    }

    /** Favoritos y listas en un texto (JSON) para guardarlo en un archivo. */
    fun exportBackup(): String {
        val lists = JSONArray()
        for (playlist in playlists) {
            lists.put(JSONObject().put("name", playlist.name).put("songs", JSONArray(playlist.keys)))
        }
        return JSONObject()
            .put("app", "NocheBeat")
            .put("version", 1)
            .put("favorites", JSONArray(favorites.toList()))
            .put("playlists", lists)
            .toString(2)
    }

    /** Suma lo del respaldo a lo que ya hay. Devuelve false si el archivo no sirve. */
    fun importBackup(text: String): Boolean = runCatching {
        val json = JSONObject(text)
        require(json.has("favorites") || json.has("playlists"))
        val favs = json.optJSONArray("favorites")?.let { a -> List(a.length()) { a.getString(it) } }
            ?: emptyList()
        val incoming = json.optJSONArray("playlists")?.let { a ->
            List(a.length()) { i ->
                val item = a.getJSONObject(i)
                val songs = item.getJSONArray("songs")
                Playlist(item.getString("name"), List(songs.length()) { songs.getString(it) })
            }
        } ?: emptyList()
        favorites = favorites + favs
        saved.edit().putStringSet("favorites", favorites).apply()
        val merged = playlists.toMutableList()
        for (list in incoming) {
            val at = merged.indexOfFirst { it.name.equals(list.name, ignoreCase = true) }
            if (at < 0) merged += list
            else merged[at] = merged[at].copy(keys = (merged[at].keys + list.keys).distinct())
        }
        savePlaylists(merged)
    }.isSuccess

    fun deletePlaylist(name: String) {
        savePlaylists(playlists.filterNot { it.name == name })
    }

    /** Añade la canción a la lista, o la quita si ya estaba. */
    fun toggleInPlaylist(name: String, key: String) {
        savePlaylists(
            playlists.map {
                if (it.name != name) it
                else it.copy(keys = if (key in it.keys) it.keys - key else it.keys + key)
            },
        )
    }

    private fun savePlaylists(list: List<Playlist>) {
        playlists = list
        val array = JSONArray()
        for (playlist in list) {
            array.put(
                JSONObject()
                    .put("name", playlist.name)
                    .put("songs", JSONArray(playlist.keys)),
            )
        }
        saved.edit().putString("playlists", array.toString()).apply()
    }

    private fun readPlaylists(): List<Playlist> = runCatching {
        val array = JSONArray(saved.getString("playlists", "[]"))
        List(array.length()) { i ->
            val item = array.getJSONObject(i)
            val songs = item.getJSONArray("songs")
            Playlist(item.getString("name"), List(songs.length()) { songs.getString(it) })
        }
    }.getOrDefault(emptyList())
}
