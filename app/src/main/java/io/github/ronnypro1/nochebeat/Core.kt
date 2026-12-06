package io.github.ronnypro1.nochebeat

/** Puente con el núcleo escrito en Rust (carpeta `core/`). */
object Core {
    init {
        System.loadLibrary("nochebeat_core")
    }

    external fun nextMode(mode: Int, hasQueue: Boolean): Int

    external fun isVoiceNote(folder: String, name: String): Boolean
}
