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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.AlertDialog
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

val SortNames = listOf(tk("Título"), tk("Artista"), tk("Recientes"))

/** Buscador y lista de canciones; al tocar una, suena la lista desde ella. */
@Composable
fun SongList(
    songs: List<Song>,
    state: PlayerState,
    preferences: Preferences,
    sortable: Boolean = false,
    shuffleRow: Boolean = false,
) {
    var search by rememberSaveable { mutableStateOf("") }
    val delete = rememberSongDeleter(state, preferences)
    Column(Modifier.fillMaxSize()) {
        SearchField(search, { search = it })
        if (sortable) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(t("Ordenar por"), color = Muted, fontSize = 13.sp)
                SortNames.forEachIndexed { index, name ->
                    val on = preferences.sort == index
                    Text(
                        t(name),
                        color = if (on) OnAccent else Soft,
                        fontSize = 13.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (on) Accent else Soft.copy(alpha = 0.08f))
                            .clickable { preferences.changeSort(index) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        }
        if (shuffleRow && songs.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().clickable { state.play(songs.shuffled(), 0) }
                    .padding(top = 10.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_shuffle), null, Modifier.size(20.dp), tint = OnAccent)
                }
                Text(t("Reproducción aleatoria"), color = Soft, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 12.dp))
            }
        }
        val found = remember(songs, search) {
            val wanted = search.trim()
            songs.filter {
                it.title.contains(wanted, ignoreCase = true) ||
                    it.artist.contains(wanted, ignoreCase = true)
            }
        }
        LazyColumn(Modifier.fillMaxSize().padding(top = 10.dp)) {
            items(found, key = { it.id }) { song ->
                SongRow(
                    song = song,
                    state = state,
                    playing = song.id == state.currentId,
                    sounding = state.playing,
                    preferences = preferences,
                    onClick = { state.play(songs, songs.indexOf(song)) },
                    onDelete = delete,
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
    onDelete: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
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
                Icon(painterResource(R.drawable.ic_more), t("Listas"), Modifier.size(22.dp), tint = Muted)
            }
        }
    }
    if (menu) {
        SongSheet(
            song, state, preferences,
            onNewList = { menu = false; naming = true },
            onDelete = { menu = false; confirming = true },
            onClose = { menu = false },
        )
    }
    if (confirming) {
        ConfirmDeleteDialog(song, onConfirm = { confirming = false; onDelete(song) }, onCancel = { confirming = false })
    }
    if (naming) {
        NameDialog(
            title = t("Nueva lista"),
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
                placeholder = { Text(t("Nombre")) },
                supportingText = { if (failed) Text(t("Ese nombre no sirve o ya existe")) },
            )
        },
        confirmButton = {
            TextButton(onClick = { if (!onDone(name)) failed = true }) { Text(t("Crear")) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(t("Cancelar")) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongSheet(
    song: Song,
    state: PlayerState,
    preferences: Preferences,
    onNewList: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = lerp(Base, Accent, 0.08f),
        contentColor = Soft,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(song.id, 56.dp)
                SongTexts(song.title, song.artist, Soft, Modifier.weight(1f).padding(start = 14.dp))
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Soft.copy(alpha = 0.12f))
            SheetAction(R.drawable.ic_next, t("Reproducir a continuación")) {
                state.playNext(song); onClose()
            }
            SheetAction(R.drawable.ic_playlist_add, t("Añadir a la cola")) {
                state.enqueue(song); onClose()
            }
            val favorite = song.key in preferences.favorites
            SheetAction(
                if (favorite) R.drawable.ic_heart_on else R.drawable.ic_heart,
                if (favorite) t("Quitar de favoritos") else t("Añadir a favoritos"),
            ) { preferences.toggleFavorite(song.key); onClose() }
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Soft.copy(alpha = 0.12f))
            Text(t("Listas"), color = Muted, fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            for (list in preferences.playlists) {
                val inside = song.key in list.keys
                SheetAction(
                    if (inside) R.drawable.ic_remove else R.drawable.ic_playlist_add,
                    if (inside) t("Quitar de «%s»", list.name) else t("Añadir a «%s»", list.name),
                ) { preferences.toggleInPlaylist(list.name, song.key); onClose() }
            }
            SheetAction(R.drawable.ic_add, t("Nueva lista…"), onClick = onNewList)
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Soft.copy(alpha = 0.12f))
            SheetAction(R.drawable.ic_delete, t("Eliminar del dispositivo"), Danger, onClick = onDelete)
        }
    }
}

private val Danger = Color(0xFFFF5C6C)

@Composable
fun SheetAction(icon: Int, text: String, color: Color = Soft, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), tint = if (color == Soft) Accent else color)
        Text(text, color = color, fontSize = 16.sp, modifier = Modifier.padding(start = 16.dp))
    }
}

/** Pregunta antes de borrar; Android pedirá además su propio permiso. */
@Composable
private fun ConfirmDeleteDialog(song: Song, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = lerp(Base, Accent, 0.08f),
        shape = RoundedCornerShape(28.dp),
        icon = {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(Danger.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_delete), null, Modifier.size(28.dp), tint = Danger) }
        },
        title = {
            Text(if (song.voice) t("¿Eliminar este audio?") else t("¿Eliminar esta canción?"), color = Soft, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label(song.title), color = Soft, fontWeight = FontWeight.Bold, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text(label(song.artist), color = Muted, fontSize = 13.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(
                    t("Se borrará del dispositivo y no se puede deshacer."),
                    color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Danger, contentColor = Color.White),
            ) { Text(t("Eliminar")) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(t("Cancelar"), color = Soft) } },
    )
}

/** Cajita de búsqueda en forma de píldora, con lupa y una X para borrar. */
@Composable
fun SearchField(value: String, onChange: (String) -> Unit, hint: String = t("Buscar canción o artista")) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = Soft, fontSize = 16.sp),
        cursorBrush = SolidColor(Accent),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { field ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Soft.copy(alpha = 0.08f))
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp), tint = Accent)
                Box(Modifier.weight(1f).padding(start = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(hint, color = Muted, fontSize = 16.sp, maxLines = 1)
                    }
                    field()
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onChange("") }, modifier = Modifier.size(36.dp)) {
                        Icon(painterResource(R.drawable.ic_close), t("Borrar"), Modifier.size(18.dp), tint = Muted)
                    }
                }
            }
        },
    )
}
