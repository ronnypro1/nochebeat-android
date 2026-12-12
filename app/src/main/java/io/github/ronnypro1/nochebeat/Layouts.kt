package io.github.ronnypro1.nochebeat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Interfaces que se pueden elegir en Ajustes (el orden coincide con `Preferences.layout`). */
val Layouts = listOf(tk("Actual"), tk("Clásica"), tk("Reproductor primero"), tk("Inicio"))
const val LAYOUT_CURRENT = 0
const val LAYOUT_CLASSIC = 1
const val LAYOUT_PLAYER = 2
const val LAYOUT_HOME = 3

// ---------- Clásica ----------

/** Título y un menú ⋮ con lo que no cabe en las pestañas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassicHeader(onQueue: () -> Unit, onEqualizer: () -> Unit, onSettings: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
        IconButton(onClick = { menu = true }) {
            Icon(painterResource(R.drawable.ic_more), t("Más"), tint = Soft)
        }
    }
    if (menu) {
        ModalBottomSheet(
            onDismissRequest = { menu = false },
            containerColor = lerp(Base, Accent, 0.08f),
            contentColor = Soft,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(Modifier.padding(bottom = 16.dp)) {
                SheetAction(R.drawable.ic_queue, t("Cola")) { menu = false; onQueue() }
                SheetAction(R.drawable.ic_equalizer, t("Ecualizador")) { menu = false; onEqualizer() }
                HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = Soft.copy(alpha = 0.12f))
                SheetAction(R.drawable.ic_settings, t("Ajustes")) { menu = false; onSettings() }
            }
        }
    }
}

/** Pestañas de texto: la elegida va más grande y con una raya debajo. */
@Composable
fun ClassicTabs(names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        names.forEachIndexed { index, name ->
            val on = index == selected
            Column(
                Modifier.clickable { onSelect(index) }.padding(top = 6.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    name,
                    color = if (on) Soft else Muted,
                    fontSize = if (on) 20.sp else 16.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                )
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .width(26.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (on) Accent else Color.Transparent),
                )
            }
        }
    }
}

/** Tres atajos grandes arriba de la lista de canciones. */
@Composable
fun ClassicShortcuts(onFavorites: () -> Unit, onLists: () -> Unit, onRecent: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Shortcut(t("Favoritos"), R.drawable.ic_heart_on, 0.95f, Modifier.weight(1f), onFavorites)
        Shortcut(t("Listas"), R.drawable.ic_playlist_add, 0.7f, Modifier.weight(1f), onLists)
        Shortcut(t("Recientes"), R.drawable.ic_play, 0.5f, Modifier.weight(1f), onRecent)
    }
}

@Composable
private fun Shortcut(name: String, icon: Int, strength: Float, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .height(84.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Accent.copy(alpha = strength), Accent.copy(alpha = strength * 0.5f))))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), tint = OnAccent)
        Text(name, color = OnAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2)
    }
}

// ---------- Reproductor primero ----------

/** La carátula grande y los controles, con las dos canciones que siguen debajo. */
@Composable
fun NowScreen(
    state: PlayerState,
    songs: List<Song>,
    current: Song?,
    preferences: Preferences,
    bars: State<FloatArray>,
) {
    Column(Modifier.fillMaxSize()) {
        PlayerPanel(state, songs, current, preferences, bars, Modifier.fillMaxWidth().weight(1f))
        val first = state.queueIndex + 1
        val next = state.queue.drop(first).take(2)
        if (next.isNotEmpty()) {
            Text(
                t("Siguientes"), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
            )
            next.forEachIndexed { k, item ->
                Row(
                    Modifier.fillMaxWidth().clickable { state.jump(first + k) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(item.mediaId, 36.dp)
                    SongTexts(item.title, item.artist, Soft, Modifier.weight(1f).padding(start = 10.dp))
                }
            }
        }
    }
}

// ---------- Inicio con secciones ----------

/** Saludo, canciones recientes, favoritos y listas de un vistazo. */
@Composable
fun HomeSections(
    songs: List<Song>,
    state: PlayerState,
    preferences: Preferences,
    onOpenList: (String) -> Unit,
) {
    val recent = remember(songs) { songs.sortedByDescending { it.added }.take(12) }
    val favorites = remember(songs, preferences.favorites) {
        songs.filter { it.key in preferences.favorites }.take(12)
    }
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 5..11 -> "Buenos días"
        in 12..18 -> "Buenas tardes"
        else -> "Buenas noches"
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            t(greeting), color = Soft, fontSize = 24.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Shelf(t("Recientes"), recent, state, null)
        Shelf(t("Favoritos"), favorites, state, t("Toca el corazón de una canción para guardarla aquí."))
        Text(
            t("Tus listas"), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
        )
        val lists = preferences.playlists
        if (lists.isEmpty()) {
            Text(t("Crea una lista desde el menú de una canción."), color = Muted, fontSize = 13.sp)
        }
        lists.forEach { list ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpenList(list.name) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Accent.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_playlist_add), null, Modifier.size(22.dp), tint = Accent)
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(list.name, color = Soft, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text(
                        if (list.keys.size == 1) t("1 canción") else t("%d canciones", list.keys.size),
                        color = Muted, fontSize = 12.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Una fila horizontal de carátulas; al tocar una, suena la fila desde ahí. */
@Composable
private fun Shelf(title: String, songs: List<Song>, state: PlayerState, empty: String?) {
    Text(
        title, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
    )
    if (songs.isEmpty()) {
        if (empty != null) Text(empty, color = Muted, fontSize = 13.sp)
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            Column(Modifier.width(96.dp).clickable { state.play(songs, index) }) {
                Cover(song.id, 96.dp)
                Text(
                    label(song.title), color = Soft, fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
