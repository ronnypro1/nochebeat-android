package io.github.ronnypro1.nochebeat

import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.IntentSender
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Devuelve una función que borra una canción del dispositivo. Android pide su propio
 * permiso (en Android 11 o posterior, cada vez), y al terminar la quita de la app.
 */
@Composable
fun rememberSongDeleter(state: PlayerState, preferences: Preferences): (Song) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Song?>(null) }

    fun finish(song: Song) {
        state.remove(song.id)
        preferences.forget(song)
        Toast.makeText(context, t("Eliminada: %s", song.title), Toast.LENGTH_SHORT).show()
    }

    fun failed() {
        Toast.makeText(context, t("No se pudo eliminar"), Toast.LENGTH_SHORT).show()
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val song = pending
        pending = null
        if (song != null && result.resultCode == Activity.RESULT_OK) {
            if (Build.VERSION.SDK_INT >= 30) {
                finish(song) // el sistema ya la borró
            } else {
                // Android 10: con el permiso dado, ahora sí se borra.
                val done = runCatching {
                    context.contentResolver.delete(songUri(song.id), null, null)
                }.getOrDefault(0)
                if (done > 0) finish(song) else failed()
            }
        }
    }

    fun launch(sender: IntentSender) {
        launcher.launch(IntentSenderRequest.Builder(sender).build())
    }

    return { song ->
        pending = song
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                launch(
                    MediaStore.createDeleteRequest(
                        context.contentResolver,
                        listOf(songUri(song.id)),
                    ).intentSender,
                )
            } else {
                val done = context.contentResolver.delete(songUri(song.id), null, null)
                pending = null
                if (done > 0) finish(song) else failed()
            }
        } catch (e: SecurityException) {
            val recoverable = e as? RecoverableSecurityException
            if (recoverable != null) {
                launch(recoverable.userAction.actionIntent.intentSender)
            } else {
                pending = null
                failed()
            }
        } catch (e: RuntimeException) {
            pending = null
            failed()
        }
    }
}
