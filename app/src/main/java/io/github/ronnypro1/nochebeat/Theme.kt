package io.github.ronnypro1.nochebeat

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Los mismos colores neón que la versión de Linux. */
private val DarkBase = Color(0xFF0C0714)
private val DarkViolet = Color(0xFF3A0F55)
private val DarkPanel = Color(0xE6120A1E)
val Soft = Color(0xFFF6F1FB)
val Muted = Color(0xFFC9BCDC)
val OnAccent = Color(0xFF14081F)

/** Con el fondo negro (o el acento Negro), las superficies pasan a negro puro. */
private var blackTheme by mutableStateOf(false)
private var blackBackground by mutableStateOf(false)
private val pureBlack: Boolean get() = blackTheme || blackBackground

val Base: Color get() = if (pureBlack) Color.Black else DarkBase
val Violet: Color get() = if (pureBlack) Color.Black else DarkViolet
val Panel: Color get() = if (pureBlack) Color(0xE6101010) else DarkPanel

class Neon(val name: String, val color: Color)

/**
 * Los 14 colores de Linux y el Negro. El Negro es un tema en blanco y negro:
 * fondo negro y detalles en blanco, porque un acento negro no se vería.
 */
val NeonColors = listOf(
    Neon("Magenta", Color(0xFFFF4FD8)),
    Neon("Rosa", Color(0xFFFF3D8B)),
    Neon("Rojo", Color(0xFFFF4D5E)),
    Neon("Naranja", Color(0xFFFF8A3D)),
    Neon("Ámbar", Color(0xFFFFC86B)),
    Neon("Amarillo", Color(0xFFFFE94D)),
    Neon("Lima", Color(0xFFB8FF3D)),
    Neon("Verde", Color(0xFF7EE2AC)),
    Neon("Turquesa", Color(0xFF2EF2D0)),
    Neon("Cian", Color(0xFF4CC9E8)),
    Neon("Azul", Color(0xFF5B8CFF)),
    Neon("Índigo", Color(0xFF8174FF)),
    Neon("Violeta", Color(0xFFB06BFF)),
    Neon("Hielo", Color(0xFFDBE9FF)),
    Neon("Negro", Color.Black),
)

private var chosen by mutableStateOf(NeonColors[0].color)

/** El color de acento actual. Al cambiarlo, toda la pantalla se repinta. */
val Accent: Color get() = chosen

fun useAccent(color: Color) {
    chosen = color
}

/** Acento Negro: todo en blanco y negro. */
fun useBlackTheme(on: Boolean) {
    blackTheme = on
}

fun useBlackBackground(on: Boolean) {
    blackBackground = on
}

@Composable
fun NocheTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = OnAccent,
            background = Base,
            onBackground = Soft,
            surface = Base,
            onSurface = Soft,
            onSurfaceVariant = Muted,
        ),
        content = content,
    )
}
