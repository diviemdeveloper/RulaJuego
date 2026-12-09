package com.example.rulajuego

import android.content.Context
import android.content.Intent
import com.google.firebase.auth.FirebaseAuth

// Punto único para saber si hay sesión iniciada, desde cualquier pantalla.
// Uso: Sesion.estaLogueado(this), Sesion.nombreUsuario(this), Sesion.abrirLogin(this)...
object Sesion {

    const val PREFS = "RulaJuegoPrefs"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // hay sesión si Firebase tiene usuario y tenemos su nombre guardado en local
    fun estaLogueado(context: Context): Boolean =
        FirebaseAuth.getInstance().currentUser != null && nombreUsuario(context).isNotEmpty()

    fun nombreUsuario(context: Context): String =
        prefs(context).getString("NOMBRE_USUARIO", "") ?: ""

    // uid de Firebase del usuario actual (null si es invitado)
    fun uid(): String? = FirebaseAuth.getInstance().currentUser?.uid

    fun abrirLogin(context: Context) {
        context.startActivity(Intent(context, LoginActivity::class.java))
    }

    fun cerrarSesion(context: Context) {
        FirebaseAuth.getInstance().signOut()
        prefs(context).edit().clear().apply()
    }
}