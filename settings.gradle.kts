// ==========================================================================
// ARCHIVO: settings.gradle.kts
// QUÉ ES: el PRIMER archivo que lee Gradle: de dónde descargar las cosas,
// cómo se llama el proyecto y qué módulos tiene.
// ==========================================================================
// DE DÓNDE SE DESCARGAN LOS PLUGINS de Gradle:
pluginManagement {
    repositories {
        // el repositorio de Google (solo para paquetes de Android, Google y AndroidX),
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }

        // Maven Central y el portal de plugins de Gradle.
        mavenCentral()
        gradlePluginPortal()
    }
}

// Plugin que permite a Gradle descargar solo la versión de Java que necesite.
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// DE DÓNDE SE DESCARGAN LAS LIBRERÍAS: Google y Maven Central.
// FAIL_ON_PROJECT_REPOS = obliga a declararlos solo aquí y no en cada módulo.
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

// Nombre del proyecto y su único módulo: la carpeta "app".
rootProject.name = "RulaJuego"
include(":app")
