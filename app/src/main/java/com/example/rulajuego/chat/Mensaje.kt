package com.example.rulajuego.chat

import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Tipos de burbuja en la conversación
const val YO = 0        // mensajes míos (derecha)
const val OTRO = 1      // mensajes de la otra persona (izquierda)
const val SISTEMA = 2   // avisos: reservas, envíos...

// Un mensaje de chats/{chatId}/mensajes/{id}
data class Mensaje(
    val id: String,
    val remitenteId: String,
    val texto: String,
    val tipo: String,       // "usuario" o "sistema"
    val fecha: Date?
) {
    fun vista(miUid: String?): Int = when {
        tipo == "sistema" -> SISTEMA
        remitenteId == miUid -> YO
        else -> OTRO
    }

    val hora: String get() = formatearHora(fecha)

    companion object {
        fun desde(doc: DocumentSnapshot): Mensaje = Mensaje(
            id = doc.id,
            remitenteId = doc.getString("remitenteId") ?: "",
            texto = doc.getString("texto") ?: "",
            tipo = doc.getString("tipo") ?: "usuario",
            // un mensaje recién enviado aún no tiene la hora del servidor: se usa la estimada
            fecha = doc.getTimestamp("fecha", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()
        )
    }
}

// Remitente de los mensajes de moderación (chat soporte_{uid}, solo escribe el administrador)
const val ID_MODERACION = "rulajuego"

// Un chat de chats/{chatId}: una conversación entre el dueño de un juego y un interesado,
// o el chat de avisos de moderación (tipo "soporte"), en el que el usuario no puede escribir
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
    val esModeracion get() = tipo == "soporte"

    fun soyDueno(miUid: String?) = miUid == duenoId

    // Id de la otra persona del chat
    fun otroId(miUid: String?) = if (soyDueno(miUid) && miUid != interesadoId) interesadoId else duenoId

    // Nombre de la otra persona del chat
    fun otroNombre(miUid: String?) = if (soyDueno(miUid) && miUid != interesadoId) interesadoNombre else duenoNombre

    companion object {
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

// "14:05" si es de hoy, "09/12" si es de otro día, "Ahora" si aún no tiene fecha
fun formatearHora(fecha: Date?): String {
    if (fecha == null) return "Ahora"
    val hoy = Calendar.getInstance()
    val dia = Calendar.getInstance().apply { time = fecha }
    val mismoDia = hoy.get(Calendar.YEAR) == dia.get(Calendar.YEAR) &&
            hoy.get(Calendar.DAY_OF_YEAR) == dia.get(Calendar.DAY_OF_YEAR)
    val formato = if (mismoDia) "HH:mm" else "dd/MM"
    return SimpleDateFormat(formato, Locale.getDefault()).format(fecha)
}
