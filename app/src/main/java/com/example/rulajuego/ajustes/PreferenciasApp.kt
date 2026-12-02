package com.example.rulajuego.ajustes

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object PreferenciasApp {

    private const val NOMBRE_ARCHIVO = "rula_juego_prefs"

    const val CLAVE_NOTIFICACIONES = "notificaciones_paqueteria"
    const val CLAVE_SESION_INICIADA = "sesion_iniciada"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(NOMBRE_ARCHIVO, Context.MODE_PRIVATE)

    fun notificacionesActivadas(context: Context): Boolean =
        prefs(context).getBoolean(CLAVE_NOTIFICACIONES, false)

    fun guardarNotificaciones(context: Context, activadas: Boolean) {
        prefs(context).edit { putBoolean(CLAVE_NOTIFICACIONES, activadas) }
    }

    fun sesionIniciada(context: Context): Boolean =
        prefs(context).getBoolean(CLAVE_SESION_INICIADA, false)

    fun guardarSesion(context: Context, iniciada: Boolean) {
        prefs(context).edit { putBoolean(CLAVE_SESION_INICIADA, iniciada) }
    }

    fun borrarTodo(context: Context) {
        prefs(context).edit { clear() }
    }
}