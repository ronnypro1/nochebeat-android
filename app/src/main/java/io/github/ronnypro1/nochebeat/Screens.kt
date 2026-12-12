package io.github.ronnypro1.nochebeat

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Pestaña Listas: todas las listas, o las canciones de la que está abierta. */
@Composable
fun ListsScreen(
    all: List<Song>,
    state: PlayerState,
    preferences: Preferences,
    open: String?,
    onOpen: (String?) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val opened = preferences.playlists.firstOrNull { it.name == open }

    if (opened != null) {
        val byKey = remember(all) { all.associateBy { it.key } }
        val songs = opened.keys.mapNotNull { byKey[it] }
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onOpen(null) }) { Text(t("‹ Listas")) }
                Text(opened.name, color = Soft, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    maxLines = 1, modifier = Modifier.weight(1f))
                TextButton(onClick = { deleting = opened.name }) { Text(t("Borrar")) }
            }
            if (songs.isEmpty()) {
                Hint(t("Esta lista está vacía. Toca los tres puntos de una canción para añadirla."))
            } else {
                SongList(songs, state, preferences)
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            TextButton(onClick = { creating = true }) { Text(t("+ Nueva lista")) }
            if (preferences.playlists.isEmpty()) {
                Hint(t("Aún no tienes listas. Crea una o usa los tres puntos de una canción."))
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(preferences.playlists, key = { it.name }) { list ->
                        val count = list.keys.count { key -> all.any { it.key == key } }
                        Row(
                            Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .clickable { onOpen(list.name) }
                                .padding(horizontal = 8.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(list.name, color = Soft, fontWeight = FontWeight.Bold,
                                maxLines = 1, modifier = Modifier.weight(1f))
                            Text(if (count == 1) t("1 canción") else t("%d canciones", count),
                                color = Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = t("Nueva lista"),
            onDone = { name ->
                val created = preferences.createPlaylist(name)
                if (created) creating = false
                created
            },
            onCancel = { creating = false },
        )
    }
    deleting?.let { name ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(t("¿Borrar «%s»?", name)) },
            text = { Text(t("Las canciones no se borran, solo la lista.")) },
            confirmButton = {
                TextButton(onClick = {
                    preferences.deletePlaylist(name)
                    deleting = null
                    onOpen(null)
                }) { Text(t("Borrar")) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(t("Cancelar")) } },
        )
    }
}

@Composable
fun Hint(text: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, color = Muted, textAlign = TextAlign.Center)
    }
}

private val Presets = listOf(
    tk("Plano") to Triple(0, 0, 0),
    tk("Más graves") to Triple(7, 0, 1),
    tk("Voces") to Triple(-2, 5, 2),
)

/** Pestaña Ecualizador: graves, medios y agudos, igual que en Linux. */
@Composable
fun EqualizerScreen(preferences: Preferences) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Activar ecualizador"), color = Soft, modifier = Modifier.weight(1f))
            Switch(preferences.equalizerOn, preferences::changeEqualizer)
        }
        GainSlider(t("Graves"), preferences.bass) {
            preferences.changeGains(it, preferences.middle, preferences.treble)
        }
        GainSlider(t("Medios"), preferences.middle) {
            preferences.changeGains(preferences.bass, it, preferences.treble)
        }
        GainSlider(t("Agudos"), preferences.treble) {
            preferences.changeGains(preferences.bass, preferences.middle, it)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((name, gains) in Presets) {
                val selected = preferences.bass == gains.first &&
                    preferences.middle == gains.second && preferences.treble == gains.third
                Pill(t(name), selected) {
                    preferences.changeGains(gains.first, gains.second, gains.third)
                    preferences.changeEqualizer(true)
                }
            }
        }
        Text(
            t("Se aplica a todo lo que suena en NocheBeat."),
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun GainSlider(name: String, value: Int, onChange: (Int) -> Unit) {
    Column(Modifier.padding(top = 12.dp)) {
        Row {
            Text(name, color = Soft, modifier = Modifier.weight(1f))
            Text("%+d dB".format(value), color = Accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = -12f..12f,
            steps = 23,
        )
    }
}

/** Pestaña Ajustes: color y opciones. */
@Composable
fun SettingsScreen(preferences: Preferences) {
    val context = LocalContext.current
    // Que el widget estrene el color de acento elegido.
    LaunchedEffect(preferences.accentChoice, preferences.language) { NowPlayingWidget.refresh(context, null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // Título bilingüe a propósito: se entiende aunque la app esté en otro idioma.
        ChipRow(t("Idioma / Language"), LanguageNames, preferences.language, preferences::changeLanguage)
        ChipRow(t("Interfaz"), Layouts, preferences.layout, preferences::changeLayout)
        Text(t("En la tablet, «Reproductor primero» usa el panel lateral de siempre."), color = Muted,
            fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
        Text(t("Color fijo"), color = Soft, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 4.dp))
        Text(t("Se usa cuando «Color según la carátula» está apagado."), color = Muted,
            fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
        for (row in NeonColors.chunked(7)) {
            Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (neon in row) ColorDot(neon, selected = neon.color.toArgb() == preferences.accentChoice.toArgb()) {
                    preferences.chooseAccent(neon.color)
                }
            }
        }
        var picking by remember { mutableStateOf(false) }
        val custom = NeonColors.none { it.color.toArgb() == preferences.accentChoice.toArgb() }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
            if (custom) {
                ColorDot(Neon(tk("Personalizado"), preferences.accentChoice), selected = true) { picking = true }
                Spacer(Modifier.width(10.dp))
            }
            TextButton(onClick = { picking = true }) { Text(t("Otro color…"), color = Accent) }
        }
        if (picking) {
            ColorPickerDialog(
                initial = preferences.accentChoice,
                onPick = { preferences.chooseAccent(it); picking = false },
                onDismiss = { picking = false },
            )
        }
        SwitchRow(t("Color según la carátula"), preferences.coverTheme, preferences::changeCoverTheme)
        Text(t("Fondo"), color = Soft, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(tk("Morado"), tk("Negro"), tk("Claro")).forEachIndexed { index, name ->
                val on = preferences.backgroundMode == index
                Text(
                    t(name),
                    color = if (on) OnAccent else Soft,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (on) Accent else Soft.copy(alpha = 0.1f))
                        .clickable { preferences.changeBackground(index) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        Text(t("Negro es para pantallas AMOLED. Con el fondo Claro, el color Negro es un negro de verdad."),
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
        SwitchRow(t("Mostrar visualizador"), preferences.showVisualizer, preferences::changeVisualizer)
        if (preferences.showVisualizer) {
            ChipRow(t("Forma"), VisualShapes, preferences.visualShape, preferences::changeVisualShape)
            ChipRow(t("Color de las barras"), VisualColors, preferences.visualColor, preferences::changeVisualColor)
        }
        SwitchRow(t("Widget en la pantalla de inicio"), preferences.widgetOn) {
            preferences.changeWidget(it)
            NowPlayingWidget.setEnabled(context, it)
            Toast.makeText(context, if (it) t("Widget activado") else t("Widget desactivado"), Toast.LENGTH_SHORT).show()
        }
        if (preferences.widgetOn) {
            TextButton(onClick = {
                if (!NowPlayingWidget.requestPin(context)) {
                    Toast.makeText(
                        context,
                        t("Mantén pulsada la pantalla de inicio y elige Widgets > NocheBeat"),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }) { Text(t("Añadir a la pantalla de inicio")) }
        }
        SwitchRow(t("Incluir audios y grabaciones en Canciones"), preferences.showVoice, preferences::changeShowVoice)
        SwitchRow(t("Buscar letras en internet"), preferences.onlineLyrics, preferences::changeOnlineLyrics)
        Text(t("Para las canciones que no traen letra. Envía el título y el artista a lrclib.net."),
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        SwitchRow(t("Avisar al usar la radio con datos móviles"), preferences.radioDataWarning, preferences::changeRadioDataWarning)
        SwitchRow(t("Buscar logos de radio en Google"), preferences.radioGoogleLogos, preferences::changeRadioGoogleLogos)
        Text(t("Para las emisoras sin logo. Envía la dirección del sitio web de la emisora a Google."),
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        SwitchRow(t("Avisar de versiones nuevas"), preferences.checkUpdates, preferences::changeCheckUpdates)
        UpdateCheck()
        BackupSection(preferences)
        SleepTimer(preferences)
    }
}

@Composable
private fun ColorDot(neon: Neon, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(neon.color)
            .border(
                if (selected) 3.dp else if (neon.color == Color.Black) 1.dp else 0.dp,
                if (selected) Soft else Muted,
                CircleShape,
            )
            .semantics { contentDescription = t(neon.name) }
            .clickable(onClick = onClick),
    ) {}
}

/** Selector de color libre: tono, intensidad y brillo (sin llegar a oscuros que no se vean). */
@Composable
private fun ColorPickerDialog(initial: Color, onPick: (Color) -> Unit, onDismiss: () -> Unit) {
    val start = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var saturation by remember { mutableFloatStateOf(start[1].coerceIn(0f, 1f)) }
    var brightness by remember { mutableFloatStateOf(start[2].coerceIn(0.35f, 1f)) }
    val color = Color.hsv(hue, saturation, brightness)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Otro color")) },
        text = {
            Column {
                Box(
                    Modifier.fillMaxWidth().height(56.dp)
                        .clip(RoundedCornerShape(16.dp)).background(color),
                )
                Text(t("Tono"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                Box(
                    Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(List(7) { Color.hsv(it * 60f, 1f, 1f) })),
                )
                Slider(hue, { hue = it }, valueRange = 0f..360f)
                Text(t("Intensidad"), color = Muted, fontSize = 13.sp)
                Slider(saturation, { saturation = it })
                Text(t("Brillo"), color = Muted, fontSize = 13.sp)
                Slider(brightness, { brightness = it }, valueRange = 0.35f..1f)
            }
        },
        confirmButton = { TextButton(onClick = { onPick(color) }) { Text(t("Aceptar"), color = Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancelar"), color = Muted) } },
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Soft, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

/** Temporizador para dormir: pausa la música pasado un rato. */
@Composable
private fun SleepTimer(preferences: Preferences) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(preferences.sleepAt) {
        while (preferences.sleepAt > 0L) {
            now = System.currentTimeMillis()
            if (now >= preferences.sleepAt) {
                preferences.setSleep(0) // ya se pausó
                break
            }
            delay(1000)
        }
    }
    Text(t("Temporizador para dormir"), color = Soft, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
    Row {
        for (minutes in listOf(15, 30, 60)) Pill(t("%d min", minutes), false) { preferences.setSleep(minutes) }
        Pill(t("Apagar"), preferences.sleepAt == 0L) { preferences.setSleep(0) }
    }
    if (preferences.sleepAt > 0L) {
        val left = ((preferences.sleepAt - now) / 1000).coerceAtLeast(0)
        Text(t("La música se pausa en %d:%02d", left / 60, left % 60),
            color = Accent, fontSize = 13.sp)
    }
}

/** Botón para buscar una versión nueva ahora mismo. */
@Composable
private fun UpdateCheck() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 0 sin buscar, 1 buscando, 2 hay versión nueva, 3 ya está al día
    var status by remember { mutableIntStateOf(0) }
    var foundVersion by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }
    val searching = status == 1
    val message = when (status) {
        1 -> t("Buscando…")
        2 -> t("Hay una versión nueva: %s", foundVersion)
        3 -> t("Ya tienes la última versión (%s)", installedVersion(context))
        else -> t("Versión instalada: %s", installedVersion(context))
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(message, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        TextButton(
            enabled = !searching,
            onClick = {
                status = 1
                scope.launch {
                    val found = withContext(Dispatchers.IO) { checkForUpdate(context) }
                    foundVersion = found?.version ?: ""
                    release = found
                    status = if (found != null) 2 else 3
                }
            },
        ) { Text(t("Buscar ahora")) }
    }
    // Con una versión nueva, el mismo aviso de la pantalla principal: Descargar e Instalar.
    if (status == 2) release?.let { UpdateBanner(it) { status = 0 } }
}

/** Fila de opciones para elegir una; la marcada se pinta con el color de acento. */
@Composable
private fun ChipRow(title: String, names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Text(title, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        names.forEachIndexed { index, name ->
            val on = selected == index
            Text(
                t(name),
                color = if (on) OnAccent else Soft,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (on) Accent else Soft.copy(alpha = 0.1f))
                    .clickable { onSelect(index) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/** Guardar y recuperar favoritos y listas en un archivo. */
@Composable
private fun BackupSection(preferences: Preferences) {
    val context = LocalContext.current
    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val done = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(preferences.exportBackup().toByteArray())
                } != null
            }.getOrDefault(false)
            Toast.makeText(context, if (done) t("Respaldo guardado") else t("No se pudo guardar"), Toast.LENGTH_SHORT).show()
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            }.getOrNull()
            val done = text != null && preferences.importBackup(text)
            Toast.makeText(
                context,
                if (done) t("Respaldo recuperado") else t("Ese archivo no es un respaldo de NocheBeat"),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    Text(t("Respaldo"), color = Soft, modifier = Modifier.padding(top = 14.dp))
    Text(t("Guarda tus favoritos y listas en un archivo. Al recuperarlo se suman a lo que ya tienes."),
        color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 2.dp))
    Row {
        TextButton(onClick = { save.launch(t("nochebeat-respaldo.json")) }) { Text(t("Guardar respaldo")) }
        TextButton(onClick = { restore.launch(arrayOf("application/json", "text/*", "*/*")) }) {
            Text(t("Recuperar respaldo"))
        }
    }
}
