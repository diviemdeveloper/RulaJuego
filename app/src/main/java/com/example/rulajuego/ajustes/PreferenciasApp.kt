package com.example.rulajuego.ajustes

import android.content.Context
import android.content.SharedPreferences

// Preferencias de Ajustes guardadas en el móvil (la sesión la gestiona Sesion.kt)
object PreferenciasApp {

    private const val NOMBRE_ARCHIVO = "rula_juego_prefs"
    private const val CLAVE_NOTIFICACIONES = "notificaciones_paqueteria"

    private fun abrir(context: Context): SharedPreferences {
        return context.getSharedPreferences(NOMBRE_ARCHIVO, Context.MODE_PRIVATE)
    }

    fun notificacionesActivadas(context: Context): Boolean {
        return abrir(context).getBoolean(CLAVE_NOTIFICACIONES, false)
    }

    fun guardarNotificaciones(context: Context, activadas: Boolean) {
        val editor = abrir(context).edit()
        editor.putBoolean(CLAVE_NOTIFICACIONES, activadas)
        editor.apply()
    }

    fun borrarTodo(context: Context) {
        val editor = abrir(context).edit()
        editor.clear()
        editor.apply()
    }
}