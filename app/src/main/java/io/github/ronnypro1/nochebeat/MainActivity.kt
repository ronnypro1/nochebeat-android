package io.github.ronnypro1.nochebeat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.graphics.Color as AndroidColor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        // Antes de dibujar, para que el color elegido ya esté puesto.
        val preferences = Preferences(this)
        UpdateWorker.schedule(applicationContext, preferences.checkUpdates)
        setContent { NocheTheme { HomeScreen(preferences) } }
    }
}
