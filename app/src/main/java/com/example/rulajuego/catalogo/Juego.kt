package com.example.rulajuego.catalogo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.ImageView
import com.example.rulajuego.R
import com.google.firebase.firestore.DocumentSnapshot
import java.io.ByteArrayOutputStream
import java.util.Locale

// Un juego de la colección "juegos" de Firestore (campos de MODELO_DATOS.md)
data class Juego(
    val id: String,
    val titulo: String,
    val plataforma: String,      // PlayStation, Xbox, Nintendo o PC (filtro "Consolas")
    val consola: String,         // PS5, Switch, Xbox Series X...
    val modalidad: String,       // alquiler, prestamo o intercambio
    val estado: String,
    val descripcion: String,
    val precioDia: Double,
    val duenoId: String,
    val duenoNombre: String,
    val duenoValoracion: Double,
    val caratula: String,        // imagen de ejemplo (call, kart, halo...); vacío en los publicados
    val foto: String,            // foto hecha con la cámara al publicar (JPEG en Base64); vacío si no hay
    val disponible: Boolean,
    val fecha: Long              // segundos de fechaPublicacion, para ordenar
) {
    // Texto de la etiqueta de la tarjeta y de la ficha
    val tipo: String
        get() = when (modalidad) {
            "alquiler" -> "Alquiler"
            "prestamo" -> "Préstamo"
            else -> "Intercambio"
        }

    // Etiqueta corta sobre la carátula (PS5, SWITCH, XBOX...)
    val consolaCorta: String
        get() = when {
            consola.startsWith("PlayStation ") -> "PS" + consola.removePrefix("PlayStation ")
            consola.contains("Switch", ignoreCase = true) -> "SWITCH"
            consola.startsWith("Xbox", ignoreCase = true) -> "XBOX"
            else -> consola.uppercase()
        }

    // Valoración del dueño: "4.9", "5" o "Nuevo" si aún no tiene
    val valoracionTexto: String
        get() = when {
            duenoValoracion <= 0.0 -> "Nuevo"
            duenoValoracion % 1.0 == 0.0 -> duenoValoracion.toInt().toString()
            else -> String.format(Locale.US, "%.1f", duenoValoracion)
        }

    val precioTexto: String
        get() = String.format(Locale("es", "ES"), "%.2f€/día", precioDia)

    companion object {
        // Convierte un documento de Firestore en Juego (null si le falta el título)
        fun desde(doc: DocumentSnapshot): Juego? {
            val titulo = doc.getString("titulo") ?: return null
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
                // un juego recién publicado aún no tiene la hora del servidor: va el primero
                fecha = doc.getTimestamp("fechaPublicacion")?.seconds ?: Long.MAX_VALUE
            )
        }

        // Lado más largo de la foto guardada: pequeña para que el documento pese poco
        // (Firestore admite hasta 1 MiB por documento)
        private const val LADO_MAXIMO_FOTO = 480

        // Foto de la cámara -> texto Base64 (JPEG reducido) para guardarlo en Firestore.
        // Se guarda en el documento porque Cloud Storage exige el plan de pago Blaze.
        fun fotoATexto(foto: Bitmap): String {
            val escala = minOf(1f, LADO_MAXIMO_FOTO.toFloat() / maxOf(foto.width, foto.height))
            val reducida = if (escala < 1f) Bitmap.createScaledBitmap(
                foto, (foto.width * escala).toInt(), (foto.height * escala).toInt(), true
            ) else foto
            val bytes = ByteArrayOutputStream()
            reducida.compress(Bitmap.CompressFormat.JPEG, 75, bytes)
            return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        }

        // Texto Base64 -> imagen (null si está vacío o roto)
        fun textoAFoto(texto: String): Bitmap? {
            if (texto.isEmpty()) return null
            return try {
                val bytes = Base64.decode(texto, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } catch (e: IllegalArgumentException) {
                null
            }
        }

        // Pone la foto del juego si la tiene; si no, su carátula de ejemplo o el logo
        fun ponerImagen(vista: ImageView, foto: String, caratula: String) {
            val bitmap = textoAFoto(foto)
            if (bitmap != null) vista.setImageBitmap(bitmap)
            else vista.setImageResource(caratulaRes(caratula))
        }

        // Imagen de la app que corresponde a cada carátula de ejemplo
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
