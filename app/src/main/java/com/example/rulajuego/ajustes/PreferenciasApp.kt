package com.example.rulajuego.ajustes

import android.content.Context
import android.content.SharedPreferences

// Gestiona el almacenamiento local de las preferencias de ajustes mediante SharedPreferences
object PreferenciasApp {
    // Define el nombre del archivo de preferencias y la clave del interruptor de notificaciones
    private const val NOMBRE_ARCHIVO = "rula_juego_prefs"
    private const val CLAVE_NOTIFICACIONES = "notificaciones_paqueteria"

    // Abre el archivo de preferencias en modo privado accesible solo por la aplicación
    private fun abrir(context: Context): SharedPreferences {
        return context.getSharedPreferences(NOMBRE_ARCHIVO, Context.MODE_PRIVATE)
    }

    // Consulta si los avisos de paquetería están activados devolviendo falso por defecto
    fun notificacionesActivadas(context: Context): Boolean {
        return abrir(context).getBoolean(CLAVE_NOTIFICACIONES, false)
    }

    // Guarda de forma asíncrona el estado del interruptor de notificaciones en el dispositivo
    fun guardarNotificaciones(context: Context, activadas: Boolean) {
        val editor = abrir(context).edit()
        editor.putBoolean(CLAVE_NOTIFICACIONES, activadas)
        editor.apply()
    }

    // Elimina todas las preferencias de configuración almacenadas sin afectar a la sesión
    fun borrarTodo(context: Context) {
        val editor = abrir(context).edit()
        editor.clear()
        editor.apply()
    }
}