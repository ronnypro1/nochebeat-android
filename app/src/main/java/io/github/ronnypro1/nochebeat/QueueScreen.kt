package io.github.ronnypro1.nochebeat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pestaña Cola: lo que suena y lo que viene, para saltar, subir, bajar o quitar. */
@Composable
fun QueueScreen(state: PlayerState) {
    val queue = state.queue
    if (queue.isEmpty()) {
        Hint(t("La cola está vacía. Toca una canción para empezar."))
        return
    }
    val list = rememberLazyListState(
        initialFirstVisibleItemIndex = (state.queueIndex - 2).coerceAtLeast(0),
    )
    Column(Modifier.fillMaxSize()) {
        Text(
            if (queue.size == 1) t("1 canción en la cola") else t("%d canciones en la cola", queue.size),
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp),
        )
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            items(queue.size) { i ->
                val item = queue[i]
                val current = i == state.queueIndex
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { state.jump(i) }
                        .background(if (current) Accent.copy(alpha = 0.18f) else Color.Transparent)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(item.mediaId, 40.dp)
                    SongTexts(
                        item.title, item.artist, if (current) Accent else Soft,
                        Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    if (current && state.playing) PlayingBars(Modifier.padding(end = 4.dp))
                    QueueButton("▲", i > 0) { state.move(i, i - 1) }
                    QueueButton("▼", i < queue.size - 1) { state.move(i, i + 1) }
                    QueueButton("✕", true) { state.removeAt(i) }
                }
            }
        }
    }
}

@Composable
private fun QueueButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(36.dp),
    ) {
        Text(label, color = if (enabled) Soft else Muted.copy(alpha = 0.3f))
    }
}
