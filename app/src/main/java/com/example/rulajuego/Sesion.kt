package com.example.rulajuego

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.TextView
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import com.example.rulajuego.catalogo.Juego
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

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

    // Foto de perfil guardada en local (Base64). "" = sin foto
    fun guardarFotoPerfil(context: Context, foto: String) {
        prefs(context).edit().putString("FOTO_PERFIL", foto).apply()
    }

    // Avatar de la cabecera: la foto de perfil en redondo o, si no hay, la inicial del nombre.
    // La primera vez (por ejemplo, tras iniciar sesión) trae la foto de Firestore.
    fun ponerAvatar(avatar: TextView) {
        val context = avatar.context
        val p = prefs(context)
        val uid = uid()
        if (!p.contains("FOTO_PERFIL") && uid != null) {
            FirebaseFirestore.getInstance().collection("usuarios").document(uid).get()
                .addOnSuccessListener { doc ->
                    guardarFotoPerfil(context, doc.getString("foto") ?: "")
                    ponerAvatar(avatar)
                }
        }
        val foto = Juego.textoAFoto(p.getString("FOTO_PERFIL", "") ?: "")
        if (foto != null) {
            // recorte cuadrado del centro para que el círculo no se deforme
            val lado = minOf(foto.width, foto.height)
            val cuadrada = Bitmap.createBitmap(foto, (foto.width - lado) / 2, (foto.height - lado) / 2, lado, lado)
            avatar.background = RoundedBitmapDrawableFactory.create(context.resources, cuadrada).apply { isCircular = true }
            avatar.text = ""
        } else {
            avatar.setBackgroundResource(R.drawable.circulo_turquesa)
            avatar.text = nombreUsuario(context).take(1).uppercase()
        }
    }

    fun cerrarSesion(context: Context) {
        FirebaseAuth.getInstance().signOut()
        prefs(context).edit().clear().apply()
    }
}