package io.github.ronnypro1.nochebeat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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

/** Las canciones que comparten álbum. */
data class Album(val id: Long, val title: String, val artist: String, val songs: List<Song>)

fun albumsOf(songs: List<Song>): List<Album> =
    songs.groupBy { it.albumId to it.album }
        .map { (key, list) ->
            val artists = list.map { it.artist }.distinct()
            Album(
                id = key.first,
                title = key.second,
                artist = if (artists.size == 1) artists[0] else "Varios artistas",
                songs = list,
            )
        }
        .sortedWith(
            compareBy<Album> { it.title == "Sin álbum" }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
        )

/** Cuadrícula de álbumes; al tocar uno se ven sus canciones. */
@Composable
fun AlbumsScreen(
    songs: List<Song>,
    state: PlayerState,
    preferences: Preferences,
    open: Long?,
    onOpen: (Long?) -> Unit,
) {
    val albums = remember(songs) { albumsOf(songs) }
    val opened = albums.firstOrNull { it.id == open }
    if (opened != null) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onOpen(null) }) { Text(t("‹ Álbumes")) }
                Text(label(opened.title), color = Soft, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                TextButton(onClick = { state.play(opened.songs, 0) }) { Text(t("Reproducir")) }
            }
            SongList(opened.songs, state, preferences)
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Text(t("Explorar por álbumes"), color = Soft, fontWeight = FontWeight.Bold, fontSize = 18.sp,
            modifier = Modifier.padding(vertical = 8.dp))
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(albums, key = { it.id to it.title }) { album ->
                Column(Modifier.clickable { onOpen(album.id) }) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        Cover(album.songs.first().id, maxWidth)
                        Text(
                            if (album.songs.size == 1) t("1 canción") else t("%d canciones", album.songs.size),
                            color = Soft,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Base.copy(alpha = 0.65f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Accent)
                                .clickable { state.play(album.songs, 0) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(R.drawable.ic_play), t("Reproducir álbum"), tint = OnAccent)
                        }
                    }
                    Text(label(album.title), color = Soft, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    Text(label(album.artist), color = Muted, fontSize = 13.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
