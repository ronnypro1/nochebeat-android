package io.github.ronnypro1.nochebeat

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Los mismos colores neón que la versión de Linux. */
val Base = Color(0xFF0C0714)
val Violet = Color(0xFF3A0F55)
val Accent = Color(0xFFFF4FD8)
val Soft = Color(0xFFF6F1FB)
val Muted = Color(0xFFC9BCDC)
val OnAccent = Color(0xFF14081F)
val Panel = Color(0xE6120A1E)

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
