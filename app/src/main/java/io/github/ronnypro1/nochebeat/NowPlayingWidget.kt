package io.github.ronnypro1.nochebeat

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
import android.util.Size
import android.view.KeyEvent
import android.widget.RemoteViews
import android.app.PendingIntent

/**
 * Widget de la pantalla de inicio: carátula, título y botones anterior, reproducir y
 * siguiente. El servicio de reproducción lo actualiza con cada cambio.
 */
class NowPlayingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        Thread {
            try {
                for (id in ids) manager.updateAppWidget(id, build(context))
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        private const val PREFS = "nochebeat_widget"

        private fun component(context: Context) = ComponentName(context, NowPlayingWidget::class.java)

        /** El servicio avisa de qué suena; se guarda para que el widget lo recuerde. */
        fun publish(context: Context, id: Long?, title: String, artist: String, playing: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong("id", id ?: -1L)
                .putString("title", title)
                .putString("artist", artist)
                .putBoolean("playing", playing)
                .apply()
            update(context)
        }

        /** Vuelve a dibujar todos los widgets puestos en la pantalla de inicio. */
        fun update(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(component(app))
            if (ids.isEmpty()) return
            Thread {
                val views = build(app)
                for (id in ids) manager.updateAppWidget(id, views)
            }.start()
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

        private fun key(context: Context, code: Int): PendingIntent {
            val intent = Intent(Intent.ACTION_MEDIA_BUTTON)
                .setComponent(ComponentName(context, PlaybackService::class.java))
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, code))
            return PendingIntent.getService(
                context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        private fun build(context: Context): RemoteViews {
            val widget = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val settings = context.getSharedPreferences("nochebeat", Context.MODE_PRIVATE)
            val id = widget.getLong("id", -1L)
            val playing = widget.getBoolean("playing", false)
            val accent = settings.getInt("accent", Color.parseColor("#B44CFF"))
            // Con color Negro el botón sería invisible sobre el fondo oscuro: se pinta blanco.
            val button = if (luminance(accent) < 0.08) Color.WHITE else accent
            val icon = if (luminance(button) > 0.5) Color.BLACK else Color.WHITE

            val views = RemoteViews(context.packageName, R.layout.widget_now_playing)
            views.setTextViewText(R.id.widget_title, widget.getString("title", "")?.ifEmpty { null } ?: "NocheBeat")
            views.setTextViewText(R.id.widget_artist, widget.getString("artist", "")?.ifEmpty { null } ?: "Toca para abrir")
            val cover = if (id >= 0) {
                runCatching {
                    context.contentResolver.loadThumbnail(songUri(id), Size(192, 192), null)
                }.getOrNull()
            } else null
            if (cover != null) views.setImageViewBitmap(R.id.widget_cover, rounded(cover))
            else views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
            views.setInt(R.id.widget_play_bg, "setColorFilter", button)
            views.setInt(R.id.widget_play, "setColorFilter", icon)
            views.setImageViewResource(R.id.widget_play, if (playing) R.drawable.ic_pause else R.drawable.ic_play)

            views.setOnClickPendingIntent(R.id.widget_prev, key(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS))
            views.setOnClickPendingIntent(R.id.widget_play, key(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            views.setOnClickPendingIntent(R.id.widget_next, key(context, KeyEvent.KEYCODE_MEDIA_NEXT))
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            views.setOnClickPendingIntent(R.id.widget_cover, open)
            return views
        }

        private fun luminance(color: Int): Double =
            (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0

        private fun rounded(source: Bitmap): Bitmap {
            val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val radius = source.width / 5f
            Canvas(out).drawRoundRect(RectF(0f, 0f, source.width.toFloat(), source.height.toFloat()), radius, radius, paint)
            return out
        }
    }
}
