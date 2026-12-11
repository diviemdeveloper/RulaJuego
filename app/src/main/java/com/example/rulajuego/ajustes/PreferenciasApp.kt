// ==========================================================================
// ARCHIVO: ajustes/PreferenciasApp.kt
// QUÉ ES: guarda en el móvil las PREFERENCIAS DE AJUSTES (ahora mismo, si los
// avisos de paquetería están activados).
// Usa su PROPIO archivo de SharedPreferences ("rula_juego_prefs"), separado
// del de la sesión (Sesion.kt usa "RulaJuegoPrefs"). Así "Restaurar" borra
// las preferencias sin cerrar la sesión.
// ==========================================================================
package com.example.rulajuego.ajustes

// IMPORTS: Context y SharedPreferences (el archivito de clave-valor del móvil).
import android.content.Context
import android.content.SharedPreferences

// "object" = solo hay uno en toda la app.
object PreferenciasApp {
    // Constantes: el nombre del archivo y el de la clave donde guardamos el interruptor.
    private const val NOMBRE_ARCHIVO = "rula_juego_prefs"
    private const val CLAVE_NOTIFICACIONES = "notificaciones_paqueteria"

    // Abre el archivo de preferencias (privado: solo esta app lo puede leer).
    private fun abrir(context: Context): SharedPreferences {
        return context.getSharedPreferences(NOMBRE_ARCHIVO, Context.MODE_PRIVATE)
    }

    // ¿Están activados los avisos? Si nunca se ha guardado, false.
    fun notificacionesActivadas(context: Context): Boolean {
        return abrir(context).getBoolean(CLAVE_NOTIFICACIONES, false)
    }

    // Guarda si los avisos están activados: edit() -> putBoolean() -> apply().
    fun guardarNotificaciones(context: Context, activadas: Boolean) {
        val editor = abrir(context).edit()
        editor.putBoolean(CLAVE_NOTIFICACIONES, activadas)
        editor.apply()
    }

    // Borra todas las preferencias de Ajustes (clear) y lo guarda (apply).
    fun borrarTodo(context: Context) {
        val editor = abrir(context).edit()
        editor.clear()
        editor.apply()
    }
}
