package io.github.ronnypro1.nochebeat

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
    val preferences = remember { Preferences(context) }
    var favoritesTab by rememberSaveable { mutableStateOf(false) }
    val all = songs ?: emptyList()
    // Lo que se ve en la pestaña actual, y lo que se reproduce al tocar una canción.
    val visible = if (favoritesTab) {
        all.filter { it.key in preferences.favorites }
    } else {
        all.filter { preferences.showVoice || !it.voice }
    }
    val current = all.firstOrNull { it.id == state.currentId }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Violet, Base)))
            .safeDrawingPadding(),
    ) {
        val wide = maxWidth >= 700.dp // tablet o teléfono girado
        val library: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.padding(horizontal = 16.dp)) {
                Header(preferences)
                Row(Modifier.padding(bottom = 8.dp)) {
                    Tab("Canciones", !favoritesTab) { favoritesTab = false }
                    Tab("Favoritos", favoritesTab) { favoritesTab = true }
                }
                when {
                    !allowed -> Message(
                        "NocheBeat necesita permiso para ver tu música.",
                        "Dar permiso",
                    ) { ask.launch(AudioPermission) }
                    songs == null -> Message("Buscando canciones…")
                    visible.isEmpty() && favoritesTab ->
                        Message("Toca el corazón de una canción para guardarla aquí.")
                    visible.isEmpty() -> Message("No se encontró música en este dispositivo.")
                    else -> SongList(visible, state, preferences)
                }
            }
        }
        if (wide && maxHeight >= 500.dp) {
            Row(Modifier.fillMaxSize()) {
                library(Modifier.weight(1f).fillMaxHeight())
                PlayerPanel(state, visible, current, preferences, Modifier.width(340.dp).fillMaxHeight().padding(8.dp))
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                library(Modifier.weight(1f).fillMaxWidth())
                PlayerBar(state, visible, current, preferences)
            }
        }
    }
}

@Composable
private fun Header(preferences: Preferences) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "NocheBeat",
            style = TextStyle(
                color = Accent,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(color = Accent, blurRadius = 24f),
            ),
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
        )
        Box {
            IconButton(onClick = { open = true }) {
                Icon(painterResource(R.drawable.ic_more), "Opciones", tint = Soft)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(
                    text = { Text("Mostrar audios y grabaciones") },
                    leadingIcon = { Checkbox(checked = preferences.showVoice, onCheckedChange = null) },
                    onClick = {
                        preferences.changeShowVoice(!preferences.showVoice)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun Tab(name: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        name,
        color = if (selected) OnAccent else Soft,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .padding(end = 8.dp)
            .clip(CircleShape)
            .background(if (selected) Accent else Color.White.copy(alpha = 0.08f))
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

@Composable
private fun SongList(songs: List<Song>, state: PlayerState, preferences: Preferences) {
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
                Heart(song, preferences)
            }
        }
    }
}
