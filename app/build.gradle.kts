// ==========================================================================
// ARCHIVO: app/build.gradle.kts
// QUÉ ES: la configuración de COMPILACIÓN del módulo de la app (Gradle).
// Aquí se cambia la versión de la app y se añaden librerías.
// ==========================================================================
// PLUGINS: es una app de Android, y usa Google Services (lee google-services.json
// para conectarse con nuestro proyecto de Firebase).
// "libs.plugins..." apunta a gradle/libs.versions.toml.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.gms.google.services)
}

// CONFIGURACIÓN DE ANDROID:
android {
    // viewBinding = Android genera una clase por cada layout para acceder a sus vistas
    // sin findViewById (lo usan las pantallas de chat).
    buildFeatures { viewBinding = true }

    // El paquete donde se genera la clase R (R.id, R.layout, R.color...).
    namespace = "com.example.rulajuego"

    // Versión de Android con la que se compila (37).
    compileSdk {
        version = release(37)
    }

    // DATOS DE LA APP:
    defaultConfig {
        // Identificador único de la app en el móvil y en Google Play.
        applicationId = "com.example.rulajuego"

        // minSdk 24 = funciona desde Android 7.0. targetSdk 37 = pensada para la última versión.
        minSdk = 24
        targetSdk = 37

        // versionCode = número interno (hay que subirlo en cada APK nuevo);
        // versionName = la versión que ve la gente.
        versionCode = 1
        versionName = "1.0"
    }

    // Versión de publicación (release): sin reducir ni ofuscar el código.
    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }

    // Se compila con compatibilidad Java 11.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// LIBRERÍAS que usa la app (las versiones están en gradle/libs.versions.toml):
dependencies {
    // - recyclerview: las listas
    implementation(libs.androidx.recyclerview)

    // - activity-ktx: cámara, galería, permisos (registerForActivityResult) y enableEdgeToEdge
    implementation(libs.androidx.activity.ktx)

    // - appcompat: AppCompatActivity y AlertDialog, compatibles con Android antiguos
    implementation(libs.androidx.appcompat)

    // - constraintlayout: el ConstraintLayout de las pantallas principales
    implementation(libs.androidx.constraintlayout)

    // - core-ktx: ayudas de Kotlin (ContextCompat, foto redonda...)
    implementation(libs.androidx.core.ktx)

    // - firebase-auth: cuentas con correo y contraseña
    implementation(libs.firebase.auth)

    // - firebase-firestore: la base de datos
    implementation(libs.firebase.firestore)

    // - material: componentes Material 3 (MaterialToolbar, MaterialButton, tarjetas, interruptor)
    implementation(libs.material)
}
