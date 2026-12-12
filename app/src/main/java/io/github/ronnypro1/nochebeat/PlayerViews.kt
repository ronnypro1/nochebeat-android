package io.github.ronnypro1.nochebeat

import androidx.compose.runtime.saveable.rememberSaveable
import android.util.Size
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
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
fun Cover(id: Long?, side: Dp, modifier: Modifier = Modifier, round: Boolean = false, url: String? = null) {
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
    val shape = if (round) CircleShape else RoundedCornerShape(side / 8)
    // Las emisoras de radio no tienen id de canción: usan el logo que trae el directorio.
    val remote = rememberRemoteImage(if (id == null) url else null)
    val image = picture ?: remote
    if (image != null) {
        Image(image, null, modifier.size(side).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Image(painterResource(R.drawable.logo), null, modifier.size(side).clip(shape))
    }
}

@Composable
fun SongTexts(title: String, artist: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label(title), color = color, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Text(label(artist), color = Muted, fontSize = 13.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/** Corazón para marcar o quitar una canción de favoritos; al marcarlo da un saltito. */
@Composable
fun Heart(song: Song, preferences: Preferences) {
    val favorite = song.key in preferences.favorites
    val pop = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(favorite) }
    LaunchedEffect(favorite) {
        // No anima al aparecer en la lista, solo cuando la persona lo toca.
        if (favorite && !seen) {
            pop.snapTo(0.55f)
            pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
        }
        seen = favorite
    }
    IconButton(onClick = { preferences.toggleFavorite(song.key) }, modifier = Modifier.size(40.dp)) {
        Icon(
            painterResource(if (favorite) R.drawable.ic_heart_on else R.drawable.ic_heart),
            if (favorite) t("Quitar de favoritos") else t("Añadir a favoritos"),
            Modifier.size(22.dp).graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
            tint = if (favorite) Accent else Muted,
        )
    }
}

/** La carátula cambia con un fundido al pasar de una canción a otra. */
@Composable
fun AnimatedCover(id: Long?, side: Dp, modifier: Modifier = Modifier, round: Boolean = false, url: String? = null) {
    AnimatedContent(
        targetState = id to url,
        transitionSpec = {
            (fadeIn(tween(350)) + scaleIn(tween(350), initialScale = 0.92f)) togetherWith
                fadeOut(tween(250))
        },
        modifier = modifier,
        label = "cover",
    ) { (target, link) -> Cover(target, side, round = round, url = link) }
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
    if (state.radio) {
        // La radio no tiene duración ni se puede adelantar.
        Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
            Text("● " + t("En vivo"), color = Accent, fontWeight = FontWeight.Bold)
        }
        return
    }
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
        0 -> t("No repetir")
        3 -> t("Repetir canción")
        else -> t("Repetir lista")
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Control(R.drawable.ic_shuffle, t("Aleatorio"), if (state.shuffle) Accent else Muted,
            state::toggleShuffle)
        Control(R.drawable.ic_prev, t("Anterior"), Soft, state::previous)
        Box(
            Modifier
                .then(if (state.playing) Modifier.pulsing() else Modifier)
                .shadow(18.dp, CircleShape, ambientColor = Accent, spotColor = Accent)
                .background(Accent, CircleShape),
        ) {
            IconButton(onClick = { state.toggle(songs) }, modifier = Modifier.size(68.dp)) {
                Icon(
                    painterResource(if (state.playing) R.drawable.ic_pause else R.drawable.ic_play),
                    if (state.playing) t("Pausar") else t("Reproducir"),
                    Modifier.size(34.dp),
                    tint = OnAccent,
                )
            }
        }
        Control(R.drawable.ic_next, t("Siguiente"), Soft, state::next)
        Control(repeatIcon, repeatName, if (state.mode == 0) Muted else Accent, state::cycleMode)
    }
}

private fun Modifier.expandable(sheet: FullSheet): Modifier = this
    .pointerInput(Unit) {
        // La pantalla grande sube a la vez que el dedo.
        detectVerticalDragGestures(
            onDragStart = { sheet.start() },
            onDragEnd = { sheet.finish() },
            onDragCancel = { sheet.finish() },
        ) { _, amount -> sheet.drag(amount) }
    }
    .clickable(onClick = sheet::open)

/** Parte inferior en el teléfono. */
@Composable
fun PlayerBar(
    state: PlayerState,
    songs: List<Song>,
    current: Song?,
    preferences: Preferences,
    bars: State<FloatArray>,
    sheet: FullSheet,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (state.hasMedia) {
            // Tocar o deslizar hacia arriba esta zona abre la pantalla grande.
            Column(Modifier.expandable(sheet)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.graphicsLayer {
                    val beat = 1f + 0.06f * bassOf(bars.value)
                    scaleX = beat
                    scaleY = beat
                }) { AnimatedCover(state.currentId, 52.dp, url = state.artwork) }
                SongTexts(state.title, state.artist, Soft,
                    Modifier.weight(1f).padding(horizontal = 12.dp))
                if (current != null) Heart(current, preferences)
            }
            if (preferences.showVisualizer) {
                Visualizer(bars, Modifier.fillMaxWidth().height(36.dp).padding(top = 8.dp), preferences.visualShape, preferences.visualColor)
            }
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
    bars: State<FloatArray>,
    modifier: Modifier = Modifier,
) {
    val glow = Accent
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(modifier.background(Panel, RoundedCornerShape(24.dp)).padding(20.dp)) {
    // La carátula se achica en pantallas bajas para que quepan los controles.
    val side = (maxHeight - 310.dp).coerceIn(120.dp, 260.dp)
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (showLyrics) {
            LyricsPanel(
                state, current, preferences,
                Modifier.padding(bottom = 16.dp).fillMaxWidth().height(side),
            )
        } else Box(
            Modifier
                .padding(bottom = 16.dp)
                .drawBehind {
                    // Un halo detrás de la carátula que crece con los graves.
                    val strength = bassOf(bars.value)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(glow.copy(alpha = 0.10f + 0.35f * strength), Color.Transparent),
                            center = Offset(size.width / 2, size.height / 2),
                            radius = size.minDimension * (0.62f + 0.18f * strength),
                        ),
                    )
                }
                .graphicsLayer {
                    val beat = 1f + 0.035f * bassOf(bars.value)
                    scaleX = beat
                    scaleY = beat
                },
            contentAlignment = Alignment.Center,
        ) {
            if (preferences.showVisualizer && preferences.visualShape == RING) {
                RingCover(state.currentId, side, bars, preferences.visualColor)
            } else AnimatedCover(state.currentId, side, url = state.artwork)
        }
        Text(label(state.title).ifEmpty { "NocheBeat" }, color = Soft, fontSize = 20.sp,
            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label(state.artist).ifEmpty { t("Toca una canción") }, color = Muted, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (current != null) Heart(current, preferences)
            IconButton(onClick = { showLyrics = !showLyrics }) {
                Icon(painterResource(R.drawable.ic_lyrics), t("Letra"),
                    tint = if (showLyrics) Accent else Soft)
            }
        }
        if (preferences.showVisualizer) {
            Visualizer(bars, Modifier.fillMaxWidth().height(48.dp).padding(vertical = 4.dp), preferences.visualShape, preferences.visualColor)
        }
        SeekBar(state)
        Controls(state, songs)
    }
    }
}
