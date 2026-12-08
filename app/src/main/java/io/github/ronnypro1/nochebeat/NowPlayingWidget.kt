package io.github.ronnypro1.nochebeat

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import java.util.concurrent.Executors

/**
 * Widget de la pantalla de inicio (4×2): carátula, título, artista y los botones repetir,
 * anterior, reproducir, siguiente y favorito. El fondo toma el color de la carátula.
 */
class NowPlayingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        refresh(context) { pending.finish() }
    }

    companion object {
        const val ACTION_REPEAT = "io.github.ronnypro1.nochebeat.REPEAT"
        const val ACTION_FAVORITE = "io.github.ronnypro1.nochebeat.FAVORITE"

        private const val PREFS = "nochebeat_widget"
        private val worker = Executors.newSingleThreadExecutor()

        private fun component(context: Context) = ComponentName(context, NowPlayingWidget::class.java)

        /** El servicio avisa de qué suena; se guarda para que el widget lo recuerde. */
        fun publish(context: Context, id: Long?, title: String, artist: String, playing: Boolean, repeat: Int) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong("id", id ?: -1L)
                .putString("title", title)
                .putString("artist", artist)
                .putBoolean("playing", playing)
                .putInt("repeat", repeat)
                .apply()
            refresh(context, null)
        }

        /** Vuelve a dibujar el widget (si hay alguno en la pantalla de inicio). */
        fun refresh(context: Context, done: (() -> Unit)?) {
            val app = context.applicationContext
            worker.execute {
                try {
                    val manager = AppWidgetManager.getInstance(app)
                    val ids = manager.getAppWidgetIds(component(app))
                    if (ids.isNotEmpty()) manager.updateAppWidget(ids, build(app))
                } finally {
                    done?.invoke()
                }
            }
        }

        /** Activa o desactiva el widget: apagado, desaparece de la lista de widgets. */
        fun setEnabled(context: Context, enabled: Boolean) {
            context.packageManager.setComponentEnabledSetting(
                component(context),
                if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }

        /** Pide a Android poner el widget en la pantalla de inicio (sale su aviso). */
        fun requestPin(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            return Build.VERSION.SDK_INT >= 26 && manager.isRequestPinAppWidgetSupported &&
                manager.requestPinAppWidget(component(context), null, null)
        }

        /** Corazón del widget: marca o quita de favoritos la canción que suena. */
        fun toggleFavorite(context: Context, id: Long?) {
            val app = context.applicationContext
            worker.execute {
                val key = id?.let { keyOf(app, it) } ?: return@execute
                val saved = app.getSharedPreferences("nochebeat", Context.MODE_PRIVATE)
                val favorites = saved.getStringSet("favorites", null)?.toSet() ?: emptySet()
                val next = if (key in favorites) favorites - key else favorites + key
                saved.edit().putStringSet("favorites", next).apply()
                refresh(app, null)
            }
        }

        /** Misma clave que usa la app: carpeta y archivo. */
        private fun keyOf(context: Context, id: Long): String? = runCatching {
            context.contentResolver.query(
                songUri(id),
                arrayOf(MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.DISPLAY_NAME),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) (c.getString(0) ?: "") + (c.getString(1) ?: "") else null
            }
        }.getOrNull()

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

        private fun build(context: Context): RemoteViews {
            val widget = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val settings = context.getSharedPreferences("nochebeat", Context.MODE_PRIVATE)
            val id = widget.getLong("id", -1L)
            val playing = widget.getBoolean("playing", false)
            val repeat = widget.getInt("repeat", 0)
            val accent = settings.getInt("accent", 0xFFB44CFF.toInt())
            val dim = 0x99FFFFFF.toInt()

            val picture = if (id >= 0) {
                runCatching {
                    context.contentResolver.loadThumbnail(songUri(id), Size(256, 256), null)
                }.getOrNull()
            } else null
            // Fondo oscuro teñido con el color de la carátula (o el de acento).
            val base = picture?.let { neonFrom(it)?.let { c -> c.toArgb() } }
                ?: accent
            val background = tint(if (luminance(base) < 0.05) 0xFFB44CFF.toInt() else base)

            val views = RemoteViews(context.packageName, R.layout.widget_now_playing)
            views.setTextViewText(R.id.widget_title, widget.getString("title", "")?.ifEmpty { null } ?: "NocheBeat")
            views.setTextViewText(R.id.widget_artist, widget.getString("artist", "")?.ifEmpty { null } ?: "Toca para abrir")
            if (picture != null) views.setImageViewBitmap(R.id.widget_cover, rounded(picture))
            else views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
            views.setInt(R.id.widget_bg, "setColorFilter", background)

            views.setImageViewResource(R.id.widget_play, if (playing) R.drawable.ic_pause else R.drawable.ic_play)
            views.setInt(R.id.widget_play, "setColorFilter", Color.WHITE)
            views.setInt(R.id.widget_prev, "setColorFilter", Color.WHITE)
            views.setInt(R.id.widget_next, "setColorFilter", Color.WHITE)
            // 0 apagado, 1 repetir una, 2 repetir todas (como en el reproductor).
            views.setImageViewResource(
                R.id.widget_repeat,
                when (repeat) {
                    1 -> R.drawable.ic_repeat_one
                    2 -> R.drawable.ic_repeat
                    else -> R.drawable.ic_repeat_off
                },
            )
            views.setInt(R.id.widget_repeat, "setColorFilter", if (repeat != 0) Color.WHITE else dim)
            val favorite = id >= 0 && keyOf(context, id)?.let {
                settings.getStringSet("favorites", null)?.contains(it) == true
            } == true
            views.setImageViewResource(R.id.widget_heart, if (favorite) R.drawable.ic_heart_on else R.drawable.ic_heart)
            views.setInt(R.id.widget_heart, "setColorFilter", if (favorite) Color.WHITE else dim)

            views.setOnClickPendingIntent(R.id.widget_prev, key(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS))
            views.setOnClickPendingIntent(R.id.widget_play, key(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            views.setOnClickPendingIntent(R.id.widget_next, key(context, KeyEvent.KEYCODE_MEDIA_NEXT))
            views.setOnClickPendingIntent(R.id.widget_repeat, action(context, ACTION_REPEAT, 1002))
            views.setOnClickPendingIntent(R.id.widget_heart, action(context, ACTION_FAVORITE, 1003))
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            return views
        }

        private fun luminance(color: Int): Double =
            (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0

        /** Mezcla el color con negro para un fondo oscuro que deja leer el texto blanco. */
        private fun tint(color: Int): Int {
            val keep = 0.30f
            return Color.rgb(
                (Color.red(color) * keep).toInt(),
                (Color.green(color) * keep).toInt(),
                (Color.blue(color) * keep).toInt(),
            )
        }

        private fun rounded(source: Bitmap): Bitmap {
            val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val radius = source.width / 5f
            Canvas(out).drawRoundRect(
                RectF(0f, 0f, source.width.toFloat(), source.height.toFloat()), radius, radius, paint,
            )
            return out
        }
    }
}
