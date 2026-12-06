# NocheBeat para Android

Reproductor de música local con diseño neón. Versión para Android de
[NocheBeat](https://github.com/ronnypro1/nochebeat), escrita en Kotlin y Rust.

**Estado:** en desarrollo.

## Funciones

- Muestra la música del dispositivo, con carátulas y buscador
- Sigue sonando en segundo plano, con controles en la notificación y el bloqueo
- Anterior, pausa, siguiente y barra de progreso
- Aleatorio y repetir: no, lista o canción
- Favoritos
- Oculta audios de WhatsApp, grabaciones y tonos (se pueden mostrar desde el menú)
- Diseño adaptado a teléfono y tablet

## Estructura

    app/      interfaz en Kotlin (Jetpack Compose)
    core/     lógica en Rust, conectada por JNI

## Compilar

GitHub Actions compila el APK al subir cambios a `dev`. Se descarga desde la
ejecución del flujo "APK", en el archivo `nochebeat-apk`.

Probar solo la lógica:

    cargo test --manifest-path core/Cargo.toml

El APK se firma con la clave guardada en los secretos `KEYSTORE_BASE64` y
`KEYSTORE_PASSWORD` del repositorio (alias `nochebeat`).

Android 10 o posterior, procesador de 64 bits (arm64).

## Licencia

[MIT](LICENSE)
