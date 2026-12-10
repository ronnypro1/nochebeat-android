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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Las canciones que están en una misma carpeta del dispositivo. */
data class MusicFolder(val path: String, val name: String, val songs: List<Song>)

fun foldersOf(songs: List<Song>): List<MusicFolder> =
    songs.groupBy { it.folder }
        .map { (path, list) ->
            val clean = path.trimEnd('/')
            MusicFolder(path, clean.substringAfterLast('/').ifEmpty { "Almacenamiento" }, list)
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

/** Lista de carpetas con música; al tocar una se ven sus canciones. */
@Composable
fun FoldersScreen(
    songs: List<Song>,
    state: PlayerState,
    preferences: Preferences,
    open: String?,
    onOpen: (String?) -> Unit,
) {
    val folders = remember(songs) { foldersOf(songs) }
    val opened = folders.firstOrNull { it.path == open }
    if (opened != null) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onOpen(null) }) { Text(t("‹ Carpetas")) }
                Text(label(opened.name), color = Soft, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                TextButton(onClick = { state.play(opened.songs, 0) }) { Text(t("Reproducir")) }
            }
            SongList(opened.songs, state, preferences)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(folders, key = { it.path }) { folder ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(folder.path) }.padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(Accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(painterResource(R.drawable.ic_folder), null, Modifier.size(24.dp), tint = Accent) }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(label(folder.name), color = Soft, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text(folder.path.trimEnd('/').ifEmpty { "/" }, color = Muted, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    if (folder.songs.size == 1) t("1 canción") else t("%d canciones", folder.songs.size),
                    color = Muted, fontSize = 12.sp,
                )
            }
        }
    }
}
