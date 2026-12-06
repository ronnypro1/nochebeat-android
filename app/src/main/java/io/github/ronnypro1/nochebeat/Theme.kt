package io.github.ronnypro1.nochebeat

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Los mismos colores neón que la versión de Linux. */
val Base = Color(0xFF0C0714)
val Violet = Color(0xFF3A0F55)
val Soft = Color(0xFFF6F1FB)
val Muted = Color(0xFFC9BCDC)
val OnAccent = Color(0xFF14081F)
val Panel = Color(0xE6120A1E)

class Neon(val name: String, val color: Color)

/** Los 14 colores que se pueden elegir en Ajustes, como en Linux. */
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
)

private var chosen by mutableStateOf(NeonColors[0].color)

/** El color de acento actual. Al cambiarlo, toda la pantalla se repinta. */
val Accent: Color get() = chosen

fun useAccent(color: Color) {
    chosen = color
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
