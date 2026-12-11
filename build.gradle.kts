// ==========================================================================
// ARCHIVO: build.gradle.kts (de la raíz del proyecto)
// QUÉ ES: configuración de Gradle común a todo el proyecto.
// Solo declara los dos plugins que usará el módulo app.
// "apply false" = están disponibles, pero no se aplican aquí (se aplican en app/build.gradle.kts).
// ==========================================================================
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.google.gms.google.services) apply false
}
