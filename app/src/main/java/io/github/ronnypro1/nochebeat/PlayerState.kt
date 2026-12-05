package io.github.ronnypro1.nochebeat

import android.content.ComponentName
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/** Lo que la pantalla necesita saber del reproductor, y sus botones. */
class PlayerState {
    private var player: Player? = null

    var currentId by mutableStateOf<Long?>(null)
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
        newPlayer?.let(::refresh)
    }

    fun refresh(from: Player) {
        val item = from.currentMediaItem
        currentId = item?.mediaId?.toLongOrNull()
        title = item?.mediaMetadata?.title?.toString() ?: ""
        artist = item?.mediaMetadata?.artist?.toString() ?: ""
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
                        state.refresh(player)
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
