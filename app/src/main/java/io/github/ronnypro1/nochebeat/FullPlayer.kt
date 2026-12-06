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

/** Pantalla grande del reproductor: carátula enorme y todos los controles. */
@Composable
fun FullPlayer(
    state: PlayerState,
    songs: List<Song>,
    current: Song?,
    preferences: Preferences,
    bars: State<FloatArray>,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val glow = Accent
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(lerp(Violet, Accent, 0.3f), Base)))
            .safeDrawingPadding()
            .pointerInput(Unit) {
                // Deslizar hacia abajo cierra la pantalla.
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total > 80f) onClose() },
                ) { _, amount -> total += amount }
            }
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_down), "Cerrar", tint = Soft)
            }
            Text("Reproduciendo", color = Muted, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f))
            Spacer(Modifier.size(48.dp))
        }
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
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
            ) { AnimatedCover(state.currentId, side) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(state.title, color = Soft, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(state.artist, color = Muted, fontSize = 16.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            if (current != null) Heart(current, preferences)
        }
        if (preferences.showVisualizer) {
            Visualizer(bars, Modifier.fillMaxWidth().height(56.dp).padding(top = 12.dp))
        }
        SeekBar(state)
        Controls(state, songs)
        Spacer(Modifier.height(16.dp))
    }
}
