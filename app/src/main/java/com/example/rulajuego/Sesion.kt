// ==========================================================================
// ARCHIVO: Sesion.kt
// QUÉ ES: la "caja de herramientas" para saber QUIÉN está usando la app.
// Cualquier pantalla puede preguntar aquí:
//   - ¿hay alguien con la sesión iniciada?  -> Sesion.estaLogueado(this)
//   - ¿cómo se llama?                       -> Sesion.nombreUsuario(this)
//   - ¿cuál es su identificador (uid)?      -> Sesion.uid()
//   - abrir la pantalla de login            -> Sesion.abrirLogin(this)
//   - pintar el circulito del avatar        -> Sesion.ponerAvatar(vista)
//   - cerrar la sesión                      -> Sesion.cerrarSesion(this)
// Junta dos fuentes de información:
//   1) Firebase Authentication: sabe si hay una cuenta conectada.
//   2) SharedPreferences: un archivito dentro del móvil donde guardamos
//      una copia del nombre, la dirección y la foto para leerlos al instante.
// ==========================================================================
// "package" dice en qué carpeta (paquete) vive este archivo.
package com.example.rulajuego

// IMPORTS: traemos herramientas que están en otras librerías.
// - Context: el "contexto" de Android (la pantalla o la app); hace falta para casi todo.
// - Intent: la orden para abrir otra pantalla.
// - Bitmap: una imagen en memoria.
// - TextView: una vista de texto (el círculo del avatar es un TextView).
// - RoundedBitmapDrawableFactory: convierte una imagen en un dibujo redondo.
// - Juego: nuestra clase del catálogo; de ella usamos la función que convierte texto en foto.
// - FirebaseAuth: la parte de Firebase que gestiona las cuentas.
// - FirebaseFirestore: la base de datos de Firebase.
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.TextView
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import com.example.rulajuego.catalogo.Juego
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// "object" = solo existe UNA Sesion en toda la app (no se crean copias).
// Por eso se usa directamente escribiendo Sesion.algo(), sin crear nada.
object Sesion {
    // Nombre del archivo de SharedPreferences donde guardamos la sesión.
    // "const val" = constante: un valor fijo que nunca cambia.
    // Otras pantallas también usan este nombre (por ejemplo para leer la dirección).
    const val PREFS = "RulaJuegoPrefs"

    // Función de ayuda que abre ese archivo de preferencias.
    // "private" = solo se puede usar desde dentro de este archivo.
    // MODE_PRIVATE = solo nuestra app puede leer este archivo.
    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ¿Hay sesión iniciada? Devuelve true (sí) o false (no).
    // Exigimos DOS cosas a la vez (&& significa "y"):
    //   1) que Firebase tenga un usuario conectado (currentUser no es null)
    //   2) que tengamos su nombre guardado en el móvil.
    // Así evitamos un caso raro: cuenta conectada pero perfil sin guardar.
    fun estaLogueado(context: Context): Boolean =
        FirebaseAuth.getInstance().currentUser != null && nombreUsuario(context).isNotEmpty()

    // Devuelve el nombre del usuario guardado en el móvil.
    // getString("NOMBRE_USUARIO", "") lee la clave y, si no existe, da "" (texto vacío).
    // "?: """ significa: si aun así saliera null, usa "" (así nunca devolvemos null).
    fun nombreUsuario(context: Context): String =
        prefs(context).getString("NOMBRE_USUARIO", "") ?: ""

    // Devuelve el uid: el identificador único de la cuenta en Firebase.
    // Es como el DNI del usuario: con él se guardan sus datos (usuarios/{uid}).
    // "String?" = puede ser null. Será null si es un invitado (sin cuenta).
    // "?." = solo mira .uid si currentUser no es null (si es null, da null sin romperse).
    fun uid(): String? = FirebaseAuth.getInstance().currentUser?.uid

    // Abre la pantalla de login (LoginActivity).
    fun abrirLogin(context: Context) {
        // Intent(origen, destino) = "quiero ir de aquí a LoginActivity". startActivity la abre.
        context.startActivity(Intent(context, LoginActivity::class.java))
    }

    // Guarda en el móvil la foto de perfil (en formato texto Base64).
    // Si "foto" es "" significa que el usuario no tiene foto.
    fun guardarFotoPerfil(context: Context, foto: String) {
        // edit() = empezar a escribir; putString = guardar texto en una clave; apply() = guardar de verdad.
        prefs(context).edit().putString("FOTO_PERFIL", foto).apply()
    }

    // Pinta el circulito de la cabecera de cualquier pantalla:
    //   - si hay foto de perfil -> la foto recortada en redondo
    //   - si no hay foto        -> la primera letra del nombre sobre un círculo turquesa
    fun ponerAvatar(avatar: TextView) {
        // Sacamos el contexto de la propia vista y abrimos las preferencias.
        val context = avatar.context
        val p = prefs(context)

        // Guardamos el uid del usuario actual (null si es invitado).
        val uid = uid()

        // PASO 1: si en el móvil todavía NO hay foto guardada (por ejemplo, justo
        // después de iniciar sesión) y hay usuario, la pedimos a Firestore.
        if (!p.contains("FOTO_PERFIL") && uid != null) {
            // Leemos UNA vez el documento usuarios/{uid} de la base de datos.
            FirebaseFirestore.getInstance().collection("usuarios").document(uid).get()

                // Cuando llega la respuesta (esto tarda un poco, por eso es un "listener"):
                // guardamos el campo "foto" en el móvil y volvemos a llamar a esta misma
                // función para repintar el avatar ya con la foto.
                .addOnSuccessListener { doc ->
                    guardarFotoPerfil(context, doc.getString("foto") ?: "")
                    ponerAvatar(avatar)
                }
        }

        // PASO 2: convertimos el texto guardado en una imagen (null si no hay foto).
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
            // Fondo: el círculo turquesa de res/drawable/circulo_turquesa.xml.
            avatar.setBackgroundResource(R.drawable.circulo_turquesa)

            // Texto: la primera letra del nombre (take(1)) en mayúscula (uppercase()).
            avatar.text = nombreUsuario(context).take(1).uppercase()
        }
    }

    // Cierra la sesión del usuario.
    fun cerrarSesion(context: Context) {
        // 1) Desconecta la cuenta en Firebase.
        FirebaseAuth.getInstance().signOut()

        // 2) Borra TODO lo guardado en el móvil (nombre, dirección, foto).
        prefs(context).edit().clear().apply()
    }
}
