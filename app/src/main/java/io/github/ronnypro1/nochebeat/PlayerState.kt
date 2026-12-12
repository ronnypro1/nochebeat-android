package io.github.ronnypro1.nochebeat

import android.content.ComponentName
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/** Una canción de la cola de reproducción. */
class QueueItem(val mediaId: Long?, val title: String, val artist: String)

/** Lo que la pantalla necesita saber del reproductor, y sus botones. */
class PlayerState {
    private var player: Player? = null

    /** El reproductor ya está conectado. */
    var attached by mutableStateOf(false)
        private set
    var queue by mutableStateOf<List<QueueItem>>(emptyList())
        private set
    var queueIndex by mutableIntStateOf(0)
        private set

    var currentId by mutableStateOf<Long?>(null)
        private set
    /** Id del elemento que suena; las emisoras de radio empiezan con «radio:». */
    var mediaId by mutableStateOf("")
        private set
    val hasMedia: Boolean get() = mediaId.isNotEmpty()
    val radio: Boolean get() = mediaId.startsWith("radio:")
    /** Logo de la emisora que suena (vacío si no es radio o no tiene). */
    var artwork by mutableStateOf("")
        private set
    var buffering by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var title by mutableStateOf("")
        private set
    var artist by mutableStateOf("")
        private set
    var playing by mutableStateOf(false)
        private set
    var shuffle by mutableStateOf(false)
        private set

    /** Mismo número que `Mode` en Rust: 0 no, 1 lista, 3 canción. */
    var mode by mutableStateOf(1)
        private set

    fun position(): Long = player?.currentPosition ?: 0L

    fun duration(): Long = player?.duration?.coerceAtLeast(0L) ?: 0L

    fun attach(newPlayer: Player?) {
        player = newPlayer
        attached = newPlayer != null
        if (newPlayer != null) refresh(newPlayer, true)
    }

    fun refresh(from: Player, rebuildQueue: Boolean = false) {
        if (rebuildQueue) {
            queue = List(from.mediaItemCount) { i ->
                val item = from.getMediaItemAt(i)
                QueueItem(
                    item.mediaId.toLongOrNull(),
                    item.mediaMetadata.title?.toString() ?: "",
                    item.mediaMetadata.artist?.toString() ?: "",
                )
            }
        }
        queueIndex = from.currentMediaItemIndex
        val item = from.currentMediaItem
        currentId = item?.mediaId?.toLongOrNull()
        mediaId = item?.mediaId ?: ""
        // En la radio, el título de la canción llega dentro de la transmisión.
        val meta = if (radio) from.mediaMetadata else item?.mediaMetadata
        title = meta?.title?.toString() ?: ""
        artist = meta?.artist?.toString() ?: ""
        artwork = if (radio) {
            from.mediaMetadata.extras?.getString("logos") ?: from.mediaMetadata.artworkUri?.toString() ?: ""
        } else ""
        buffering = from.playWhenReady && from.playbackState == Player.STATE_BUFFERING
        failed = from.playerError != null
        playing = from.playWhenReady && from.playbackState != Player.STATE_ENDED
        shuffle = from.shuffleModeEnabled
        mode = when (from.repeatMode) {
            Player.REPEAT_MODE_OFF -> 0
            Player.REPEAT_MODE_ONE -> 3
            else -> 1
        }
    }

    fun play(songs: List<Song>, index: Int) {
        val player = player ?: return
        player.setMediaItems(songs.map { it.toMediaItem() }, index, 0L)
        player.prepare()
        player.play()
    }

    /** Pone una emisora en vivo; reemplaza la cola. */
    fun playStation(station: Station, logos: String) {
        val player = player ?: return
        player.setMediaItem(stationItem(station, logos))
        player.prepare()
        player.play()
    }

    /** Deja lista la última emisora, en pausa y sin conectarse todavía (no gasta datos). */
    fun restoreStation(station: Station, logos: String) {
        val player = player ?: return
        if (player.mediaItemCount > 0) return
        player.setMediaItem(stationItem(station, logos))
    }

    private fun stationItem(station: Station, logos: String): MediaItem {
        val metadata = MediaMetadata.Builder().setTitle(t("Radio")).setArtist(station.name)
val first = logos.lineSequence().firstOrNull { it.isNotBlank() }
        if (first != null) metadata.setArtworkUri(Uri.parse(first)) // para la notificación
        metadata.setExtras(android.os.Bundle().apply { putString("logos", logos) }) // para la app
        return MediaItem.Builder()
            .setMediaId("radio:" + station.id)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(station.url)).build())
            .setMediaMetadata(metadata.build())
            .build()
    }

    /** Deja lista la última canción, en pausa y en el segundo donde se quedó. */
    fun restore(songs: List<Song>, index: Int, position: Long) {
        val player = player ?: return
        if (player.mediaItemCount > 0) return
        player.setMediaItems(songs.map { it.toMediaItem() }, index, position)
        player.prepare()
    }

    /** Quita una canción de la cola (por ejemplo, si se borró del dispositivo). */
    fun remove(id: Long) {
        val player = player ?: return
        for (i in player.mediaItemCount - 1 downTo 0) {
            if (player.getMediaItemAt(i).mediaId == id.toString()) player.removeMediaItem(i)
        }
    }

    fun playNext(song: Song) {
        val player = player ?: return
        if (player.mediaItemCount == 0) play(listOf(song), 0)
        else player.addMediaItem(player.currentMediaItemIndex + 1, song.toMediaItem())
    }

    fun enqueue(song: Song) {
        val player = player ?: return
        if (player.mediaItemCount == 0) play(listOf(song), 0) else player.addMediaItem(song.toMediaItem())
    }

    fun jump(index: Int) {
        val player = player ?: return
        player.seekToDefaultPosition(index)
        player.play()
    }

    fun removeAt(index: Int) {
        player?.removeMediaItem(index)
    }

    fun move(from: Int, to: Int) {
        player?.moveMediaItem(from, to)
    }

    fun toggle(songs: List<Song>) {
        val player = player ?: return
        when {
            player.mediaItemCount == 0 -> if (songs.isNotEmpty()) play(songs, 0)
            player.playbackState == Player.STATE_ENDED -> {
                player.seekToDefaultPosition()
                player.play()
            }
            player.playWhenReady -> player.pause()
            else -> {
                player.prepare()
                player.play()
            }
        }
    }

    fun next() {
        player?.seekToNext()
    }

    fun previous() {
        player?.seekToPrevious()
    }

    fun seek(milliseconds: Long) {
        player?.seekTo(milliseconds)
    }

    fun toggleShuffle() {
        player?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleMode() {
        val player = player ?: return
        player.repeatMode = when (Core.nextMode(mode, false)) {
            0 -> Player.REPEAT_MODE_OFF
            3 -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_ALL
        }
    }
}

/** Conecta la pantalla con `PlaybackService` mientras esté visible. */
@Composable
fun rememberPlayerState(): PlayerState {
    val context = LocalContext.current
    val state = remember { PlayerState() }
    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            if (!future.isCancelled) {
                val controller = future.get()
                controller.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) {
                        state.refresh(player, events.contains(Player.EVENT_TIMELINE_CHANGED))
                    }
                })
                state.attach(controller)
            }
        }, context.mainExecutor)
        onDispose {
            state.attach(null)
            MediaController.releaseFuture(future)
        }
    }
    return state
}
