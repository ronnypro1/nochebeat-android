# NocheBeat para Android

Reproductor de música local con diseño neón. Versión para Android de
[NocheBeat](https://github.com/ronnypro1/nochebeat), escrita en Kotlin y Rust.

**Estado:** en desarrollo.

<p align="center">
  <img src="docs/demo-phone.gif" alt="NocheBeat en un teléfono" width="260">
  &nbsp;&nbsp;
  <img src="docs/demo-tablet.gif" alt="NocheBeat en una tablet" width="520">
</p>

<p align="center">
  <img src="docs/android-phone_songs.png" width="150">
  <img src="docs/android-phone_player.png" width="150">
  <img src="docs/android-phone_lists.png" width="150">
  <img src="docs/android-phone_queue.png" width="150">
  <img src="docs/android-phone_eq.png" width="150">
  <img src="docs/android-phone_settings.png" width="150">
</p>

<p align="center"><img src="docs/android-tablet.png" alt="NocheBeat en una tablet" width="640"></p>

> Capturas reales de la app con canciones de demostración inventadas.

## Descargar

Baja el APK de la última versión desde [Releases](https://github.com/ronnypro1/nochebeat-android/releases/latest) e instálalo. Una vez instalada, la app avisa cuando hay una versión nueva y la descarga e instala ella misma, con una barra de progreso.

### Si Android te muestra avisos

NocheBeat no está en Play Store, así que Android pide algunas confirmaciones. Son normales:

- **«Instalar apps desconocidas»** (aviso rojo de Peligro): es un permiso que se da una sola vez, al navegador o a NocheBeat, para poder instalar el APK. Actívalo y vuelve atrás.
- **Google Play Protect, «Se recomienda analizar la app»**: aparece con cualquier app que no viene de Play Store y que Google aún no conoce. Toca **Analizar app** y sigue. No significa que tenga virus.

El código es público y cada APK lo compila GitHub Actions desde este repositorio.

## Funciones

- Muestra la música del dispositivo, con carátulas y buscador
- Sigue sonando en segundo plano, con controles en la notificación y el bloqueo
- Anterior, pausa, siguiente y barra de progreso
- Radio, logos: los de [Radio Browser](https://www.radio-browser.info/); si una emisora no trae, puedes dejar que se busque el ícono de su sitio web en Google (se apaga en Ajustes; solo se envía la dirección del sitio de la emisora)
- Letras: las que trae el archivo (MP3, M4A y FLAC) o, si lo activas, buscadas en internet con [LRCLIB](https://github.com/tranxuanthang/lrclib); con tiempos, la línea que suena se resalta y puedes tocar una para saltar a ella
- Aleatorio y repetir: no, lista o canción
- Al abrir, deja lista la última canción en el segundo donde se quedó
- Cola de reproducción: saltar, subir, bajar o quitar canciones, y "Reproducir a continuación"
- Ordenar por título, artista o más recientes
- Temporizador para dormir (15, 30 o 60 minutos), también con la app cerrada
- Radio por internet (emisoras de radio-browser.info): buscar, elegir país y género, logo de cada emisora, favoritas que se pueden ordenar, aviso al usar datos móviles, volver a la última emisora, título de la canción en vivo y reconexión automática
- Aviso de versiones nuevas, también con la app cerrada (revisa cada 6 horas; se puede apagar en Ajustes)
- Favoritos y listas de reproducción (se añaden desde los tres puntos de cada canción)
- Color que cambia según la carátula de la canción, 14 colores neón fijos, el tema Negro (blanco y negro) o cualquier color con «Otro color…»
- Fondo morado, negro puro (para pantallas AMOLED) o claro
- Cuatro interfaces a elegir en Ajustes: Actual, Clásica (buscador, atajos y pestañas de texto), Reproductor primero e Inicio con secciones
- Pantalla grande del reproductor: toca o desliza hacia arriba la barra de abajo
- Ecualizador de graves, medios y agudos, con ajustes rápidos
- Visualizador que se mueve con el sonido, hecho en Rust sin pedir permiso de micrófono, con barras finas, bloques o anillo alrededor de la carátula, y 4 colores (el tuyo, degradado, arcoíris o por altura), a elegir en Ajustes
- Eliminar canciones y audios del dispositivo desde el menú de los tres puntos, con confirmación y el permiso de Android
- Widget 4×2 para la pantalla de inicio: carátula, título, artista y botones repetir, anterior, reproducir, siguiente y favorito, con el fondo teñido por la carátula; se activa y se añade desde Ajustes
- Buscador en forma de píldora y orden por título, artista o recientes con botones
- Español e inglés: en Ajustes, «Idioma / Language» (Automático, Español o English); el cambio se ve al instante, también en el widget. En Automático usa el idioma del teléfono (español, o inglés en cualquier otro caso)
- Sección Álbumes: cuadrícula con carátula, número de canciones y botón de reproducir
- Sección Carpetas para navegar la música por las carpetas del dispositivo
- Respaldo de favoritos y listas en un archivo (guardar y recuperar desde Ajustes)
- Animaciones: carátula que late con los graves, corazón, botón de reproducir y cambios de pestaña
- Separa los audios de WhatsApp, TikTok, las grabaciones y los tonos en su propia sección «Audios» (se pueden incluir también en Canciones desde Ajustes)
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

Copyright (C) 2026 ronnypro1. NocheBeat es software libre: puedes usarlo, estudiarlo, copiarlo y mejorarlo
bajo los términos de la [GNU GPL v3](LICENSE). Si publicas una versión modificada, debe seguir con la misma licencia
y con su código disponible.
