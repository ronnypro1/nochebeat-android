package io.github.ronnypro1.nochebeat

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Los mismos colores neón que la versión de Linux. */
private val DarkBase = Color(0xFF0C0714)
private val DarkViolet = Color(0xFF3A0F55)
private val DarkPanel = Color(0xE6120A1E)
private val DarkSoft = Color(0xFFF6F1FB)
private val DarkMuted = Color(0xFFC9BCDC)
private val DarkOnAccent = Color(0xFF14081F)

private val LightBase = Color(0xFFFBF8FE)
private val LightViolet = Color(0xFFE9DDF7)
private val LightPanel = Color(0xF2FFFFFF)
private val LightSoft = Color(0xFF1B1226)
private val LightMuted = Color(0xFF5E5470)
private val Ink = Color(0xFF111111)

/** Fondo de la app: 0 morado (el de siempre), 1 negro puro (AMOLED), 2 claro. */
private var backgroundMode by mutableIntStateOf(0)

/** Acento Negro: en fondos oscuros es blanco y negro; en el fondo claro, un negro de verdad. */
private var blackTheme by mutableStateOf(false)

private val light: Boolean get() = backgroundMode == 2
private val pureBlack: Boolean get() = backgroundMode == 1 || (blackTheme && !light)

val Base: Color get() = when {
    light -> LightBase
    pureBlack -> Color.Black
    else -> DarkBase
}
val Violet: Color get() = when {
    light -> LightViolet
    pureBlack -> Color.Black
    else -> DarkViolet
}
val Panel: Color get() = when {
    light -> LightPanel
    pureBlack -> Color(0xE6101010)
    else -> DarkPanel
}
val Soft: Color get() = if (light) LightSoft else DarkSoft
val Muted: Color get() = if (light) LightMuted else DarkMuted

/** Color de los iconos y textos que van sobre el acento. */
val OnAccent: Color get() =
    if (!light || Accent.luminance() > 0.5f) DarkOnAccent else Color.White

class Neon(val name: String, val color: Color)

/** Los 14 colores de Linux y el Negro. */
val NeonColors = listOf(
    Neon(tk("Magenta"), Color(0xFFFF4FD8)),
    Neon(tk("Rosa"), Color(0xFFFF3D8B)),
    Neon(tk("Rojo"), Color(0xFFFF4D5E)),
    Neon(tk("Naranja"), Color(0xFFFF8A3D)),
    Neon(tk("Ámbar"), Color(0xFFFFC86B)),
    Neon(tk("Amarillo"), Color(0xFFFFE94D)),
    Neon(tk("Lima"), Color(0xFFB8FF3D)),
    Neon(tk("Verde"), Color(0xFF7EE2AC)),
    Neon(tk("Turquesa"), Color(0xFF2EF2D0)),
    Neon(tk("Cian"), Color(0xFF4CC9E8)),
    Neon(tk("Azul"), Color(0xFF5B8CFF)),
    Neon(tk("Índigo"), Color(0xFF8174FF)),
    Neon(tk("Violeta"), Color(0xFFB06BFF)),
    Neon(tk("Hielo"), Color(0xFFDBE9FF)),
    Neon(tk("Negro"), Color.Black),
)

private var chosen by mutableStateOf(NeonColors[0].color)

/** Sobre fondo claro, los neones muy brillantes se oscurecen para que se lean. */
private fun legible(color: Color): Color {
    val brightness = color.luminance()
    return if (brightness <= 0.2f) color else lerp(color, Color.Black, (brightness * 0.9f).coerceAtMost(0.62f))
}

/** El color de acento actual. Al cambiarlo, toda la pantalla se repinta. */
val Accent: Color get() = when {
    blackTheme -> if (light) Ink else DarkSoft
    light -> legible(chosen)
    else -> chosen
}

fun useAccent(color: Color) {
    chosen = color
}

fun useBlackTheme(on: Boolean) {
    // Al salir del acento Negro, la transición parte del blanco/negro y no de un negro que no se ve.
    if (blackTheme && !on && chosen == Color.Black) chosen = if (light) Ink else DarkSoft
    blackTheme = on
}

fun useBackground(mode: Int) {
    backgroundMode = mode
}

@Composable
fun NocheTheme(content: @Composable () -> Unit) {
    val isLight = light
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            // Iconos de la barra de estado oscuros sobre fondo claro, y claros sobre oscuro.
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = isLight
                controller.isAppearanceLightNavigationBars = isLight
            }
        }
    }
    val colors = if (isLight) {
        lightColorScheme(
            primary = Accent,
            onPrimary = OnAccent,
            background = Base,
            onBackground = Soft,
            surface = Base,
            onSurface = Soft,
            onSurfaceVariant = Muted,
        )
    } else {
        darkColorScheme(
            primary = Accent,
            onPrimary = OnAccent,
            background = Base,
            onBackground = Soft,
            surface = Base,
            onSurface = Soft,
            onSurfaceVariant = Muted,
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
