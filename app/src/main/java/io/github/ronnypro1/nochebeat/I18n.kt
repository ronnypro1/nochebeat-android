package io.github.ronnypro1.nochebeat

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Idioma de la app. El texto base está en español y [English] trae su traducción.
 * [mode] es un estado de Compose: al cambiarlo en Ajustes, toda la pantalla se vuelve
 * a dibujar al instante, sin reiniciar la app.
 */
object I18n {
    const val AUTO = 0
    const val SPANISH = 1
    const val ENGLISH = 2

    /** 0 automático (el idioma del teléfono), 1 español, 2 English. */
    var mode by mutableIntStateOf(AUTO)

    /** En automático: español si el teléfono está en español, y English en cualquier otro caso. */
    val english: Boolean
        get() = when (mode) {
            SPANISH -> false
            ENGLISH -> true
            else -> Locale.getDefault().language != "es"
        }

    /**
     * Lee el idioma guardado. Lo usan el widget y el servicio, que pueden arrancar
     * sin que la pantalla principal exista todavía.
     */
    fun load(context: Context) {
        mode = context.getSharedPreferences("nochebeat", Context.MODE_PRIVATE).getInt("language", AUTO)
    }
}

/** Opciones del selector "Idioma / Language" de Ajustes (el orden coincide con [I18n.mode]). */
val LanguageNames = listOf(tk("Automático"), "Español", "English")

/** Traduce un texto escrito en español al idioma elegido. Si no hay traducción, queda en español. */
fun t(es: String): String = if (I18n.english) English[es] ?: es else es

/** Igual que [t], pero rellena los `%s`, `%d`… de la plantilla con [args]. */
fun t(es: String, vararg args: Any?): String = String.format(Locale.ROOT, t(es), *args)

/**
 * Marca un texto para traducir más tarde (listas que se crean una sola vez). No traduce:
 * al mostrarlo hay que usar `t(texto)`.
 */
fun tk(es: String): String = es

/** Textos que se guardan en las canciones cuando faltan datos. Se muestran con [label]. */
private val Placeholders = listOf("Sin título", "Artista desconocido", "Sin álbum", "Almacenamiento", "Varios artistas")

/** Estos también pueden llegar ya en inglés (vienen de los metadatos que lee el reproductor). */
private val MetaPlaceholders = setOf("Sin título", "Artista desconocido", "Varios artistas")

/**
 * Traduce los textos de relleno («Sin título», «Artista desconocido»…) y deja igual
 * todo lo demás: el nombre de una canción real nunca se toca.
 */
fun label(text: String): String {
    if (text.isEmpty()) return text
    for (es in Placeholders) {
        if (text == es || (es in MetaPlaceholders && text == English[es])) return t(es)
    }
    return text
}

private val English = mapOf(
    // Pestañas
    "Canciones" to "Songs",
    "Álbumes" to "Albums",
    "Carpetas" to "Folders",
    "Favoritos" to "Favorites",
    "Audios" to "Audio",
    "Listas" to "Playlists",
    "Cola" to "Queue",
    "Ecualizador" to "Equalizer",
    "Ajustes" to "Settings",

    // Relleno de las canciones
    "Sin título" to "Untitled",
    "Artista desconocido" to "Unknown artist",
    "Sin álbum" to "No album",
    "Almacenamiento" to "Storage",
    "Varios artistas" to "Various artists",

    // Mensajes de la pantalla principal
    "NocheBeat necesita permiso para ver tu música." to "NocheBeat needs permission to see your music.",
    "Dar permiso" to "Grant permission",
    "Buscando canciones…" to "Looking for songs…",
    "Toca el corazón de una canción para guardarla aquí." to "Tap the heart on a song to save it here.",
    "No hay audios de chat, grabaciones ni sonidos de TikTok." to "There are no chat audios, recordings or TikTok sounds.",
    "No se encontró música en este dispositivo." to "No music was found on this device.",

    // Radio
    "Radio" to "Radio",
    "Buscar emisora" to "Search stations",
    "Favoritas" to "Favorites",
    "Populares" to "Popular",
    "País" to "Country",
    "Todos" to "All",
    "Reguetón" to "Reggaeton",
    "Latina" to "Latin",
    "Electrónica" to "Electronic",
    "Música clásica" to "Classical",
    "Noticias" to "News",
    "Cristiana" to "Christian",
    "Ordenar favoritas" to "Reorder favorites",
    "Listo" to "Done",
    "Estás con datos móviles" to "You are on mobile data",
    "La radio gasta datos: unos 30 a 60 MB por hora. Puedes apagar este aviso en Ajustes." to "Radio uses data: about 30 to 60 MB per hour. You can turn this warning off in Settings.",
    "Escuchar igual" to "Listen anyway",
    "Buscar logos de radio en Google" to "Look up radio logos on Google",
    "Para las emisoras sin logo. Envía la dirección del sitio web de la emisora a Google." to "For stations without a logo. Sends the station's website address to Google.",
    "Avisar al usar la radio con datos móviles" to "Warn when using radio on mobile data",
    "Elegir país" to "Choose country",
    "Buscar país" to "Search country",
    "Buscando emisoras…" to "Searching stations…",
    "No se encontraron emisoras." to "No stations found.",
    "Aún no tienes emisoras favoritas. Busca una y toca el corazón." to "You have no favorite stations yet. Search for one and tap the heart.",
    "No se pudo conectar. Revisa tu internet." to "Could not connect. Check your internet.",
    "Conectando…" to "Connecting…",
    "No se pudo reproducir esta emisora. Prueba otra." to "This station could not be played. Try another.",
    "En vivo" to "Live",
    "Quitar de favoritas" to "Remove from favorites",
    "Añadir a favoritas" to "Add to favorites",

    // Aviso de versión nueva
    "Descargando %s…" to "Downloading %s…",
    "Descargando %s… %d%%" to "Downloading %s… %d%%",
    "Lista la versión %s" to "Version %s is ready",
    "No se pudo descargar" to "Download failed",
    "Hay una versión nueva: %s" to "New version available: %s",
    "Avisos de versiones nuevas" to "New version alerts",
    "NocheBeat %s está disponible" to "NocheBeat %s is available",
    "Toca para abrir la app e instalarla." to "Tap to open the app and install it.",
    "Cancelar" to "Cancel",
    "Instalar" to "Install",
    "Reintentar" to "Retry",
    "Descargar" to "Download",
    "Luego" to "Later",

    // Canciones, buscador y orden
    "Buscar canción o artista" to "Search song or artist",
    "Ordenar por" to "Sort by",
    "Título" to "Title",
    "Artista" to "Artist",
    "Recientes" to "Recent",
    "Borrar" to "Clear",

    // Menú de una canción
    "Reproducir a continuación" to "Play next",
    "Añadir a la cola" to "Add to queue",
    "Añadir a favoritos" to "Add to favorites",
    "Quitar de favoritos" to "Remove from favorites",
    "Quitar de «%s»" to "Remove from \"%s\"",
    "Añadir a «%s»" to "Add to \"%s\"",
    "Nueva lista…" to "New playlist…",
    "Eliminar del dispositivo" to "Delete from device",
    "¿Eliminar este audio?" to "Delete this audio?",
    "¿Eliminar esta canción?" to "Delete this song?",
    "Se borrará del dispositivo y no se puede deshacer." to "It will be deleted from the device and this can't be undone.",
    "Eliminar" to "Delete",
    "Eliminada: %s" to "Deleted: %s",
    "No se pudo eliminar" to "Couldn't delete",

    // Listas
    "‹ Listas" to "‹ Playlists",
    "+ Nueva lista" to "+ New playlist",
    "Nueva lista" to "New playlist",
    "Nombre" to "Name",
    "Crear" to "Create",
    "Ese nombre no sirve o ya existe" to "That name isn't valid or already exists",
    "Esta lista está vacía. Toca los tres puntos de una canción para añadirla." to "This playlist is empty. Tap a song's three dots to add it.",
    "Aún no tienes listas. Crea una o usa los tres puntos de una canción." to "You don't have any playlists yet. Create one or use a song's three dots.",
    "1 canción" to "1 song",
    "%d canciones" to "%d songs",
    "¿Borrar «%s»?" to "Delete \"%s\"?",
    "Las canciones no se borran, solo la lista." to "Songs aren't deleted, only the playlist.",

    // Álbumes y carpetas
    "‹ Álbumes" to "‹ Albums",
    "‹ Carpetas" to "‹ Folders",
    "Reproducir" to "Play",
    "Reproducir álbum" to "Play album",
    "Explorar por álbumes" to "Browse by album",

    // Cola
    "La cola está vacía. Toca una canción para empezar." to "The queue is empty. Tap a song to start.",
    "1 canción en la cola" to "1 song in the queue",
    "%d canciones en la cola" to "%d songs in the queue",

    // Reproductor
    "Toca una canción" to "Tap a song",
    "Reproduciendo" to "Now playing",
    "Cerrar" to "Close",
    "Letra" to "Lyrics",
    "Aleatorio" to "Shuffle",
    "Anterior" to "Previous",
    "Siguiente" to "Next",
    "Pausar" to "Pause",
    "No repetir" to "Don't repeat",
    "Repetir canción" to "Repeat song",
    "Repetir lista" to "Repeat list",

    // Letras
    "Buscando letra…" to "Looking for lyrics…",
    "No se encontró la letra de esta canción." to "Lyrics for this song weren't found.",
    "No se pudo buscar la letra." to "Couldn't look up the lyrics.",
    "Esta canción no trae letra." to "This song has no lyrics.",
    "Buscarla en internet" to "Look it up online",
    "Se envía el título y el artista a lrclib.net. Se puede apagar en Ajustes." to "The title and artist are sent to lrclib.net. You can turn this off in Settings.",

    // Ecualizador
    "Activar ecualizador" to "Turn on equalizer",
    "Graves" to "Bass",
    "Medios" to "Mid",
    "Agudos" to "Treble",
    "Plano" to "Flat",
    "Más graves" to "More bass",
    "Voces" to "Vocals",
    "Se aplica a todo lo que suena en NocheBeat." to "Applies to everything that plays in NocheBeat.",

    // Ajustes
    "Automático" to "Automatic",
    "Idioma / Language" to "Idioma / Language",
    "Color fijo" to "Fixed color",
    "Se usa cuando «Color según la carátula» está apagado." to "Used when \"Color from the cover\" is off.",
    "Personalizado" to "Custom",
    "Otro color…" to "Other color…",
    "Otro color" to "Other color",
    "Tono" to "Hue",
    "Intensidad" to "Saturation",
    "Brillo" to "Brightness",
    "Aceptar" to "OK",
    "Color según la carátula" to "Color from the cover",
    "Fondo" to "Background",
    "Morado" to "Purple",
    "Negro" to "Black",
    "Claro" to "Light",
    "Negro es para pantallas AMOLED. Con el fondo Claro, el color Negro es un negro de verdad." to "Black is for AMOLED screens. With the Light background, the Black color is truly black.",
    "Mostrar visualizador" to "Show visualizer",
    "Forma" to "Shape",
    "Color de las barras" to "Bar color",
    "Barras" to "Bars",
    "Bloques" to "Blocks",
    "Anillo" to "Ring",
    "Mi color" to "My color",
    "Degradado" to "Gradient",
    "Arcoíris" to "Rainbow",
    "Por altura" to "By height",
    "Widget en la pantalla de inicio" to "Home screen widget",
    "Widget activado" to "Widget enabled",
    "Widget desactivado" to "Widget disabled",
    "Añadir a la pantalla de inicio" to "Add to home screen",
    "Mantén pulsada la pantalla de inicio y elige Widgets > NocheBeat" to "Long-press the home screen and choose Widgets > NocheBeat",
    "Incluir audios y grabaciones en Canciones" to "Include audios and recordings in Songs",
    "Buscar letras en internet" to "Look up lyrics online",
    "Para las canciones que no traen letra. Envía el título y el artista a lrclib.net." to "For songs that have no lyrics. Sends the title and artist to lrclib.net.",
    "Avisar de versiones nuevas" to "Notify about new versions",
    "Versión instalada: %s" to "Installed version: %s",
    "Buscando…" to "Searching…",
    "Ya tienes la última versión (%s)" to "You have the latest version (%s)",
    "Buscar ahora" to "Check now",
    "Respaldo" to "Backup",
    "Guarda tus favoritos y listas en un archivo. Al recuperarlo se suman a lo que ya tienes." to "Save your favorites and playlists to a file. When you restore it, they're added to what you already have.",
    "Guardar respaldo" to "Save backup",
    "Recuperar respaldo" to "Restore backup",
    "Respaldo guardado" to "Backup saved",
    "No se pudo guardar" to "Couldn't save",
    "Respaldo recuperado" to "Backup restored",
    "Ese archivo no es un respaldo de NocheBeat" to "That file isn't a NocheBeat backup",
    "nochebeat-respaldo.json" to "nochebeat-backup.json",
    "Temporizador para dormir" to "Sleep timer",
    "%d min" to "%d min",
    "Apagar" to "Off",
    "La música se pausa en %d:%02d" to "Music pauses in %d:%02d",

    // Colores neón
    "Magenta" to "Magenta",
    "Rosa" to "Pink",
    "Rojo" to "Red",
    "Naranja" to "Orange",
    "Ámbar" to "Amber",
    "Amarillo" to "Yellow",
    "Lima" to "Lime",
    "Verde" to "Green",
    "Turquesa" to "Turquoise",
    "Cian" to "Cyan",
    "Azul" to "Blue",
    "Índigo" to "Indigo",
    "Violeta" to "Violet",
    "Hielo" to "Ice",

    // Widget
    "Widget añadido a la pantalla de inicio" to "Widget added to the home screen",
    "Widget quitado de la pantalla de inicio" to "Widget removed from the home screen",
    "Ya tienes el widget en la pantalla de inicio" to "The widget is already on your home screen",
    "Toca para abrir" to "Tap to open",
    "Repetir" to "Repeat",
    "Reproducir o pausar" to "Play or pause",
    "Favorito" to "Favorite",
    // Interfaces
    "Interfaz" to "Layout",
    "Actual" to "Current",
    "Clásica" to "Classic",
    "Reproductor primero" to "Player first",
    "Inicio" to "Home",
    "Reproduciendo" to "Now playing",
    "Reproducción aleatoria" to "Shuffle play",
    "Siguientes" to "Up next",
    "Más" to "More",
    "Volver" to "Back",
    "Buenos días" to "Good morning",
    "Buenas tardes" to "Good afternoon",
    "Buenas noches" to "Good evening",
    "Tus listas" to "Your playlists",
    "Crea una lista desde el menú de una canción." to "Create a playlist from a song's menu.",
    "En la tablet, «Reproductor primero» usa el panel lateral de siempre." to "On a tablet, \"Player first\" uses the usual side panel.",
)
