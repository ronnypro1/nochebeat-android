package io.github.ronnypro1.nochebeat

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Size
import android.view.KeyEvent
import android.widget.RemoteViews
import java.util.concurrent.Executors

/** Los cinco diseños de widget; solo uno está activo a la vez (se elige en Ajustes). */
abstract class BaseWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        NowPlayingWidget.refresh(context) { pending.finish() }
    }
}

class WidgetCompact : BaseWidget()
class WidgetFull : BaseWidget()
class WidgetCover : BaseWidget()
class WidgetRing : BaseWidget()
class WidgetProgress : BaseWidget()

/**
 * Lo que dibuja y actualiza el widget. El servicio de reproducción avisa de cada cambio
 * y, mientras suena, manda unos cuadros por segundo para mover las barras.
 */
object NowPlayingWidget {
    val Names = listOf("Compacto", "Completo", "Carátula", "Anillo", "Progreso")
    const val ACTION_SHUFFLE = "io.github.ronnypro1.nochebeat.SHUFFLE"
    const val ACTION_REPEAT = "io.github.ronnypro1.nochebeat.REPEAT"

    private const val PREFS = "nochebeat_widget"
    private val classes = listOf<Class<*>>(
        WidgetCompact::class.java, WidgetFull::class.java, WidgetCover::class.java,
        WidgetRing::class.java, WidgetProgress::class.java,
    )
    private val layouts = intArrayOf(
        R.layout.widget_compact, R.layout.widget_full, R.layout.widget_cover,
        R.layout.widget_ring, R.layout.widget_progress,
    )
    private val worker = Executors.newSingleThreadExecutor()

    @Volatile private var cover: Pair<Long, Bitmap>? = null
    @Volatile private var lastPosition = 0L
    @Volatile private var lastDuration = 0L
    @Volatile private var lastBars = FloatArray(0)

    private fun settings(context: Context) =
        context.getSharedPreferences("nochebeat", Context.MODE_PRIVATE)

    private fun component(context: Context, design: Int) = ComponentName(context, classes[design])

    private fun enabled(context: Context) = settings(context).getBoolean("widget_enabled", false)

    private fun design(context: Context) =
        settings(context).getInt("widget_design", 1).coerceIn(0, classes.size - 1)

    private fun ids(context: Context, design: Int): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(component(context, design))

    /**
     * Enciende el diseño elegido y apaga los demás, así solo existe uno. Si todavía no está
     * en la pantalla de inicio, Android pregunta si se pone; [onFailed] avisa si no se pudo.
     */
    fun apply(context: Context, on: Boolean, design: Int, onFailed: () -> Unit) {
        val app = context.applicationContext
        for (d in classes.indices) {
            app.packageManager.setComponentEnabledSetting(
                component(app, d),
                if (on && d == design) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        if (!on || ids(app, design).isNotEmpty()) return
        // Android tarda un instante en notar que el widget ya está disponible.
        Handler(Looper.getMainLooper()).postDelayed({
            val manager = AppWidgetManager.getInstance(app)
            val asked = Build.VERSION.SDK_INT >= 26 && manager.isRequestPinAppWidgetSupported &&
                manager.requestPinAppWidget(component(app, design), null, null)
            if (!asked) onFailed()
        }, 600L)
    }

    /** El servicio avisa de qué suena; se guarda para que el widget lo recuerde. */
    fun publish(
        context: Context, id: Long?, title: String, artist: String, playing: Boolean,
        shuffle: Boolean, repeat: Int, position: Long, duration: Long,
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("id", id ?: -1L)
            .putString("title", title)
            .putString("artist", artist)
            .putBoolean("playing", playing)
            .putBoolean("shuffle", shuffle)
            .putInt("repeat", repeat)
            .apply()
        lastPosition = position
        lastDuration = duration
        refresh(context, null)
    }

    /** Vuelve a dibujar el widget completo (textos, carátula y botones). */
    fun refresh(context: Context, done: (() -> Unit)?) {
        val app = context.applicationContext
        worker.execute {
            try {
                if (!enabled(app)) return@execute
                val d = design(app)
                val ids = ids(app, d)
                if (ids.isEmpty()) return@execute
                val views = build(app, d)
                AppWidgetManager.getInstance(app).updateAppWidget(ids, views)
            } finally {
                done?.invoke()
            }
        }
    }

    /** Un cuadro de animación: solo cambian las barras, el progreso y la hora. */
    fun frame(context: Context, position: Long, duration: Long, bars: FloatArray) {
        val app = context.applicationContext
        lastPosition = position
        lastDuration = duration
        lastBars = bars
        if (!enabled(app)) return
        val d = design(app)
        val ids = ids(app, d)
        if (ids.isEmpty()) return
        val power = app.getSystemService(PowerManager::class.java)
        if (power != null && !power.isInteractive) return // pantalla apagada: nada que mover
        worker.execute {
            val views = RemoteViews(app.packageName, layouts[d])
            drawFrame(app, views, d, playing = true)
            AppWidgetManager.getInstance(app).partiallyUpdateAppWidget(ids, views)
        }
    }

    private fun coverFor(context: Context, id: Long): Bitmap? {
        if (id < 0) return null
        cover?.let { if (it.first == id) return it.second }
        val loaded = runCatching {
            context.contentResolver.loadThumbnail(songUri(id), Size(256, 256), null)
        }.getOrNull() ?: return null
        cover = id to loaded
        return loaded
    }

    private fun drawFrame(context: Context, views: RemoteViews, design: Int, playing: Boolean) {
        val widget = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val settings = settings(context)
        val accent = settings.getInt("accent", 0xFFB44CFF.toInt())
        val mode = settings.getInt("visual_color", 1)
        // Sin música sonando las barras quedan abajo.
        val bars = if (playing) lastBars else FloatArray(0)
        val fraction = if (lastDuration > 0) lastPosition.toFloat() / lastDuration else 0f
        when (design) {
            0 -> views.setImageViewBitmap(R.id.widget_bars, WidgetArt.bars(context, 64f, 28f, 14, bars, accent, mode))
            1 -> {
                views.setImageViewBitmap(R.id.widget_bars, WidgetArt.bars(context, 190f, 44f, 30, bars, accent, mode))
                views.setImageViewBitmap(R.id.widget_progress, WidgetArt.progress(context, 300f, 6f, fraction, accent))
                views.setTextViewText(R.id.widget_time_now, clock(lastPosition))
                views.setTextViewText(R.id.widget_time_total, clock(lastDuration))
            }
            2 -> views.setImageViewBitmap(R.id.widget_bars, WidgetArt.bars(context, 300f, 52f, 40, bars, accent, 2))
            3 -> {
                val id = widget.getLong("id", -1L)
                views.setImageViewBitmap(
                    R.id.widget_bars,
                    WidgetArt.ring(context, 110f, bars, accent, mode, coverFor(context, id)),
                )
            }
            4 -> views.setImageViewBitmap(R.id.widget_progress, WidgetArt.progress(context, 300f, 6f, fraction, accent))
        }
    }

    private fun key(context: Context, code: Int): PendingIntent {
        val intent = Intent(Intent.ACTION_MEDIA_BUTTON)
            .setComponent(ComponentName(context, PlaybackService::class.java))
            .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, code))
        return PendingIntent.getService(
            context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun action(context: Context, name: String, request: Int): PendingIntent {
        val intent = Intent(name).setComponent(ComponentName(context, PlaybackService::class.java))
        return PendingIntent.getService(
            context, request, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun build(context: Context, design: Int): RemoteViews {
        val widget = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val accent = settings(context).getInt("accent", 0xFFB44CFF.toInt())
        val id = widget.getLong("id", -1L)
        val playing = widget.getBoolean("playing", false)
        val shuffle = widget.getBoolean("shuffle", false)
        val repeat = widget.getInt("repeat", 0)
        val button = WidgetArt.visible(accent)
        val icon = if (WidgetArt.luminance(button) > 0.5) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        val dim = 0xB3FFFFFF.toInt()

        val views = RemoteViews(context.packageName, layouts[design])
        views.setTextViewText(R.id.widget_title, widget.getString("title", "")?.ifEmpty { null } ?: "NocheBeat")
        if (design != 3) {
            views.setTextViewText(R.id.widget_artist, widget.getString("artist", "")?.ifEmpty { null } ?: "Toca para abrir")
        }
        val picture = coverFor(context, id)
        when (design) {
            0, 1, 4 -> {
                if (picture != null) views.setImageViewBitmap(R.id.widget_cover, WidgetArt.rounded(picture))
                else views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
            }
            2 -> views.setImageViewBitmap(R.id.widget_bg, WidgetArt.coverBackground(context, 320f, 140f, picture, accent))
        }
        views.setInt(R.id.widget_play_bg, "setColorFilter", button)
        views.setInt(R.id.widget_play, "setColorFilter", icon)
        views.setImageViewResource(R.id.widget_play, if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        views.setOnClickPendingIntent(R.id.widget_prev, key(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS))
        views.setOnClickPendingIntent(R.id.widget_play, key(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        views.setOnClickPendingIntent(R.id.widget_next, key(context, KeyEvent.KEYCODE_MEDIA_NEXT))
        if (design == 1 || design == 2) {
            views.setImageViewResource(R.id.widget_shuffle, R.drawable.ic_shuffle)
            views.setInt(R.id.widget_shuffle, "setColorFilter", if (shuffle) button else dim)
            views.setOnClickPendingIntent(R.id.widget_shuffle, action(context, ACTION_SHUFFLE, 1001))
            // 0 apagado, 1 repetir una, 2 repetir todas (como en el reproductor).
            views.setImageViewResource(
                R.id.widget_repeat,
                when (repeat) {
                    1 -> R.drawable.ic_repeat_one
                    2 -> R.drawable.ic_repeat
                    else -> R.drawable.ic_repeat_off
                },
            )
            views.setInt(R.id.widget_repeat, "setColorFilter", if (repeat != 0) button else dim)
            views.setOnClickPendingIntent(R.id.widget_repeat, action(context, ACTION_REPEAT, 1002))
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)
        drawFrame(context, views, design, playing)
        return views
    }
}
