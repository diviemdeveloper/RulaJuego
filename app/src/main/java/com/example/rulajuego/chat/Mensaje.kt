// ==========================================================================
// ARCHIVO: chat/Mensaje.kt
// QUÉ ES: los "moldes" de datos del chat y algunas cosas comunes:
//   - constantes YO, OTRO, SISTEMA (los 3 tipos de burbuja)
//   - data class Mensaje: un mensaje de una conversación
//   - constante ID_MODERACION: el remitente "Equipo de RulaJuego"
//   - data class Chat: una conversación
//   - función formatearHora: escribe la hora de un mensaje
// ==========================================================================
package com.example.rulajuego.chat

// IMPORTS: el documento de Firestore y herramientas de fechas.
import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// TIPOS DE BURBUJA (el adaptador de mensajes elige un diseño para cada uno):
// YO = mensaje mío (burbuja turquesa a la derecha).
const val YO = 0

// OTRO = mensaje de la otra persona (burbuja oscura a la izquierda).
const val OTRO = 1

// SISTEMA = aviso automático, por ejemplo "Ana ha reservado Halo" (dorado, en el centro).
const val SISTEMA = 2

// UN MENSAJE de la subcolección chats/{chatId}/mensajes:
// id, quién lo envía (remitenteId), el texto, el tipo ("usuario" o "sistema") y la fecha.
// "Date?" = una fecha que puede ser null.
data class Mensaje(
    val id: String,
    val remitenteId: String,
    val texto: String,
    val tipo: String,
    val fecha: Date?
) {
    // ¿Qué tipo de burbuja le toca? Sistema si es un aviso; YO si lo envié yo; OTRO en otro caso.
    fun vista(miUid: String?): Int = when {
        tipo == "sistema" -> SISTEMA
        remitenteId == miUid -> YO
        else -> OTRO
    }

    // La hora ya formateada para mostrar ("14:05", "09/12" o "Ahora").
    val hora: String get() = formatearHora(fecha)

    companion object {
        // Convierte un documento de Firestore en un Mensaje (con valores por defecto si falta algo).
        fun desde(doc: DocumentSnapshot): Mensaje = Mensaje(
            id = doc.id,
            remitenteId = doc.getString("remitenteId") ?: "",
            texto = doc.getString("texto") ?: "",
            tipo = doc.getString("tipo") ?: "usuario",

            // Un mensaje recién enviado aún no tiene la hora del servidor: ESTIMATE
            // pone una hora estimada para que no salga vacío.
            fecha = doc.getTimestamp("fecha", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()
        )
    }
}

// El "remitente" de los mensajes del equipo de RulaJuego en el chat de moderación
// (los avisos y sanciones del administrador). No es un usuario real.
const val ID_MODERACION = "rulajuego"

// UNA CONVERSACIÓN (documento chats/{chatId}):
// - datos del juego del que se habla (id, título, consola, tipo)
// - datos del dueño y del interesado (id y nombre)
// - el último mensaje, quién lo envió y cuándo (para la lista de chats)
// - si el juego está reservado
// - tipo: "soporte" en el chat de moderación; vacío en los normales.
//   "= """ significa que si no se indica, vale texto vacío.
data class Chat(
    val id: String,
    val juegoId: String,
    val juegoTitulo: String,
    val juegoConsola: String,
    val juegoTipo: String,
    val duenoId: String,
    val duenoNombre: String,
    val interesadoId: String,
    val interesadoNombre: String,
    val ultimoMensaje: String,
    val ultimoRemitenteId: String,
    val fechaUltimoMensaje: Date?,
    val reservado: Boolean,
    val tipo: String = ""
) {
    // ¿Es el chat de moderación del equipo de RulaJuego?
    val esModeracion get() = tipo == "soporte"

    // ¿Soy yo el dueño del juego?
    fun soyDueno(miUid: String?) = miUid == duenoId

    // El id de la OTRA persona: si soy el dueño, es el interesado; si no, es el dueño.
    // (La comprobación extra cubre el caso raro de chatear sobre tu propio juego.)
    fun otroId(miUid: String?) = if (soyDueno(miUid) && miUid != interesadoId) interesadoId else duenoId

    // El nombre de la otra persona, con la misma lógica.
    fun otroNombre(miUid: String?) = if (soyDueno(miUid) && miUid != interesadoId) interesadoNombre else duenoNombre

    companion object {
        // Convierte un documento de Firestore en un Chat.
        fun desde(doc: DocumentSnapshot): Chat = Chat(
            id = doc.id,
            juegoId = doc.getString("juegoId") ?: "",
            juegoTitulo = doc.getString("juegoTitulo") ?: "",
            juegoConsola = doc.getString("juegoConsola") ?: "",
            juegoTipo = doc.getString("juegoTipo") ?: "",
            duenoId = doc.getString("duenoId") ?: "",
            duenoNombre = doc.getString("duenoNombre") ?: "",
            interesadoId = doc.getString("interesadoId") ?: "",
            interesadoNombre = doc.getString("interesadoNombre") ?: "",
            ultimoMensaje = doc.getString("ultimoMensaje") ?: "",
            ultimoRemitenteId = doc.getString("ultimoRemitenteId") ?: "",
            fechaUltimoMensaje = doc.getTimestamp("fechaUltimoMensaje", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate(),
            reservado = doc.getBoolean("reservado") ?: false,
            tipo = doc.getString("tipo") ?: ""
        )
    }
}

// Escribe la hora de un mensaje:
// - "Ahora" si todavía no tiene fecha
// - "14:05" si es de hoy
// - "09/12" si es de otro día
fun formatearHora(fecha: Date?): String {
    if (fecha == null) return "Ahora"

    // Comparamos año y día del año de hoy con los del mensaje para saber si es de hoy.
    val hoy = Calendar.getInstance()
    val dia = Calendar.getInstance().apply { time = fecha }
    val mismoDia = hoy.get(Calendar.YEAR) == dia.get(Calendar.YEAR) &&
            hoy.get(Calendar.DAY_OF_YEAR) == dia.get(Calendar.DAY_OF_YEAR)

    // Elegimos el formato y lo aplicamos con SimpleDateFormat.
    val formato = if (mismoDia) "HH:mm" else "dd/MM"
    return SimpleDateFormat(formato, Locale.getDefault()).format(fecha)
}
