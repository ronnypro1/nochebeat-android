package io.github.ronnypro1.nochebeat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Base = Color(0xFF0C0714)
private val Violet = Color(0xFF3A0F55)
private val Accent = Color(0xFFFF4FD8)
private val Soft = Color(0xFFF6F1FB)
private val Muted = Color(0xFFC9BCDC)
private val OnAccent = Color(0xFF14081F)

/** Los nombres siguen el orden de `Mode` en Rust. */
private val ModeNames = listOf("No repetir", "Repetir lista", "Repetir cola", "Repetir canción")

@Composable
fun HomeScreen() {
    var mode by rememberSaveable { mutableIntStateOf(1) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Violet, Base)))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = null,
            modifier = Modifier
                .size(180.dp)
                .shadow(32.dp, RoundedCornerShape(40.dp), ambientColor = Accent, spotColor = Accent),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            "NocheBeat",
            style = TextStyle(
                color = Accent,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(color = Accent, blurRadius = 28f),
            ),
        )
        Text(
            "Primera versión de prueba. Todavía no reproduce música.",
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = { mode = Core.nextMode(mode) },
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
            modifier = Modifier.widthIn(min = 220.dp).height(56.dp),
        ) {
            Text(ModeNames[mode], fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Text("El cambio de modo lo calcula Rust.", color = Soft, textAlign = TextAlign.Center)
    }
}
