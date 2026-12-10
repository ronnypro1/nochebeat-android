package io.github.ronnypro1.nochebeat

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** La letra de la canción que suena: sigue la música línea por línea si trae tiempos. */
@Composable
fun LyricsPanel(state: PlayerState, song: Song?, preferences: Preferences, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var retry by remember { mutableIntStateOf(0) }
    val result by produceState<LyricsState>(
        LyricsState.Loading, song?.key, preferences.onlineLyrics, retry,
    ) {
        value = LyricsState.Loading
        value = if (song == null) LyricsState.Missing else loadLyrics(context, song, preferences.onlineLyrics)
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        when (val shown = result) {
            LyricsState.Loading -> Note(t("Buscando letra…"))
            LyricsState.Missing -> Note(t("No se encontró la letra de esta canción."))
            LyricsState.Offline -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Note(t("No se pudo buscar la letra."))
                TextButton(onClick = { retry++ }) { Text(t("Reintentar"), color = Accent) }
            }
            LyricsState.Disabled -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Note(t("Esta canción no trae letra."))
                TextButton(onClick = { preferences.changeOnlineLyrics(true) }) {
                    Text(t("Buscarla en internet"), color = Accent)
                }
                Text(
                    t("Se envía el título y el artista a lrclib.net. Se puede apagar en Ajustes."),
                    color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            is LyricsState.Ready -> LyricsList(state, shown.lyrics)
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp))
}

@Composable
private fun LyricsList(state: PlayerState, lyrics: Lyrics) {
    val list = rememberLazyListState()
    var position by remember { mutableLongStateOf(0L) }
    if (lyrics.synced) {
        LaunchedEffect(lyrics) {
            while (true) {
                position = state.position()
                delay(150)
            }
        }
    }
    val active by remember(lyrics) {
        derivedStateOf {
            if (lyrics.synced) lyrics.lines.indexOfLast { it.time <= position + 200 } else -1
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // En letras con tiempos, la línea que suena queda en el primer tercio de la pantalla.
        val space = if (lyrics.synced) maxHeight / 3 else 8.dp
        LaunchedEffect(active) {
            if (active >= 0 && !list.isScrollInProgress) list.animateScrollToItem(active)
        }
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = space, bottom = space),
        ) {
            itemsIndexed(lyrics.lines) { index, line ->
                val isActive = index == active
                val color by animateColorAsState(
                    if (isActive) Accent else if (lyrics.synced) Muted else Soft,
                    tween(250), label = "line",
                )
                val size by animateFloatAsState(if (isActive) 24f else 19f, tween(250), label = "size")
                Text(
                    line.text.ifEmpty { if (lyrics.synced) "♪" else " " },
                    color = color,
                    fontSize = size.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (lyrics.synced) Modifier.clickable { state.seek(line.time) } else Modifier)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
    }
}
