package com.example.rulajuego

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.TextView
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import com.example.rulajuego.catalogo.Juego
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// object = solo existe una sesion en toda la app
object Sesion {
    // Nombre del archivo de SharedPreferences donde guardamos la sesión.
    // const val = constante: un valor fijo que nunca cambia.
    const val PREFS = "RulaJuegoPrefs"

    // Función de ayuda que abre ese archivo de preferencias.
    // MODE_PRIVATE = solo nuestra app puede leer este archivo.
    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ¿Hay sesión iniciada? Devuelve true o false
    //  Firebase tenga un usuario conectado (currentUser no es null)
    fun estaLogueado(context: Context): Boolean =
        FirebaseAuth.getInstance().currentUser != null && nombreUsuario(context).isNotEmpty()

    // Devuelve el nombre del usuario guardado en el móvil.
    // getString NOMBRE_USUARIO, lee la clave y, si no existe, da "".
    // ?: "" significa: si aun así saliera null, usa "" (así nunca devolvemos null).
    fun nombreUsuario(context: Context): String =
        prefs(context).getString("NOMBRE_USUARIO", "") ?: ""

    // Devuelve el uid: el identificador único de la cuenta en Firebase.
    // Es como el DNI del usuario: con él se guardan sus datos.
    // String? = puede ser null. Será null si es un invitado
    // ?. = solo mira .uid si currentUser no es null (si es null, da null sin romperse).
    fun uid(): String? = FirebaseAuth.getInstance().currentUser?.uid

    // Abre la pantalla de login, LoginActivity.
    fun abrirLogin(context: Context) {
        // Intent, origen, destino = "quiero ir de aquí a LoginActivity". startActivity la abre.
        context.startActivity(Intent(context, LoginActivity::class.java))
    }

    // Guarda en el móvil la foto de perfil.
    // Si "foto" es "" significa que el usuario no tiene foto.
    fun guardarFotoPerfil(context: Context, foto: String) {
        prefs(context).edit().putString("FOTO_PERFIL", foto).apply()
    }

    // Pinta el circulito de la cabecera de cualquier pantalla:
    //   - si hay foto de perfil -> la foto recortada en redondo
    //   - si no hay foto        -> la primera letra del nombre sobre un círculo turquesa
    fun ponerAvatar(avatar: TextView) {
        val context = avatar.context
        val p = prefs(context)

        // Guardamos el uid del usuario actual.
        val uid = uid()

        // PASO 1: si en el móvil todavía NO hay foto guardada
        if (!p.contains("FOTO_PERFIL") && uid != null) {
            // Leemos UNA vez el documento usuarios de la base de datos.
            FirebaseFirestore.getInstance().collection("usuarios").document(uid).get()

                // Cuando llega la respuesta:
                // guardamos el campo "foto" en el móvil y volvemos a llamar a esta misma
                // función para repintar el avatar ya con la foto.
                .addOnSuccessListener { doc ->
                    guardarFotoPerfil(context, doc.getString("foto") ?: "")
                    ponerAvatar(avatar)
                }
        }

        // PASO 2: convertimos el texto guardado en una imagen
        val foto = Juego.textoAFoto(p.getString("FOTO_PERFIL", "") ?: "")

        // PASO 3A: SÍ hay foto.
        if (foto != null) {
            // Recortamos un cuadrado del centro de la foto (el lado es la medida más pequeña)
            // para que al hacerla redonda no salga estirada.
            val lado = minOf(foto.width, foto.height)
            val cuadrada = Bitmap.createBitmap(foto, (foto.width - lado) / 2, (foto.height - lado) / 2, lado, lado)

            // Convertimos el cuadrado en un círculo (isCircular = true) y lo ponemos de FONDO del TextView.
            avatar.background = RoundedBitmapDrawableFactory.create(context.resources, cuadrada).apply { isCircular = true }

            // Quitamos la letra para que se vea solo la foto.
            avatar.text = ""

        // PASO 3B: NO hay foto.
        } else {
            // Fondo: el círculo turquesa de circulo_turquesa.xml.
            avatar.setBackgroundResource(R.drawable.circulo_turquesa)

            // Texto: la primera letra del nombre en mayúscula.
            avatar.text = nombreUsuario(context).take(1).uppercase()
        }
    }

    // Cierra la sesión del usuario.
    fun cerrarSesion(context: Context) {
        // 1) Desconecta la cuenta en Firebase.
        FirebaseAuth.getInstance().signOut()

        // 2) Borra lo guardado en el móvil.
        prefs(context).edit().clear().apply()
    }
}
