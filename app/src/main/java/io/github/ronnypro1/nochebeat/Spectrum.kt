package io.github.ronnypro1.nochebeat

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Guarda las últimas muestras de audio que pasan hacia los parlantes, para dibujar
 * el visualizador sin pedir el permiso de grabar audio. El servicio escribe y la
 * pantalla lee; viven en el mismo proceso.
 */
object Spectrum {
    private const val SIZE = 1024
    private val lock = Any()
    private val ring = FloatArray(SIZE)
    private var at = 0

    /** Mezcla a mono las muestras de 16 bits y las guarda. */
    fun feed(buffer: ByteBuffer, channels: Int) {
        val count = channels.coerceAtLeast(1)
        val frame = 2 * count
        synchronized(lock) {
            while (buffer.remaining() >= frame) {
                var sum = 0
                for (channel in 0 until count) sum += buffer.getShort().toInt()
                ring[at] = sum / count / 32768f
                at = (at + 1) % SIZE
            }
        }
    }

    /** Altura de cada barra, de 0 a 1, para lo último que sonó. */
    fun bars(): FloatArray {
        val last = FloatArray(SIZE)
        synchronized(lock) {
            for (i in 0 until SIZE) last[i] = ring[(at + i) % SIZE]
        }
        return Core.spectrum(last)
    }
}

/** Deja pasar el audio igual que llega, solo copiando las muestras para [Spectrum]. */
@OptIn(UnstableApi::class)
class SpectrumTap : BaseAudioProcessor() {
    private var channels = 1

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Con otro formato el filtro queda inactivo y el sonido no se toca.
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channels = inputAudioFormat.channelCount
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        Spectrum.feed(inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN), channels)
        val output = replaceOutputBuffer(size)
        output.put(inputBuffer)
        output.flip()
    }
}
