package io.github.ronnypro1.nochebeat

import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Carátula de la canción; si no tiene, el logo. */
@Composable
fun Cover(id: Long?, side: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pixels = if (side > 100.dp) 640 else 128
    val picture by produceState<ImageBitmap?>(null, id, pixels) {
        value = null
        if (id != null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver
                        .loadThumbnail(songUri(id), Size(pixels, pixels), null)
                        .asImageBitmap()
                }.getOrNull()
            }
        }
    }
    val shape = RoundedCornerShape(side / 8)
    val image = picture
    if (image != null) {
        Image(image, null, modifier.size(side).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Image(painterResource(R.drawable.logo), null, modifier.size(side).clip(shape))
    }
}

@Composable
fun SongTexts(title: String, artist: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, color = color, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Text(artist, color = Muted, fontSize = 13.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/** Corazón para marcar o quitar una canción de favoritos. */
@Composable
fun Heart(song: Song, preferences: Preferences) {
    val favorite = song.key in preferences.favorites
    IconButton(onClick = { preferences.toggleFavorite(song.key) }, modifier = Modifier.size(40.dp)) {
        Icon(
            painterResource(if (favorite) R.drawable.ic_heart_on else R.drawable.ic_heart),
            if (favorite) "Quitar de favoritos" else "Añadir a favoritos",
            Modifier.size(22.dp),
            tint = if (favorite) Accent else Muted,
        )
    }
}

@Composable
fun SeekBar(state: PlayerState) {
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var dragged by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(state) {
        while (true) {
            position = state.position()
            duration = state.duration()
            delay(300)
        }
    }
    val fraction = dragged ?: if (duration > 0) position.toFloat() / duration else 0f
    Column {
        Slider(
            value = fraction.coerceIn(0f, 1f),
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let { state.seek((it * duration).toLong()) }
                dragged = null
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(clock(position), color = Muted, fontSize = 12.sp)
            Text(clock(duration), color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Control(icon: Int, description: String, tint: Color, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(52.dp)) {
        Icon(painterResource(icon), description, Modifier.size(28.dp), tint = tint)
    }
}

@Composable
fun Controls(state: PlayerState, songs: List<Song>) {
    val repeatIcon = when (state.mode) {
        0 -> R.drawable.ic_repeat_off
        3 -> R.drawable.ic_repeat_one
        else -> R.drawable.ic_repeat
    }
    val repeatName = when (state.mode) {
        0 -> "No repetir"
        3 -> "Repetir canción"
        else -> "Repetir lista"
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Control(R.drawable.ic_shuffle, "Aleatorio", if (state.shuffle) Accent else Muted,
            state::toggleShuffle)
        Control(R.drawable.ic_prev, "Anterior", Soft, state::previous)
        Box(
            Modifier
                .shadow(18.dp, CircleShape, ambientColor = Accent, spotColor = Accent)
                .background(Accent, CircleShape),
        ) {
            IconButton(onClick = { state.toggle(songs) }, modifier = Modifier.size(68.dp)) {
                Icon(
                    painterResource(if (state.playing) R.drawable.ic_pause else R.drawable.ic_play),
                    if (state.playing) "Pausar" else "Reproducir",
                    Modifier.size(34.dp),
                    tint = OnAccent,
                )
            }
        }
        Control(R.drawable.ic_next, "Siguiente", Soft, state::next)
        Control(repeatIcon, repeatName, if (state.mode == 0) Muted else Accent, state::cycleMode)
    }
}

/** Parte inferior en el teléfono. */
@Composable
fun PlayerBar(state: PlayerState, songs: List<Song>, current: Song?, preferences: Preferences) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (state.currentId != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Cover(state.currentId, 52.dp)
                SongTexts(state.title, state.artist, Soft,
                    Modifier.weight(1f).padding(horizontal = 12.dp))
                if (current != null) Heart(current, preferences)
            }
        }
        SeekBar(state)
        Controls(state, songs)
    }
}

/** Panel lateral en la tablet, con la carátula grande. */
@Composable
fun PlayerPanel(
    state: PlayerState,
    songs: List<Song>,
    current: Song?,
    preferences: Preferences,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.background(Panel, RoundedCornerShape(24.dp)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Cover(state.currentId, 260.dp, Modifier.padding(bottom = 16.dp))
        Text(state.title.ifEmpty { "NocheBeat" }, color = Soft, fontSize = 20.sp,
            fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(state.artist.ifEmpty { "Toca una canción" }, color = Muted, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        if (current != null) Heart(current, preferences)
        SeekBar(state)
        Controls(state, songs)
    }
}
