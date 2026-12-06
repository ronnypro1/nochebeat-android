package io.github.ronnypro1.nochebeat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val SortNames = listOf("Título", "Artista", "Recientes")

/** Buscador y lista de canciones; al tocar una, suena la lista desde ella. */
@Composable
fun SongList(
    songs: List<Song>,
    state: PlayerState,
    preferences: Preferences,
    sortable: Boolean = false,
) {
    var search by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Buscar canción o artista") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            if (sortable) {
                var sorting by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick = { sorting = true }) {
                        Text(SortNames[preferences.sort] + " ▾")
                    }
                    DropdownMenu(expanded = sorting, onDismissRequest = { sorting = false }) {
                        SortNames.forEachIndexed { index, name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    preferences.changeSort(index)
                                    sorting = false
                                },
                            )
                        }
                    }
                }
            }
        }
        val found = remember(songs, search) {
            val wanted = search.trim()
            songs.filter {
                it.title.contains(wanted, ignoreCase = true) ||
                    it.artist.contains(wanted, ignoreCase = true)
            }
        }
        LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
            items(found, key = { it.id }) { song ->
                SongRow(
                    song = song,
                    state = state,
                    playing = song.id == state.currentId,
                    sounding = state.playing,
                    preferences = preferences,
                    onClick = { state.play(songs, songs.indexOf(song)) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun SongRow(
    song: Song,
    state: PlayerState,
    playing: Boolean,
    sounding: Boolean,
    preferences: Preferences,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (playing) Accent.copy(alpha = 0.18f) else Color.Transparent)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(song.id, 48.dp)
        SongTexts(
            song.title,
            song.artist,
            if (playing) Accent else Soft,
            Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        if (playing && sounding) PlayingBars(Modifier.padding(end = 8.dp))
        Text(clock(song.length), color = Muted, fontSize = 12.sp)
        Heart(song, preferences)
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) {
                Icon(painterResource(R.drawable.ic_more), "Listas", Modifier.size(22.dp), tint = Muted)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Reproducir a continuación") },
                    onClick = {
                        state.playNext(song)
                        menu = false
                    },
                )
                DropdownMenuItem(
                    text = { Text("Añadir a la cola") },
                    onClick = {
                        state.enqueue(song)
                        menu = false
                    },
                )
                for (list in preferences.playlists) {
                    val inside = song.key in list.keys
                    DropdownMenuItem(
                        text = {
                            Text(if (inside) "Quitar de «${list.name}»" else "Añadir a «${list.name}»")
                        },
                        onClick = {
                            preferences.toggleInPlaylist(list.name, song.key)
                            menu = false
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Nueva lista…") },
                    onClick = {
                        menu = false
                        naming = true
                    },
                )
            }
        }
    }
    if (naming) {
        NameDialog(
            title = "Nueva lista",
            onDone = { name ->
                val created = preferences.createPlaylist(name, song.key)
                if (created) naming = false
                created
            },
            onCancel = { naming = false },
        )
    }
}

/** Pide el nombre de una lista nueva. [onDone] devuelve false si el nombre no sirve. */
@Composable
fun NameDialog(title: String, onDone: (String) -> Boolean, onCancel: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(40)
                    failed = false
                },
                singleLine = true,
                isError = failed,
                placeholder = { Text("Nombre") },
                supportingText = { if (failed) Text("Ese nombre no sirve o ya existe") },
            )
        },
        confirmButton = {
            TextButton(onClick = { if (!onDone(name)) failed = true }) { Text("Crear") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancelar") } },
    )
}
