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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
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

val VisualShapes = listOf(tk("Barras"), tk("Bloques"), tk("Anillo"))
val VisualColors = listOf(tk("Mi color"), tk("Degradado"), tk("Arcoíris"), tk("Por altura"))
const val RING = 2

private const val SLOTS = 48
private val Green = Color(0xFF3DFFA0)
private val Cyan = Color(0xFF35D6FF)
private val Purple = Color(0xFFA04BFF)

/** Las 24 alturas del análisis, repartidas en 48 barras más finas. */
private fun FloatArray.slots(): FloatArray {
    val out = FloatArray(SLOTS)
    if (isEmpty()) return out
    for (i in 0 until SLOTS) {
        val position = i * (size - 1f) / (SLOTS - 1)
        val low = position.toInt()
        val high = minOf(low + 1, size - 1)
        val f = position - low
        out[i] = this[low] * (1 - f) + this[high] * f
    }
    return out
}

/** Color neón que recorre el arco de cian a rosa según la posición (0 a 1). */
internal fun spectrumColor(t: Float): Color = Color.hsv(190f + 150f * t, 0.75f, 1f)

/** Color de un punto de la barra: f va de 0 (abajo) a 1 (arriba). */
internal fun levelColor(mode: Int, accent: Color, i: Int, f: Float): Color = when (mode) {
    0 -> accent
    1 -> lerp(lerp(accent, Color.Black, 0.45f), lerp(accent, Color.White, 0.55f), f)
    2 -> spectrumColor(i / (SLOTS - 1f))
    else -> if (f < 0.5f) lerp(Green, Cyan, f * 2) else lerp(Cyan, Purple, (f - 0.5f) * 2)
}

/**
 * Barras finas y pegadas, con un puntito que cae despacio sobre cada una. La forma
 * (barras o bloques) y el color se eligen en Ajustes.
 */
@Composable
fun Visualizer(bars: State<FloatArray>, modifier: Modifier = Modifier, shape: Int = 0, colorMode: Int = 1) {
    val accent = Accent
    val peaks = remember { FloatArray(SLOTS) }
    Canvas(modifier) {
        val values = bars.value.slots()
        val gap = 1.5.dp.toPx()
        val width = (size.width - gap * (SLOTS - 1)) / SLOTS
        val brush = when (colorMode) {
            0 -> SolidColor(accent)
            2 -> null
            else -> Brush.verticalGradient(
                listOf(1f, 0.5f, 0f).map { levelColor(colorMode, accent, 0, it) },
                startY = 0f,
                endY = size.height,
            )
        }
        for (i in 0 until SLOTS) {
            val value = values[i]
            peaks[i] = max(value, peaks[i] - 0.012f)
            val left = i * (width + gap)
            val height = max(size.height * value, 2.dp.toPx())
            if (shape == 1) {
                val block = 4.dp.toPx()
                val step = block + 2.dp.toPx()
                val count = (height / step).toInt()
                for (k in 0 until count) {
                    drawRect(
                        levelColor(colorMode, accent, i, k * step / size.height),
                        Offset(left, size.height - (k + 1) * step + 2.dp.toPx()),
                        Size(width, block),
                    )
                }
            } else {
                val corner = CornerRadius(1.dp.toPx())
                if (brush != null) {
                    drawRoundRect(brush, Offset(left, size.height - height), Size(width, height), corner)
                } else {
                    drawRoundRect(spectrumColor(i / (SLOTS - 1f)), Offset(left, size.height - height),
                        Size(width, height), corner)
                }
            }
            drawRect(
                Color.White.copy(alpha = 0.9f),
                Offset(left, size.height - peaks[i] * size.height - 4.dp.toPx()),
                Size(width, 2.dp.toPx()),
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

/** Carátula redonda y más pequeña, rodeada por un anillo de rayitas finas que bailan con el sonido. */
@Composable
fun RingCover(id: Long?, side: Dp, bars: State<FloatArray>, colorMode: Int) {
    val inner = side * 0.58f
    val accent = Accent
    Box(Modifier.size(side), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val values = bars.value.slots()
            val spokes = SLOTS * 2
            val center = Offset(size.width / 2, size.height / 2)
            val base = inner.toPx() / 2 + 8.dp.toPx()
            val reach = size.minDimension / 2 - base
            for (k in 0 until spokes) {
                // Espejo: los graves arriba y los agudos abajo, igual a los dos lados.
                val i = if (k < SLOTS) k else spokes - 1 - k
                val value = values[i]
                val angle = (k.toFloat() / spokes) * 2f * PI.toFloat() - PI.toFloat() / 2
                val length = (2.dp.toPx() + reach * value).coerceAtMost(reach)
                val from = Offset(center.x + cos(angle) * base, center.y + sin(angle) * base)
                val to = Offset(
                    center.x + cos(angle) * (base + length),
                    center.y + sin(angle) * (base + length),
                )
                drawLine(levelColor(colorMode, accent, i, value), from, to,
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        AnimatedCover(id, inner, round = true)
    }
}
