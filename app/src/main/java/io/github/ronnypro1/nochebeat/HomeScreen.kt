package io.github.ronnypro1.nochebeat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val AudioPermission =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

private val Sections =
    listOf(
        tk("Canciones"), tk("Álbumes"), tk("Carpetas"), tk("Favoritos"), tk("Audios"),
        tk("Listas"), tk("Radio"), tk("Cola"), tk("Ecualizador"), tk("Ajustes"),
    )
private const val SONGS = 0
private const val ALBUMS = 1
private const val FOLDERS = 2
private const val FAVORITES = 3
private const val AUDIOS = 4
private const val LISTS = 5
private const val RADIO = 6
private const val QUEUE = 7
private const val EQUALIZER = 8
private const val SETTINGS = 9
private const val NOW = 10 // «Reproduciendo» (interfaz Reproductor primero)
private const val HOME = 11 // «Inicio» (interfaz Inicio con secciones)
private const val CHOME = 12 // inicio de cuadros (interfaz Clásica)

@Composable
fun HomeScreen(preferences: Preferences) {
    val context = LocalContext.current
    var allowed by remember {
        mutableStateOf(
            context.checkSelfPermission(AudioPermission) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
    }
    var songs by remember { mutableStateOf<List<Song>?>(null) } // null: cargando
    LaunchedEffect(allowed) {
        if (allowed) songs = withContext(Dispatchers.IO) { loadSongs(context) }
    }
    LaunchedEffect(Unit) {
        if (!allowed) ask.launch(AudioPermission)
    }
    val askNotifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(allowed) {
        // Para ver los controles en la notificación (Android 13 o posterior).
        if (allowed && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val scope = rememberCoroutineScope()
    val state = rememberPlayerState()
    val bars = rememberBars(state, preferences.showVisualizer)
    val sheet = remember { FullSheet(scope) }
    val sheetVisible by remember { derivedStateOf { sheet.progress > 0f } }
    // Color según la carátula (o el color fijo), con una transición suave.
    LaunchedEffect(state.currentId, preferences.coverTheme, preferences.accentChoice) {
        var target = preferences.accentChoice
        useBlackTheme(target == Color.Black)
        val id = state.currentId
        if (preferences.coverTheme && id != null) {
            val found = withContext(Dispatchers.IO) {
                runCatching { coverColor(context, id) }.getOrNull()
            }
            if (found != null) {
                target = found
                useBlackTheme(false)
            }
        }
        val from = Accent
        if (from != target) {
            Animatable(0f).animateTo(1f, tween(700)) { useAccent(lerp(from, target, value)) }
        }
    }
    var section by rememberSaveable {
        mutableStateOf(
            when (preferences.layout) {
                LAYOUT_PLAYER -> NOW
                LAYOUT_HOME -> HOME
                LAYOUT_CLASSIC -> CHOME
                else -> SONGS
            },
        )
    }
    var openList by rememberSaveable { mutableStateOf<String?>(null) }
    var openAlbum by rememberSaveable { mutableStateOf<Long?>(null) }
    var openFolder by rememberSaveable { mutableStateOf<String?>(null) }
    val all = (songs ?: emptyList()).filter { it.id !in preferences.removedIds }
    // Orden elegido: título (como viene), artista o las más recientes primero.
    val ordered = remember(all, preferences.sort) {
        when (preferences.sort) {
            1 -> all.sortedWith(
                compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.artist }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
            )
            2 -> all.sortedByDescending { it.added }
            else -> all
        }
    }
    val normal = ordered.filter { preferences.showVoice || !it.voice }
    // Al abrir la app, deja lista la última canción en el segundo donde se quedó.
    var update by remember { mutableStateOf<Release?>(null) }
    LaunchedEffect(preferences.checkUpdates) {
        if (preferences.checkUpdates) {
            update = withContext(Dispatchers.IO) { checkForUpdate(context) }
        }
    }
    var restored by remember { mutableStateOf(false) }
    LaunchedEffect(songs, state.attached) {
        if (songs != null && state.attached && !restored) {
            val station = preferences.lastStation
            if (preferences.lastWasRadio && station != null) {
                state.restoreStation(station)
            } else {
                val index = normal.indexOfFirst { it.key == preferences.lastKey }
                if (index >= 0) state.restore(normal, index, preferences.lastPosition)
            }
            restored = true
        }
    }
    LaunchedEffect(restored) {
        while (restored) {
            delay(2000)
            val song = all.firstOrNull { it.id == state.currentId }
            if (song != null) preferences.saveLast(song.key, state.position())
        }
    }
    // Si se borra la última canción del álbum o de la carpeta abierta, se vuelve a la
    // cuadrícula en vez de quedarse en una pantalla vacía.
    val albumOpen = openAlbum?.takeIf { id -> normal.any { it.albumId == id } }
    val folderOpen = openFolder?.takeIf { f -> normal.any { it.folder == f } }
    LaunchedEffect(albumOpen, songs) {
        if (songs != null && openAlbum != null && albumOpen == null) openAlbum = null
    }
    LaunchedEffect(folderOpen, songs) {
        if (songs != null && openFolder != null && folderOpen == null) openFolder = null
    }
    // Lo que se ve en la pestaña actual, y lo que se reproduce al tocar una canción.
    val visible = when (section) {
        ALBUMS -> if (albumOpen != null) normal.filter { it.albumId == albumOpen } else normal
        FOLDERS -> if (folderOpen != null) normal.filter { it.folder == folderOpen } else normal
        FAVORITES -> ordered.filter { it.key in preferences.favorites }
        AUDIOS -> ordered.filter { it.voice }
        LISTS -> {
            val byKey = all.associateBy { it.key }
            preferences.playlists.firstOrNull { it.name == openList }
                ?.keys?.mapNotNull { byKey[it] } ?: normal
        }
        else -> normal
    }
    val current = all.firstOrNull { it.id == state.currentId }
    // El fondo se tiñe un poco con el color elegido.
    val top by animateColorAsState(lerp(Violet, Accent, 0.16f), tween(600), label = "background")

    BoxWithConstraints(Modifier.fillMaxSize()) {
    sheet.range = with(LocalDensity.current) { maxHeight.toPx() } * 0.75f
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(top, Base)))
            .safeDrawingPadding(),
    ) {
        val wide = maxWidth >= 700.dp // tablet o teléfono girado
        // En pantallas anchas «Reproductor primero» ya está: es el panel de la derecha.
        val layout = if (wide && preferences.layout == LAYOUT_PLAYER) LAYOUT_CURRENT else preferences.layout
        LaunchedEffect(layout) {
            if (layout != LAYOUT_PLAYER && section == NOW) section = SONGS
            if (layout != LAYOUT_HOME && section == HOME) section = SONGS
            if (layout != LAYOUT_CLASSIC && section == CHOME) section = SONGS
        }
        // En la Clásica, «atrás» vuelve al inicio de cuadros antes de salir de la app.
        val goHome = {
            section = CHOME
            openAlbum = null
            openFolder = null
            openList = null
        }
        BackHandler(enabled = layout == LAYOUT_CLASSIC && section != CHOME) { goHome() }
        val library: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.padding(horizontal = 16.dp)) {
                if (layout == LAYOUT_CLASSIC) {
                    ClassicHeader(
                        onQueue = { section = QUEUE },
                        onEqualizer = { section = EQUALIZER },
                        onSettings = { section = SETTINGS },
                        title = if (section == CHOME) null else t(Sections.getOrElse(section) { "" }),
                        onBack = if (section == CHOME) null else goHome,
                    )
                } else Header()
                update?.takeIf { it.version != preferences.dismissedUpdate }?.let { release ->
                    UpdateBanner(release) { preferences.dismissUpdate(release.version) }
                }
                if (layout != LAYOUT_CLASSIC) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    ) {
                        if (layout == LAYOUT_PLAYER) Pill(t("Reproduciendo"), section == NOW) { section = NOW }
                        if (layout == LAYOUT_HOME) Pill(t("Inicio"), section == HOME) { section = HOME }
                        Sections.forEachIndexed { index, name ->
                            Pill(t(name), section == index) { section = index }
                        }
                    }
                }
                AnimatedContent(
                    targetState = section,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(120)) },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    label = "section",
                ) { target ->
                    when (target) {
                        LISTS -> ListsScreen(all, state, preferences, openList) { openList = it }
                        CHOME -> ClassicGrid(
                            listOf(
                                ClassicTile(t("Canciones"), R.drawable.ic_music) { section = SONGS },
                                ClassicTile(t("Álbumes"), R.drawable.ic_album) { section = ALBUMS },
                                ClassicTile(t("Carpetas"), R.drawable.ic_folder) { section = FOLDERS },
                                ClassicTile(t("Favoritos"), R.drawable.ic_heart_on) { section = FAVORITES },
                                ClassicTile(t("Audios"), R.drawable.ic_mic) { section = AUDIOS },
                                ClassicTile(t("Listas"), R.drawable.ic_playlist_add) { section = LISTS },
                                ClassicTile(t("Radio"), R.drawable.ic_radio) { section = RADIO },
                                ClassicTile(t("Recientes"), R.drawable.ic_history) {
                                    preferences.changeSort(2)
                                    section = SONGS
                                },
                                ClassicTile(t("Aleatorio"), R.drawable.ic_shuffle) {
                                    if (normal.isNotEmpty()) state.play(normal.shuffled(), 0)
                                },
                            ),
                        )
                        RADIO -> RadioScreen(state, preferences)
                        QUEUE -> QueueScreen(state)
                        EQUALIZER -> EqualizerScreen(preferences)
                        SETTINGS -> SettingsScreen(preferences)
                        else -> when {
                            !allowed -> Message(
                                t("NocheBeat necesita permiso para ver tu música."),
                                t("Dar permiso"),
                            ) { ask.launch(AudioPermission) }
                            songs == null -> Message(t("Buscando canciones…"))
                            target == FAVORITES && visible.isEmpty() ->
                                Message(t("Toca el corazón de una canción para guardarla aquí."))
                            target == AUDIOS && visible.isEmpty() ->
                                Message(t("No hay audios de chat, grabaciones ni sonidos de TikTok."))
                            visible.isEmpty() ->
                                Message(t("No se encontró música en este dispositivo."))
                            target == HOME ->
                                HomeSections(normal, state, preferences) { name ->
                                    openList = name
                                    section = LISTS
                                }
                            target == NOW ->
                                NowScreen(state, normal, current, preferences, bars)
                            target == ALBUMS ->
                                AlbumsScreen(normal, state, preferences, albumOpen) { openAlbum = it }
                            target == FOLDERS ->
                                FoldersScreen(normal, state, preferences, folderOpen) { openFolder = it }
                            else -> SongList(visible, state, preferences, sortable = true, shuffleRow = layout == LAYOUT_CLASSIC)
                        }
                    }
                }
            }
        }
        if (wide && maxHeight >= 500.dp) {
            Row(Modifier.fillMaxSize()) {
                library(Modifier.weight(1f).fillMaxHeight())
                PlayerPanel(
                    state, visible, current, preferences, bars,
                    Modifier.width(340.dp).fillMaxHeight().padding(8.dp),
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                library(Modifier.weight(1f).fillMaxWidth())
                // En «Reproductor primero» la pantalla Reproduciendo ya es el reproductor.
                if (!(layout == LAYOUT_PLAYER && section == NOW)) {
                    PlayerBar(state, visible, current, preferences, bars, sheet)
                }
            }
        }
    }
    if (sheetVisible && state.hasMedia) {
        FullPlayer(state, visible, current, preferences, bars, sheet)
    }
    }
}

@Composable
private fun Header() {
    Text(
        "NocheBeat",
        style = TextStyle(
            color = Accent,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            shadow = Shadow(color = Accent, blurRadius = 24f),
        ),
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** Botón en forma de píldora; el elegido se pinta con el color de acento. */
@Composable
fun Pill(name: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        if (selected) Accent else Soft.copy(alpha = 0.08f),
        tween(250),
        label = "pill",
    )
    Text(
        name,
        color = if (selected) OnAccent else Soft,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .padding(end = 8.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    )
}

@Composable
private fun Message(text: String, button: String? = null, onClick: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, color = Muted, textAlign = TextAlign.Center)
        if (button != null) {
            Button(onClick = onClick, modifier = Modifier.padding(top = 12.dp)) { Text(button) }
        }
    }
}

/** Aviso de versión nueva: abre la descarga en el navegador; Android pide confirmar la instalación. */
@Composable
fun UpdateBanner(release: Release, onLater: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 0 = aviso, 1 = descargando, 2 = listo para instalar, 3 = falló
    var phase by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var apk by remember { mutableStateOf<java.io.File?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun start() {
        if (release.apk == null) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.page)))
            return
        }
        phase = 1
        progress = 0f
        job = scope.launch {
            try {
                val file = downloadApk(context, release) { progress = it }
                apk = file
                phase = 2
                installApk(context, file)
            } catch (e: CancellationException) {
                phase = 0
                throw e
            } catch (e: Exception) {
                phase = 3
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Accent.copy(alpha = 0.18f))
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (phase) {
                    1 -> if (progress >= 0) t("Descargando %s… %d%%", release.version, (progress * 100).toInt())
                         else t("Descargando %s…", release.version)
                    2 -> t("Lista la versión %s", release.version)
                    3 -> t("No se pudo descargar")
                    else -> t("Hay una versión nueva: %s", release.version)
                },
                color = Soft, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
            )
            when (phase) {
                1 -> TextButton(onClick = { job?.cancel() }) { Text(t("Cancelar"), color = Muted) }
                2 -> TextButton(onClick = { apk?.let { installApk(context, it) } }) {
                    Text(t("Instalar"), color = Accent)
                }
                3 -> TextButton(onClick = { start() }) { Text(t("Reintentar"), color = Accent) }
                else -> TextButton(onClick = { start() }) { Text(t("Descargar"), color = Accent) }
            }
            if (phase != 1) TextButton(onClick = onLater) { Text(t("Luego"), color = Muted) }
        }
        if (phase == 1) {
            val shown by animateFloatAsState(progress.coerceAtLeast(0f), tween(200), label = "download")
            if (progress >= 0) {
                LinearProgressIndicator(
                    progress = { shown },
                    modifier = Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 10.dp, top = 2.dp)
                        .height(6.dp).clip(CircleShape),
                    color = Accent, trackColor = Accent.copy(alpha = 0.2f),
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 10.dp, top = 2.dp)
                        .height(6.dp).clip(CircleShape),
                    color = Accent, trackColor = Accent.copy(alpha = 0.2f),
                )
            }
        }
    }
}
