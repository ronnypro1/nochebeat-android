package io.github.ronnypro1.nochebeat

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt

/** Una línea de la letra. `time` está en milisegundos, o es -1 si la letra no está sincronizada. */
class LyricLine(val time: Long, val text: String)

class Lyrics(val lines: List<LyricLine>, val synced: Boolean)

/** Lo que la pantalla puede mostrar sobre la letra de la canción que suena. */
sealed interface LyricsState {
    object Loading : LyricsState
    class Ready(val lyrics: Lyrics) : LyricsState
    /** Se buscó y no existe. */
    object Missing : LyricsState
    /** No se pudo buscar (sin internet o el servidor falló). */
    object Offline : LyricsState
    /** El archivo no trae letra y la búsqueda en internet está apagada. */
    object Disabled : LyricsState
}

private val Stamp = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
private val WordStamp = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")
private val Meta = Regex("""^\[[A-Za-z]+:.*]$""")

/** Entiende letras con tiempos (formato LRC) y letras normales. */
fun parseLyrics(raw: String): Lyrics? {
    val rows = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val synced = mutableListOf<LyricLine>()
    for (row in rows) {
        var rest = row.trim()
        val times = mutableListOf<Long>()
        while (true) {
            val match = Stamp.matchAt(rest, 0) ?: break
            val (minutes, seconds, fraction) = match.destructured
            val millis = if (fraction.isEmpty()) 0 else fraction.padEnd(3, '0').toInt()
            times += minutes.toLong() * 60_000 + seconds.toLong() * 1000 + millis
            rest = rest.substring(match.value.length)
        }
        if (times.isEmpty()) continue
        val text = rest.replace(WordStamp, "").trim()
        for (time in times) synced += LyricLine(time, text)
    }
    if (synced.isNotEmpty()) return Lyrics(synced.sortedBy { it.time }, true)

    val plain = rows.map { it.trim() }.filterNot { Meta.matches(it) }
        .dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }
    if (plain.isEmpty()) return null
    return Lyrics(plain.map { LyricLine(-1, it) }, false)
}

// ---- Letra dentro del archivo (etiqueta ID3, la de los MP3) ----

private fun InputStream.readFully(buffer: ByteArray): Int {
    var total = 0
    while (total < buffer.size) {
        val read = read(buffer, total, buffer.size - total)
        if (read < 0) break
        total += read
    }
    return total
}

private fun syncsafe(b: ByteArray, o: Int) =
    ((b[o].toInt() and 0x7F) shl 21) or ((b[o + 1].toInt() and 0x7F) shl 14) or
        ((b[o + 2].toInt() and 0x7F) shl 7) or (b[o + 3].toInt() and 0x7F)

private fun int32(b: ByteArray, o: Int) =
    ((b[o].toInt() and 0xFF) shl 24) or ((b[o + 1].toInt() and 0xFF) shl 16) or
        ((b[o + 2].toInt() and 0xFF) shl 8) or (b[o + 3].toInt() and 0xFF)

private fun id3Lyrics(input: InputStream): String? {
    val header = ByteArray(10)
    if (input.readFully(header) != 10) return null
    if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
        return null
    }
    val version = header[3].toInt()
    if (version != 3 && version != 4) return null
    val size = syncsafe(header, 6)
    if (size <= 0 || size > 4_000_000) return null
    val tag = ByteArray(size)
    if (input.readFully(tag) != size) return null

    var pos = 0
    if (header[5].toInt() and 0x40 != 0 && size >= 4) { // cabecera extendida
        pos = if (version == 4) syncsafe(tag, 0) else int32(tag, 0) + 4
    }
    while (pos >= 0 && pos + 10 <= size && tag[pos] != 0.toByte()) {
        val id = String(tag, pos, 4, Charsets.ISO_8859_1)
        val length = if (version == 4) syncsafe(tag, pos + 4) else int32(tag, pos + 4)
        val start = pos + 10
        if (length <= 0 || start + length > size) break
        if (id == "USLT") decodeUslt(tag, start, start + length)?.let { return it }
        pos = start + length
    }
    return null
}

private fun decodeUslt(tag: ByteArray, start: Int, end: Int): String? {
    if (end - start < 5) return null
    val encoding = tag[start].toInt()
    var i = start + 4 // se salta la codificación y el idioma
    if (encoding == 1 || encoding == 2) {
        while (i + 1 < end && !(tag[i] == 0.toByte() && tag[i + 1] == 0.toByte())) i += 2
        i += 2
    } else {
        while (i < end && tag[i] != 0.toByte()) i++
        i += 1
    }
    if (i >= end) return null
    val charset: Charset = when (encoding) {
        0 -> Charsets.ISO_8859_1
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        else -> Charsets.UTF_8
    }
    val text = String(tag, i, end - i, charset).trim { it == '\u0000' || it.isWhitespace() }
    return text.ifEmpty { null }
}

private fun embeddedLyrics(context: Context, song: Song): String? =
    try {
        context.contentResolver.openInputStream(songUri(song.id))?.use { id3Lyrics(it) }
    } catch (e: Exception) {
        null
    }

// ---- Búsqueda en internet (LRCLIB) ----

private const val LRCLIB = "https://lrclib.net/api"

private sealed interface Online {
    class Found(val text: String) : Online
    object Empty : Online
    object Failed : Online
}

private fun JSONObject.text(name: String): String = if (isNull(name)) "" else optString(name)

private fun lyricsOf(item: JSONObject): String =
    item.text("syncedLyrics").ifBlank { item.text("plainLyrics") }

/** Devuelve el texto, o null si el servidor dice que no existe. */
private fun httpGet(url: String, agent: String): String? {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    connection.setRequestProperty("User-Agent", agent)
    try {
        return when (connection.responseCode) {
            200 -> connection.inputStream.bufferedReader().use { it.readText() }
            404 -> null
            else -> throw IOException("HTTP ${connection.responseCode}")
        }
    } finally {
        connection.disconnect()
    }
}

private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

private fun fetchOnline(song: Song, agent: String): Online =
    try {
        val seconds = (song.length / 1000.0).roundToInt()
        val knownArtist = !song.artist.startsWith("Artista desconocido")
        var found = ""
        if (knownArtist) {
            val exact = buildString {
                append("$LRCLIB/get?track_name=${encode(song.title)}&artist_name=${encode(song.artist)}")
                if (seconds > 0) append("&duration=$seconds")
            }
            httpGet(exact, agent)?.let { found = lyricsOf(JSONObject(it)) }
        }
        if (found.isBlank()) {
            val search = buildString {
                append("$LRCLIB/search?track_name=${encode(song.title)}")
                if (knownArtist) append("&artist_name=${encode(song.artist)}")
            }
            val results = JSONArray(httpGet(search, agent) ?: "[]")
            val close = (0 until results.length()).map { results.getJSONObject(it) }.filter {
                seconds <= 0 || abs(it.optDouble("duration", 0.0) - seconds) <= 3.0
            }
            val best = close.firstOrNull { it.text("syncedLyrics").isNotBlank() }
                ?: close.firstOrNull { it.text("plainLyrics").isNotBlank() }
            if (best != null) found = lyricsOf(best)
        }
        if (found.isBlank()) Online.Empty else Online.Found(found)
    } catch (e: Exception) {
        Online.Failed
    }

// ---- Caché en el teléfono: cada canción se busca una sola vez ----

private const val RETRY_MISSING = 7L * 24 * 60 * 60 * 1000

private fun cacheName(song: Song): String =
    MessageDigest.getInstance("SHA-1").digest(song.key.toByteArray())
        .joinToString("") { "%02x".format(it) }.take(24)

/**
 * La letra de una canción: primero la que trae el archivo, después la guardada
 * en el teléfono y, solo si [online] está activado, la que se busca en internet.
 */
suspend fun loadLyrics(context: Context, song: Song, online: Boolean): LyricsState =
    withContext(Dispatchers.IO) {
        embeddedLyrics(context, song)?.let { raw ->
            parseLyrics(raw)?.let { return@withContext LyricsState.Ready(it) }
        }
        val folder = File(context.filesDir, "lyrics").apply { mkdirs() }
        val name = cacheName(song)
        val saved = File(folder, "$name.txt")
        if (saved.exists()) {
            parseLyrics(saved.readText())?.let { return@withContext LyricsState.Ready(it) }
        }
        if (!online) return@withContext LyricsState.Disabled
        val none = File(folder, "$name.none")
        if (none.exists() && System.currentTimeMillis() - none.lastModified() < RETRY_MISSING) {
            return@withContext LyricsState.Missing
        }
        val agent = "NocheBeat/${installedVersion(context)} (https://github.com/ronnypro1/nochebeat-android)"
        when (val result = fetchOnline(song, agent)) {
            is Online.Found -> {
                val lyrics = parseLyrics(result.text)
                if (lyrics == null) {
                    none.writeText("")
                    LyricsState.Missing
                } else {
                    saved.writeText(result.text)
                    none.delete()
                    LyricsState.Ready(lyrics)
                }
            }
            Online.Empty -> {
                none.writeText("")
                LyricsState.Missing
            }
            Online.Failed -> LyricsState.Offline
        }
    }
