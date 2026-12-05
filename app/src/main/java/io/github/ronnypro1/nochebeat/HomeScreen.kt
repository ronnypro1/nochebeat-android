package io.github.ronnypro1.nochebeat

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val AudioPermission =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
fun HomeScreen() {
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
    val state = rememberPlayerState()
    val all = songs ?: emptyList()

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Violet, Base)))
            .safeDrawingPadding(),
    ) {
        val wide = maxWidth >= 700.dp // tablet o teléfono girado
        val library: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.padding(horizontal = 16.dp)) {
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
                when {
                    !allowed -> Message(
                        "NocheBeat necesita permiso para ver tu música.",
                        "Dar permiso",
                    ) { ask.launch(AudioPermission) }
                    songs == null -> Message("Buscando canciones…")
                    all.isEmpty() -> Message("No se encontró música en este dispositivo.")
                    else -> SongList(all, state)
                }
            }
        }
        if (wide && maxHeight >= 500.dp) {
            Row(Modifier.fillMaxSize()) {
                library(Modifier.weight(1f).fillMaxHeight())
                PlayerPanel(state, all, Modifier.width(340.dp).fillMaxHeight().padding(8.dp))
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                library(Modifier.weight(1f).fillMaxWidth())
                PlayerBar(state, all)
            }
        }
    }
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

@Composable
private fun SongList(songs: List<Song>, state: PlayerState) {
    var search by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        placeholder = { Text("Buscar canción o artista") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    val found = remember(songs, search) {
        val wanted = search.trim()
        songs.filter {
            it.title.contains(wanted, ignoreCase = true) ||
                it.artist.contains(wanted, ignoreCase = true)
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
        items(found, key = { it.id }) { song ->
            val current = song.id == state.currentId
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { state.play(songs, songs.indexOf(song)) }
                    .background(if (current) Accent.copy(alpha = 0.18f) else Color.Transparent)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(song.id, 48.dp)
                SongTexts(
                    song.title,
                    song.artist,
                    if (current) Accent else Soft,
                    Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                Text(clock(song.length), color = Muted, fontSize = 12.sp)
            }
        }
    }
}
