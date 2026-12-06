package io.github.ronnypro1.nochebeat

import android.content.Context
import android.graphics.Bitmap
import android.util.Size
import androidx.compose.ui.graphics.Color

/** Un color neón sacado de la carátula; null si no tiene o es gris u oscura. */
fun coverColor(context: Context, id: Long): Color? {
    val bitmap = context.contentResolver.loadThumbnail(songUri(id), Size(64, 64), null)
    return neonFrom(bitmap)
}

private const val SIDE = 32

fun neonFrom(bitmap: Bitmap): Color? {
    // Copia normal: con una imagen de hardware no se pueden leer los píxeles.
    val soft = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null
    val small = Bitmap.createScaledBitmap(soft, SIDE, SIDE, true)
    val pixels = IntArray(SIDE * SIDE)
    small.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
    val hsv = FloatArray(3)
    val weight = DoubleArray(12) // 12 familias de color, de 30 grados cada una
    val hue = DoubleArray(12)
    for (pixel in pixels) {
        android.graphics.Color.colorToHSV(pixel, hsv)
        if (hsv[1] < 0.25f || hsv[2] < 0.25f) continue // grises y oscuros no cuentan
        val strength = (hsv[1] * hsv[2]).toDouble().let { it * it }
        val bucket = (hsv[0] / 30f).toInt().coerceIn(0, 11)
        weight[bucket] += strength
        hue[bucket] += strength * hsv[0]
    }
    val best = weight.indices.maxByOrNull { weight[it] } ?: return null
    if (weight[best] < 25.0) return null // casi no hay color
    return Color.hsv((hue[best] / weight[best]).toFloat(), 0.7f, 1f)
}
