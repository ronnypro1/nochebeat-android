package io.github.ronnypro1.nochebeat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Dibuja con Canvas las imágenes de los widgets: barras, anillo, progreso y fondo. */
object WidgetArt {
    private fun px(context: Context, dp: Float) = dp * context.resources.displayMetrics.density

    fun luminance(color: Int): Double =
        (0.299 * android.graphics.Color.red(color) + 0.587 * android.graphics.Color.green(color) +
            0.114 * android.graphics.Color.blue(color)) / 255.0

    /** Con color Negro las barras no se verían sobre el fondo oscuro: se pintan blancas. */
    fun visible(accent: Int): Int = if (luminance(accent) < 0.08) android.graphics.Color.WHITE else accent

    private fun resample(values: FloatArray, n: Int): FloatArray {
        val out = FloatArray(n)
        if (values.isEmpty() || n == 0) return out
        for (i in 0 until n) {
            val position = if (n == 1) 0f else i * (values.size - 1f) / (n - 1)
            val low = position.toInt()
            val high = minOf(low + 1, values.size - 1)
            val f = position - low
            out[i] = values[low] * (1 - f) + values[high] * f
        }
        return out
    }

    private fun compose(color: Int) = androidx.compose.ui.graphics.Color(color)

    fun bars(
        context: Context, widthDp: Float, heightDp: Float, count: Int,
        values: FloatArray, accent: Int, mode: Int,
    ): Bitmap {
        val w = px(context, widthDp).toInt().coerceAtLeast(1)
        val h = px(context, heightDp).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val gap = px(context, 1.5f)
        val width = (w - gap * (count - 1)) / count
        val heights = resample(values, count)
        val color = compose(visible(accent))
        val corner = px(context, 1f)
        for (i in 0 until count) {
            val bar = max(h * heights[i], px(context, 2f))
            val left = i * (width + gap)
            val slot = (i * 47f / max(count - 1, 1)).toInt()
            val top = levelColor(mode, color, slot, 1f).toArgb()
            val bottom = levelColor(mode, color, slot, 0f).toArgb()
            paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(left, h - bar, left + width, h.toFloat(), corner, corner, paint)
        }
        return bitmap
    }

    /** Carátula redonda en el centro, rodeada de rayitas que bailan. */
    fun ring(
        context: Context, sizeDp: Float, values: FloatArray, accent: Int, mode: Int, cover: Bitmap?,
    ): Bitmap {
        val s = px(context, sizeDp).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = s / 2f
        val inner = s * 0.5f * 0.54f
        val base = inner + px(context, 4f)
        val reach = s / 2f - base - px(context, 1f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px(context, 2f)
        paint.strokeCap = Paint.Cap.ROUND
        val spokes = 48
        val heights = resample(values, spokes / 2)
        val color = compose(visible(accent))
        for (k in 0 until spokes) {
            val i = if (k < spokes / 2) k else spokes - 1 - k
            val angle = (k.toFloat() / spokes) * 2f * PI.toFloat() - PI.toFloat() / 2
            val length = px(context, 2f) + reach * heights[i]
            paint.color = levelColor(mode, color, i * 2, heights[i]).toArgb()
            canvas.drawLine(
                center + cos(angle) * base, center + sin(angle) * base,
                center + cos(angle) * (base + length), center + sin(angle) * (base + length), paint,
            )
        }
        val diameter = (inner * 2).toInt().coerceAtLeast(1)
        val path = Path().apply { addCircle(center, center, inner, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        if (cover != null) {
            val scaled = Bitmap.createScaledBitmap(cover, diameter, diameter, true)
            canvas.drawBitmap(scaled, center - inner, center - inner, null)
        } else {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.color = visible(accent)
            canvas.drawCircle(center, center, inner, fill)
        }
        canvas.restore()
        return bitmap
    }

    /** Línea fina de progreso: lo que ya sonó en el color de acento. */
    fun progress(context: Context, widthDp: Float, heightDp: Float, fraction: Float, accent: Int): Bitmap {
        val w = px(context, widthDp).toInt().coerceAtLeast(1)
        val h = px(context, heightDp).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = h / 2f
        paint.color = 0x33FFFFFF
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)
        val filled = w * fraction.coerceIn(0f, 1f)
        if (filled > 0f) {
            paint.color = visible(accent)
            canvas.drawRoundRect(RectF(0f, 0f, max(filled, h.toFloat()), h.toFloat()), radius, radius, paint)
        }
        return bitmap
    }

    /** Fondo del widget con la carátula difuminada y oscurecida. */
    fun coverBackground(context: Context, widthDp: Float, heightDp: Float, cover: Bitmap?, accent: Int): Bitmap {
        val w = px(context, widthDp).toInt().coerceAtLeast(1)
        val h = px(context, heightDp).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = px(context, 26f)
        val frame = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val path = Path().apply { addRoundRect(frame, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (cover != null) {
            // Achicar y estirar de nuevo es un desenfoque barato.
            val tiny = Bitmap.createScaledBitmap(cover, 12, 12, true)
            canvas.drawBitmap(tiny, null, Rect(0, 0, w, h), paint)
        } else {
            paint.color = visible(accent)
            canvas.drawRect(frame, paint)
        }
        paint.color = 0xCC120A1E.toInt()
        canvas.drawRect(frame, paint)
        canvas.restore()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px(context, 1f)
        paint.color = 0x33FFFFFF
        canvas.drawRoundRect(frame, radius, radius, paint)
        return bitmap
    }

    fun rounded(source: Bitmap): Bitmap {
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
