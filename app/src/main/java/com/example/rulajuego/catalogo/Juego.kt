package com.example.rulajuego.catalogo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.ImageView
import com.example.rulajuego.R
import com.google.firebase.firestore.DocumentSnapshot
import java.io.ByteArrayOutputStream
import java.util.Locale

// Modelo de datos que representa un juego del catálogo y gestiona la conversión de sus imágenes
data class Juego(
    // Identificador único del documento del juego en Firestore
    val id: String,

    // Nombre comercial del videojuego publicado
    val titulo: String,

    // Familia general de hardware utilizada para el filtrado por plataformas
    val plataforma: String,

    // Modelo específico de consola al que pertenece el juego
    val consola: String,

    // Modalidad de transacción ya sea alquiler, préstamo o intercambio
    val modalidad: String,

    // Estado físico de conservación y descripción detallada del anuncio
    val estado: String,
    val descripcion: String,

    // Importe diario en euros aplicable únicamente en la modalidad de alquiler
    val precioDia: Double,

    // Identificador, nombre y puntuación media del usuario propietario
    val duenoId: String,
    val duenoNombre: String,
    val duenoValoracion: Double,

    // Nombre del recurso de carátula predefinida para juegos de ejemplo
    val caratula: String,

    // Fotografía capturada por el usuario codificada en cadena de texto Base64
    val foto: String,

    // Indica si el juego está visible y disponible para recibir solicitudes
    val disponible: Boolean,

    // Marca de tiempo en segundos utilizada para ordenar cronológicamente el catálogo
    val fecha: Long
) {
    // Devuelve el nombre de la modalidad formateado con mayúscula inicial y tilde
    val tipo: String
        get() = when (modalidad) {
            "alquiler" -> "Alquiler"
            "prestamo" -> "Préstamo"
            else -> "Intercambio"
        }

    // Genera una etiqueta abreviada de la consola para superponer en la tarjeta
    val consolaCorta: String
        get() = when {
            consola.startsWith("PlayStation ") -> "PS" + consola.removePrefix("PlayStation ")
            consola.contains("Switch", ignoreCase = true) -> "SWITCH"
            consola.startsWith("Xbox", ignoreCase = true) -> "XBOX"
            else -> consola.uppercase()
        }

    // Formatea la valoración numérica del propietario o muestra Nuevo si no tiene reseñas
    val valoracionTexto: String
        get() = when {
            duenoValoracion <= 0.0 -> "Nuevo"
            duenoValoracion % 1.0 == 0.0 -> duenoValoracion.toInt().toString()
            else -> String.format(Locale.US, "%.1f", duenoValoracion)
        }

    // Formatea el precio diario con dos decimales y símbolo de euro según el estándar español
    val precioTexto: String
        get() = String.format(Locale("es", "ES"), "%.2f€/día", precioDia)

    companion object {
        // Convierte un documento de Firestore en una instancia de Juego descartando registros sin título
        fun desde(doc: DocumentSnapshot): Juego? {
            // Cancela la conversión si el documento carece de título válido
            val titulo = doc.getString("titulo") ?: return null

            // Construye el objeto asignando valores predeterminados a los campos opcionales ausentes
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

                // Asigna el valor máximo temporal para priorizar juegos recién publicados sin sello del servidor
                fecha = doc.getTimestamp("fechaPublicacion")?.seconds ?: Long.MAX_VALUE
            )
        }

        // Define el tamaño máximo en píxeles del lado mayor para limitar el peso en Firestore
        private const val LADO_MAXIMO_FOTO = 480

        // Redimensiona, comprime en JPEG y codifica una imagen Bitmap a cadena Base64
        fun fotoATexto(foto: Bitmap): String {
            // Calcula el factor de reducción proporcional respetando el límite máximo permitido
            val escala = minOf(1f, LADO_MAXIMO_FOTO.toFloat() / maxOf(foto.width, foto.height))

            // Escala la imagen si supera las dimensiones máximas establecidas
            val reducida = if (escala < 1f) Bitmap.createScaledBitmap(
                foto, (foto.width * escala).toInt(), (foto.height * escala).toInt(), true
            ) else foto

            // Comprime la imagen resultante en formato JPEG dentro de un flujo de bytes
            val bytes = ByteArrayOutputStream()
            reducida.compress(Bitmap.CompressFormat.JPEG, 75, bytes)

            // Convierte el arreglo de bytes comprimidos en texto Base64 sin saltos de línea
            return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        }

        // Decodifica una cadena de texto Base64 en una imagen Bitmap o devuelve null si falla
        fun textoAFoto(texto: String): Bitmap? {
            if (texto.isEmpty()) return null

            // Captura posibles errores de formato al decodificar cadenas corruptas o inválidas
            return try {
                val bytes = Base64.decode(texto, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } catch (e: IllegalArgumentException) {
                null
            }
        }

        // Carga en un ImageView la foto personalizada del usuario o la carátula predefinida
        fun ponerImagen(vista: ImageView, foto: String, caratula: String) {
            val bitmap = textoAFoto(foto)
            if (bitmap != null) vista.setImageBitmap(bitmap)
            else vista.setImageResource(caratulaRes(caratula))
        }

        // Asocia el identificador textual de carátula con su recurso gráfico correspondiente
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