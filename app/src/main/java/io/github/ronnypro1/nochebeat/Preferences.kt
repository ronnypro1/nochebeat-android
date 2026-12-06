package io.github.ronnypro1.nochebeat

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Favoritos y opciones, guardados en el dispositivo. */
class Preferences(context: Context) {
    private val saved = context.getSharedPreferences("nochebeat", Context.MODE_PRIVATE)

    var favorites by mutableStateOf(saved.getStringSet("favorites", null)?.toSet() ?: emptySet())
        private set

    var showVoice by mutableStateOf(saved.getBoolean("show_voice", false))
        private set

    fun toggleFavorite(key: String) {
        favorites = if (key in favorites) favorites - key else favorites + key
        saved.edit().putStringSet("favorites", favorites).apply()
    }

    fun changeShowVoice(show: Boolean) {
        showVoice = show
        saved.edit().putBoolean("show_voice", show).apply()
    }
}
