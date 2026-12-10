package io.github.ronnypro1.nochebeat

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val length: Long,
    /** Carpeta y archivo: identifica la canción aunque Android cambie su número. */
    val key: String,
    /** Audio de WhatsApp, grabación o tono. */
    val voice: Boolean,
    /** Cuándo se añadió al dispositivo (segundos desde 1970). */
    val added: Long,
    /** Álbum al que pertenece (0 si no tiene). */
    val albumId: Long,
    val album: String,
    /** Carpeta donde está el archivo, por ejemplo «Music/Rock/». */
    val folder: String,
)

fun songUri(id: Long): Uri =
    ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

/** La música que Android ya tiene indexada en el dispositivo. */
fun loadSongs(context: Context): List<Song> {
    val columns = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.RELATIVE_PATH,
        MediaStore.Audio.Media.DISPLAY_NAME,
        MediaStore.Audio.Media.DATE_ADDED,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.ALBUM,
    )
    val songs = mutableListOf<Song>()
    context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        columns,
        "${MediaStore.Audio.Media.IS_MUSIC} != 0", // sin tonos ni notificaciones
        null,
        "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE",
    )?.use { cursor ->
        while (cursor.moveToNext()) {
            val artist = cursor.getString(2)
            val folder = cursor.getString(4) ?: ""
            val name = cursor.getString(5) ?: ""
            songs += Song(
                id = cursor.getLong(0),
                title = cursor.getString(1) ?: "Sin título",
                artist = if (artist == null || artist == MediaStore.UNKNOWN_STRING) {
                    "Artista desconocido"
                } else {
                    artist
                },
                length = cursor.getLong(3),
                key = folder + name,
                voice = Core.isVoiceNote(folder, name),
                added = cursor.getLong(6),
                folder = folder,
                albumId = cursor.getLong(7),
                album = cursor.getString(8)
                    ?.takeIf { it.isNotBlank() && it != MediaStore.UNKNOWN_STRING && it != "<unknown>" }
                    ?: "Sin álbum",
            )
        }
    }
    return songs
}

fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(songUri(id)).build())
    .setMediaMetadata(MediaMetadata.Builder().setTitle(label(title)).setArtist(label(artist)).build())
    .build()

/** Milisegundos como 03:25. */
fun clock(milliseconds: Long): String {
    val seconds = (milliseconds / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}
