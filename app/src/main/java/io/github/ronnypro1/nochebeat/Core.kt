package io.github.ronnypro1.nochebeat

/** Puente con el núcleo escrito en Rust (carpeta `core/`). */
object Core {
    init {
        System.loadLibrary("nochebeat_core")
    }

    /** Cuántas barras devuelve [spectrum]. Igual que `BARS` en Rust. */
    const val BARS = 24

    external fun nextMode(mode: Int, hasQueue: Boolean): Int

    /** Dice si [latest] es una versión más nueva que [current]. */
    external fun isNewer(current: String, latest: String): Boolean

    external fun isVoiceNote(folder: String, name: String): Boolean

    /** Altura (0 a 1) de [BARS] barras para un trozo de audio mono de 1024 muestras. */
    external fun spectrum(samples: FloatArray): FloatArray

    /** Decibelios que le tocan a una frecuencia según graves, medios y agudos. */
    external fun equalizerGain(low: Float, mid: Float, high: Float, hz: Float): Float
}
