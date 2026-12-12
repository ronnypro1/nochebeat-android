plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La clave propia llega por variables de entorno; nunca está en el código.
val keystore: String? = System.getenv("NB_KEYSTORE")

android {
    namespace = "io.github.ronnypro1.nochebeat"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.ronnypro1.nochebeat"
        minSdk = 29
        targetSdk = 35
        // Minutos desde 1970: siempre sube, aunque se cambie de repositorio.
        versionCode = (System.currentTimeMillis() / 60_000).toInt()
        versionName = "0.23.1"
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (keystore != null) {
            create("propia") {
                storeFile = file(keystore)
                storePassword = System.getenv("NB_KEYSTORE_PASSWORD")
                keyAlias = "nochebeat"
                keyPassword = System.getenv("NB_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Sin la clave (por ejemplo, en un fork) se firma con la de pruebas.
            signingConfig = signingConfigs.getByName(if (keystore != null) "propia" else "debug")
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    val compose = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(compose)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.guava:guava:33.3.1-android")
}
