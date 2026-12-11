// ==========================================================================
// ARCHIVO: catalogo/Juego.kt
// QUÉ ES: el "molde" de un JUEGO del catálogo. Cada juego que leemos de la
// colección "juegos" de Firestore se convierte en un objeto Juego.
// También tiene funciones de ayuda para las FOTOS (pasarlas a texto y al revés)
// y para elegir la imagen de cada juego.
// ==========================================================================
package com.example.rulajuego.catalogo

// IMPORTS: imágenes (Bitmap, BitmapFactory), Base64 (convertir bytes en texto),
// ImageView, el documento de Firestore, un "flujo" de bytes y Locale (formato de números).
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.ImageView
import com.example.rulajuego.R
import com.google.firebase.firestore.DocumentSnapshot
import java.io.ByteArrayOutputStream
import java.util.Locale

// "data class" = una clase pensada SOLO para guardar datos.
// Cada "val" es un dato del juego (val = no cambia una vez creado):
data class Juego(
    // id = el identificador del documento en Firestore.
    val id: String,

    // titulo = el nombre del juego.
    val titulo: String,

    // plataforma = la familia: PlayStation, Xbox, Nintendo o PC (la usa el filtro "Consolas").
    val plataforma: String,

    // consola = la consola concreta: PlayStation 5, Nintendo Switch...
    val consola: String,

    // modalidad = "alquiler", "prestamo" o "intercambio".
    val modalidad: String,

    // estado = estado físico (Como nuevo, Buen estado...). descripcion = texto libre.
    val estado: String,
    val descripcion: String,

    // precioDia = euros por día (solo en alquiler). Double = número con decimales.
    val precioDia: Double,

    // Datos del dueño: su uid, su nombre y su valoración.
    val duenoId: String,
    val duenoNombre: String,
    val duenoValoracion: Double,

    // caratula = nombre de una imagen de ejemplo (call, kart, halo...). Vacío en los juegos publicados.
    val caratula: String,

    // foto = la foto de la cámara convertida en texto (Base64). Vacío si no tiene.
    val foto: String,

    // disponible = si se ve en el catálogo (true/false).
    val disponible: Boolean,

    // fecha = segundos de la fecha de publicación (para ordenar de más nuevo a más viejo).
    val fecha: Long
) {
    // PROPIEDADES CALCULADAS: no se guardan, se calculan cada vez que se piden ("get()").
    // tipo = el nombre bonito de la modalidad para mostrar en pantalla.
    val tipo: String
        get() = when (modalidad) {
            "alquiler" -> "Alquiler"
            "prestamo" -> "Préstamo"
            else -> "Intercambio"
        }

    // consolaCorta = la etiqueta pequeña sobre la carátula:
    // "PlayStation 5" -> "PS5"; cualquier Switch -> "SWITCH"; cualquier Xbox -> "XBOX".
    val consolaCorta: String
        get() = when {
            consola.startsWith("PlayStation ") -> "PS" + consola.removePrefix("PlayStation ")
            consola.contains("Switch", ignoreCase = true) -> "SWITCH"
            consola.startsWith("Xbox", ignoreCase = true) -> "XBOX"
            else -> consola.uppercase()
        }

    // valoracionTexto = la valoración como texto:
    // 0 -> "Nuevo"; número entero (5.0) -> "5"; con decimales -> "4.9".
    // "% 1.0 == 0.0" = el resto de dividir entre 1 es 0, o sea, no tiene decimales.
    val valoracionTexto: String
        get() = when {
            duenoValoracion <= 0.0 -> "Nuevo"
            duenoValoracion % 1.0 == 0.0 -> duenoValoracion.toInt().toString()
            else -> String.format(Locale.US, "%.1f", duenoValoracion)
        }

    // precioTexto = el precio con formato español, por ejemplo "2,50€/día".
    val precioTexto: String
        get() = String.format(Locale("es", "ES"), "%.2f€/día", precioDia)

    // companion object = funciones que se usan con el nombre de la clase: Juego.desde(...), Juego.fotoATexto(...)...
    companion object {
        // Convierte un documento de Firestore en un Juego.
        // Devuelve null si el documento no tiene título (lo descartamos).
        fun desde(doc: DocumentSnapshot): Juego? {
            // Si no hay título, salimos devolviendo null.
            val titulo = doc.getString("titulo") ?: return null

            // Creamos el Juego campo a campo. Cada "?: valor" es el valor por defecto
            // si el campo no existe en el documento (así un campo que falte no rompe la app).
            return Juego(
                id = doc.id,
                titulo = titulo,
                plataforma = doc.getString("plataforma") ?: "",
                consola = doc.getString("consola") ?: "",
                modalidad = doc.getString("modalidad") ?: "intercambio",
                estado = doc.getString("estado") ?: "",
                descripcion = doc.getString("descripcion") ?: "",
                precioDia = doc.getDouble("precioDia") ?: 0.0,
                duenoId = doc.getString("duenoId") ?: "",
                duenoNombre = doc.getString("duenoNombre") ?: "",
                duenoValoracion = doc.getDouble("duenoValoracion") ?: 0.0,
                caratula = doc.getString("caratula") ?: "",
                foto = doc.getString("foto") ?: "",
                disponible = doc.getBoolean("disponible") ?: true,

                // Un juego recién publicado aún no tiene la fecha del servidor:
                // le damos el número más grande posible para que salga el PRIMERO de la lista.
                fecha = doc.getTimestamp("fechaPublicacion")?.seconds ?: Long.MAX_VALUE
            )
        }

        // Medida máxima (en píxeles) del lado más largo de las fotos que guardamos.
        // Pequeña a propósito: Firestore admite como mucho 1 MB por documento.
        private const val LADO_MAXIMO_FOTO = 480

        // Convierte una foto en TEXTO para poder guardarla dentro de un documento de Firestore.
        // (Guardar archivos en Firebase Storage exige el plan de pago, por eso lo hacemos así.)
        fun fotoATexto(foto: Bitmap): String {
            // PASO 1: calculamos cuánto hay que encogerla (1 = no hace falta encoger).
            val escala = minOf(1f, LADO_MAXIMO_FOTO.toFloat() / maxOf(foto.width, foto.height))

            // PASO 2: si es más grande que 480, la encogemos manteniendo la proporción.
            val reducida = if (escala < 1f) Bitmap.createScaledBitmap(
                foto, (foto.width * escala).toInt(), (foto.height * escala).toInt(), true
            ) else foto

            // PASO 3: la comprimimos en JPEG con calidad 75 (de 100) dentro de una lista de bytes.
            val bytes = ByteArrayOutputStream()
            reducida.compress(Bitmap.CompressFormat.JPEG, 75, bytes)

            // PASO 4: convertimos esos bytes en texto Base64 (NO_WRAP = sin saltos de línea).
            return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        }

        // El camino contrario: convierte el texto Base64 en una imagen.
        // Devuelve null si el texto está vacío o roto.
        fun textoAFoto(texto: String): Bitmap? {
            if (texto.isEmpty()) return null

            // "try / catch" = intenta hacerlo; si da error, en vez de cerrarse la app devuelve null.
            return try {
                val bytes = Base64.decode(texto, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } catch (e: IllegalArgumentException) {
                null
            }
        }

        // Pone en una imagen de la pantalla: la foto si la tiene; si no, la carátula de ejemplo o el logo.
        fun ponerImagen(vista: ImageView, foto: String, caratula: String) {
            val bitmap = textoAFoto(foto)
            if (bitmap != null) vista.setImageBitmap(bitmap)
            else vista.setImageResource(caratulaRes(caratula))
        }

        // Traduce el nombre de la carátula a la imagen de res/drawable que le corresponde.
        // Si no coincide con ninguna, devuelve el logo de RulaJuego.
        fun caratulaRes(caratula: String): Int = when (caratula) {
            "call" -> R.drawable.call
            "kart" -> R.drawable.kart
            "halo" -> R.drawable.halo
            "gears_of_war" -> R.drawable.gears_of_war
            "god_of_war" -> R.drawable.god_of_war
            "vice_city" -> R.drawable.vice_city
            else -> R.drawable.logo_rula_juego
        }
    }
}
