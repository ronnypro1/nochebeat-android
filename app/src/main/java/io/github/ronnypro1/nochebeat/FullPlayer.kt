package io.github.ronnypro1.nochebeat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Qué tan abierta está la pantalla grande: 0 cerrada, 1 abierta. Sigue al dedo
 * mientras se arrastra y al soltar termina de abrirse o cerrarse sola.
 */
class FullSheet(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set

    /** Distancia en píxeles que hay que arrastrar para abrirla del todo. */
    var range = 1000f

    private var job: Job? = null
    private var direction = 0f

    fun start() {
        job?.cancel()
        direction = 0f
    }

    fun drag(delta: Float) {
        progress = (progress - delta / range).coerceIn(0f, 1f)
        if (delta != 0f) direction = delta
    }

    /** Al soltar: sigue la dirección del dedo si ya avanzó un poco. */
    fun finish() {
        settle(
            when {
                direction < 0f -> progress > 0.2f
                direction > 0f -> progress > 0.8f
                else -> progress > 0.5f
            },
        )
    }

    fun open() = settle(true)

    fun close() = settle(false)

    private fun settle(open: Boolean) {
        job?.cancel()
        job = scope.launch {
            animate(progress, if (open) 1f else 0f, animationSpec = tween(260)) { value, _ ->
                progress = value
            }
        }
    }
}

/** Pantalla grande del reproductor: carátula enorme y todos los controles. */
@Composable
fun FullPlayer(
    state: PlayerState,
    songs: List<Song>,
    current: Song?,
    preferences: Preferences,
    bars: State<FloatArray>,
    sheet: FullSheet,
) {
    BackHandler(onBack = sheet::close)
    val glow = Accent
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Sube desde abajo siguiendo al dedo, y se va haciendo visible.
                translationY = (1f - sheet.progress) * size.height
                alpha = (sheet.progress * 1.6f).coerceAtMost(1f)
            }
            .background(Brush.verticalGradient(listOf(lerp(Violet, Accent, 0.3f), Base)))
            .safeDrawingPadding()
            .pointerInput(Unit) {
                // Arrastrar hacia abajo la va cerrando.
                detectVerticalDragGestures(
                    onDragStart = { sheet.start() },
                    onDragEnd = { sheet.finish() },
                    onDragCancel = { sheet.finish() },
                ) { _, amount -> sheet.drag(amount) }
            }
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = sheet::close) {
                Icon(painterResource(R.drawable.ic_down), t("Cerrar"), tint = Soft)
            }
            Text(t("Reproduciendo"), color = Muted, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f))
            IconButton(onClick = { showLyrics = !showLyrics }) {
                Icon(painterResource(R.drawable.ic_lyrics), t("Letra"),
                    tint = if (showLyrics) Accent else Soft)
            }
        }
        AnimatedContent(
            showLyrics,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "lyrics",
        ) { lyricsShown ->
        if (lyricsShown) {
            LyricsPanel(state, current, preferences, Modifier.fillMaxSize().padding(vertical = 12.dp))
        } else BoxWithConstraints(
            Modifier.fillMaxSize().padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val side = minOf(maxWidth, maxHeight).coerceAtLeast(120.dp)
            Box(
                Modifier
                    .drawBehind {
                        val strength = bassOf(bars.value)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(glow.copy(alpha = 0.12f + 0.35f * strength), Color.Transparent),
                                center = Offset(size.width / 2, size.height / 2),
                                radius = size.minDimension * (0.7f + 0.2f * strength),
                            ),
                        )
                    }
                    .graphicsLayer {
                        val beat = 1f + 0.03f * bassOf(bars.value)
                        scaleX = beat
                        scaleY = beat
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (preferences.showVisualizer && preferences.visualShape == RING) {
                    RingCover(state.currentId, side, bars, preferences.visualColor)
                } else AnimatedCover(state.currentId, side, url = state.artwork)
            }
        }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label(state.title), color = Soft, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(label(state.artist), color = Muted, fontSize = 16.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            if (current != null) Heart(current, preferences)
        }
        if (preferences.showVisualizer) {
            Visualizer(bars, Modifier.fillMaxWidth().height(56.dp).padding(top = 12.dp), preferences.visualShape, preferences.visualColor)
        }
        SeekBar(state)
        Controls(state, songs)
        Spacer(Modifier.height(16.dp))
    }
}
