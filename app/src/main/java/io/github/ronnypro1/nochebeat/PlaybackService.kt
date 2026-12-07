package io.github.ronnypro1.nochebeat

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.audiofx.Equalizer
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * El reproductor vive aquí, no en la pantalla: por eso sigue sonando en segundo
 * plano y Android muestra los controles en la notificación y el bloqueo.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private var equalizer: Equalizer? = null
    private lateinit var saved: SharedPreferences

    // Se guarda en un campo porque Android solo sostiene estos avisos de forma débil.
    private val onSetting = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "sleep_at") applySleep()
        if (key != null && key.startsWith("eq_")) applyEqualizer()
    }

    // Temporizador para dormir: vive aquí para que funcione con la app cerrada.
    private val handler = Handler(Looper.getMainLooper())
    private val sleepNow = Runnable {
        session?.player?.pause()
        saved.edit().putLong("sleep_at", 0L).apply()
    }

    // Unos tres cuadros por segundo para las barras del widget, solo mientras suena.
    private val widgetTick = object : Runnable {
        override fun run() {
            val player = session?.player ?: return
            if (!player.isPlaying) return
            NowPlayingWidget.frame(
                this@PlaybackService, player.currentPosition,
                player.duration.coerceAtLeast(0L), Spectrum.bars(),
            )
            handler.postDelayed(this, 333L)
        }
    }

    /** Aleatorio y repetir llegan desde los botones del widget. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = session?.player
        when (intent?.action) {
            NowPlayingWidget.ACTION_SHUFFLE -> {
                if (player != null) player.shuffleModeEnabled = !player.shuffleModeEnabled
                return START_NOT_STICKY
            }
            NowPlayingWidget.ACTION_REPEAT -> {
                if (player != null) {
                    player.repeatMode = when (player.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                }
                return START_NOT_STICKY
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onCreate() {
        super.onCreate()
        saved = getSharedPreferences("nochebeat", Context.MODE_PRIVATE)
        // El audio pasa por SpectrumTap, que solo copia las muestras para el visualizador.
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf<AudioProcessor>(SpectrumTap()))
                .build()
        }
        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(AudioAttributes.DEFAULT, true) // pausa ante llamadas
            .setHandleAudioBecomingNoisy(true) // pausa al desconectar auriculares
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.repeatMode = Player.REPEAT_MODE_ALL
        attachEqualizer(player.audioSessionId)
        saved.registerOnSharedPreferenceChangeListener(onSetting)
        applySleep()
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_MEDIA_METADATA_CHANGED,
                        Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                        Player.EVENT_REPEAT_MODE_CHANGED,
                        Player.EVENT_POSITION_DISCONTINUITY,
                    )
                ) {
                    val item = player.currentMediaItem ?: return
                    NowPlayingWidget.publish(
                        this@PlaybackService,
                        item.mediaId.toLongOrNull(),
                        item.mediaMetadata.title?.toString() ?: "",
                        item.mediaMetadata.artist?.toString() ?: "",
                        player.isPlaying,
                        player.shuffleModeEnabled,
                        player.repeatMode,
                        player.currentPosition,
                        player.duration.coerceAtLeast(0L),
                    )
                    // Las barras del widget se mueven mientras suena y se detienen al parar.
                    handler.removeCallbacks(widgetTick)
                    if (player.isPlaying) handler.post(widgetTick)
                }
            }
        })
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(open)
            .setCallback(Callback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        // Si está en pausa y se cierra la app, no queda nada funcionando.
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    private fun applySleep() {
        handler.removeCallbacks(sleepNow)
        val at = saved.getLong("sleep_at", 0L)
        if (at > 0L) handler.postDelayed(sleepNow, (at - System.currentTimeMillis()).coerceAtLeast(0L))
    }

    /** Ecualizador de Android sobre el sonido de este reproductor. */
    private fun attachEqualizer(audioSession: Int) {
        equalizer?.release()
        equalizer = null
        if (audioSession == C.AUDIO_SESSION_ID_UNSET || audioSession == 0) return
        equalizer = runCatching { Equalizer(0, audioSession) }.getOrNull()
        applyEqualizer()
    }

    /** Pasa graves, medios y agudos a las bandas que tenga este teléfono. */
    private fun applyEqualizer() {
        val effect = equalizer ?: return
        runCatching {
            val on = saved.getBoolean("eq_on", false)
            effect.setEnabled(on)
            if (!on) return@runCatching
            val low = saved.getInt("eq_low", 0).toFloat()
            val mid = saved.getInt("eq_mid", 0).toFloat()
            val high = saved.getInt("eq_high", 0).toFloat()
            val range = effect.bandLevelRange // milibelios: [mínimo, máximo]
            for (band in 0 until effect.numberOfBands.toInt()) {
                val hz = effect.getCenterFreq(band.toShort()) / 1000f // viene en milihercios
                val level = (Core.equalizerGain(low, mid, high, hz) * 100).toInt()
                    .coerceIn(range[0].toInt(), range[1].toInt())
                effect.setBandLevel(band.toShort(), level.toShort())
            }
        }
    }

    override fun onDestroy() {
        saved.unregisterOnSharedPreferenceChangeListener(onSetting)
        handler.removeCallbacks(sleepNow)
        handler.removeCallbacks(widgetTick)
        equalizer?.release()
        equalizer = null
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private class Callback : MediaSession.Callback {
        /** La dirección del archivo viaja en `requestMetadata`; aquí se recupera. */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
            mediaItems.map { it.buildUpon().setUri(it.requestMetadata.mediaUri).build() }
                .toMutableList(),
        )
    }
}
