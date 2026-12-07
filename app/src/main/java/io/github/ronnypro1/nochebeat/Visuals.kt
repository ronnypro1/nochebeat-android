package io.github.ronnypro1.nochebeat

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Altura de las barras del visualizador, unas 30 veces por segundo. Quien lo use
 * debe leer `.value` al dibujar (no al componer) para no repintar toda la pantalla.
 */
@Composable
fun rememberBars(state: PlayerState, enabled: Boolean): State<FloatArray> {
    val bars = remember { mutableStateOf(FloatArray(Core.BARS)) }
    LaunchedEffect(enabled) {
        if (!enabled) {
            bars.value = FloatArray(Core.BARS)
            return@LaunchedEffect
        }
        while (true) {
            val old = bars.value
            val target = if (state.playing) Spectrum.bars() else FloatArray(Core.BARS)
            // Suben de golpe y bajan despacio, como en Linux.
            val next = FloatArray(Core.BARS) { i ->
                if (target[i] > old[i]) old[i] + (target[i] - old[i]) * 0.7f
                else max(target[i], old[i] * 0.86f)
            }
            bars.value = next
            // Sin sonido y con las barras abajo, no hace falta gastar batería.
            delay(if (!state.playing && next.all { it < 0.01f }) 300L else 33L)
        }
    }
    return bars
}

/** Energía de los graves (0 a 1), para hacer latir la carátula. */
fun bassOf(bars: FloatArray): Float = if (bars.size >= 4) bars.take(4).average().toFloat() else 0f

val VisualStyles = listOf("Barras", "Colores", "Espejo", "Anillo")
const val RING = 3

/** Color neón que recorre el arco de cian a rosa según la posición (0 a 1). */
private fun spectrumColor(t: Float): Color = Color.hsv(190f + 150f * t, 0.75f, 1f)

@Composable
fun Visualizer(bars: State<FloatArray>, modifier: Modifier = Modifier, style: Int = 0) {
    if (style != 0) {
        ColorBars(bars, modifier, mirrored = style == 2)
        return
    }
    val color = Accent
    Canvas(modifier) {
        val values = bars.value
        if (values.isEmpty()) return@Canvas
        val gap = 3.dp.toPx()
        val width = (size.width - gap * (values.size - 1)) / values.size
        val minimum = 3.dp.toPx()
        values.forEachIndexed { i, value ->
            val height = max(size.height * value, minimum)
            val bar = width * 0.62f // barras más finas, centradas en su hueco
            val left = i * (width + gap) + (width - bar) / 2
            val top = size.height - height
            // Primero un resplandor más ancho y suave, luego la barra.
            drawRoundRect(
                color = color.copy(alpha = 0.22f * value),
                topLeft = Offset(left - gap / 2, top - gap),
                size = Size(bar + gap, height + gap),
                cornerRadius = CornerRadius(bar),
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(color, color.copy(alpha = 0.35f)),
                    startY = top,
                    endY = size.height,
                ),
                topLeft = Offset(left, top),
                size = Size(bar, height),
                cornerRadius = CornerRadius(bar / 2),
            )
        }
    }
}

/** Tres barritas que bailan junto a la canción que suena. */
@Composable
fun PlayingBars(modifier: Modifier = Modifier, side: Dp = 16.dp) {
    val transition = rememberInfiniteTransition(label = "playing")
    val first by transition.animateFloat(
        0.25f, 1f,
        infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "first",
    )
    val second by transition.animateFloat(
        0.2f, 1f,
        infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
        label = "second",
    )
    val third by transition.animateFloat(
        0.3f, 1f,
        infiniteRepeatable(tween(610, easing = LinearEasing), RepeatMode.Reverse),
        label = "third",
    )
    val color = Accent
    Canvas(modifier.size(side)) {
        val width = size.width / 5
        listOf(first, second, third).forEachIndexed { i, value ->
            val height = size.height * value
            drawRoundRect(
                color = color,
                topLeft = Offset(i * 2 * width, size.height - height),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2),
            )
        }
    }
}

/** Latido suave, para el botón de reproducir mientras suena. */
@Composable
fun Modifier.pulsing(): Modifier {
    val transition = rememberInfiniteTransition(label = "pulse")
    val beat by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "beat",
    )
    return graphicsLayer {
        val scale = 1f + 0.05f * beat
        scaleX = scale
        scaleY = scale
    }
}

/** Barras de colores con un puntito que cae despacio sobre cada una; "espejo" las abre desde el centro. */
@Composable
private fun ColorBars(bars: State<FloatArray>, modifier: Modifier, mirrored: Boolean) {
    val peaks = remember { FloatArray(Core.BARS) }
    Canvas(modifier) {
        val values = bars.value
        if (values.isEmpty()) return@Canvas
        val gap = 3.dp.toPx()
        val width = (size.width - gap * (values.size - 1)) / values.size
        val dot = (width * 0.5f).coerceAtLeast(1.5.dp.toPx())
        val minimum = 3.dp.toPx()
        val room = if (mirrored) size.height / 2 else size.height
        values.forEachIndexed { i, value ->
            val color = spectrumColor(i / (values.size - 1f))
            val height = max(room * value, minimum)
            val left = i * (width + gap)
            val radius = CornerRadius(width / 2)
            if (i < peaks.size) peaks[i] = max(value, peaks[i] - 0.015f)
            val peak = max(room * (peaks.getOrElse(i) { 0f }), minimum)
            if (mirrored) {
                val mid = size.height / 2
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(color, color.copy(alpha = 0.3f), color),
                        startY = mid - height, endY = mid + height,
                    ),
                    topLeft = Offset(left, mid - height),
                    size = Size(width, height * 2),
                    cornerRadius = radius,
                )
            } else {
                val top = size.height - height
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(color, color.copy(alpha = 0.25f)),
                        startY = top, endY = size.height,
                    ),
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = radius,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = dot / 2,
                    center = Offset(left + width / 2, size.height - peak - dot * 1.2f),
                )
            }
        }
    }
}

/** Carátula redonda y más pequeña, rodeada por un anillo de rayitas que bailan con el sonido. */
@Composable
fun RingCover(id: Long?, side: Dp, bars: State<FloatArray>) {
    val inner = side * 0.58f
    Box(Modifier.size(side), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val values = bars.value
            if (values.isEmpty()) return@Canvas
            val spokes = values.size * 2
            val center = Offset(size.width / 2, size.height / 2)
            val base = inner.toPx() / 2 + 8.dp.toPx()
            val reach = size.minDimension / 2 - base
            val stroke = 3.dp.toPx()
            for (i in 0 until spokes) {
                // Espejo: los graves arriba y los agudos abajo, igual a los dos lados.
                val value = values[if (i < values.size) i else spokes - 1 - i]
                val angle = (i.toFloat() / spokes) * 2f * PI.toFloat() - PI.toFloat() / 2
                val length = (3.dp.toPx() + reach * value).coerceAtMost(reach)
                val from = Offset(center.x + cos(angle) * base, center.y + sin(angle) * base)
                val to = Offset(
                    center.x + cos(angle) * (base + length),
                    center.y + sin(angle) * (base + length),
                )
                val t = if (i < values.size) i / (values.size - 1f) else (spokes - 1 - i) / (values.size - 1f)
                drawLine(spectrumColor(t), from, to, strokeWidth = stroke, cap = StrokeCap.Round)
            }
            drawCircle(
                Color.White.copy(alpha = 0.25f),
                radius = base - 4.dp.toPx(),
                center = center,
                style = Stroke(1.5.dp.toPx()),
            )
        }
        AnimatedCover(id, inner, round = true)
    }
}
