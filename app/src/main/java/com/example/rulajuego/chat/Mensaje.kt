package com.example.rulajuego.chat

import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Estos son los tres tipos de mensajes que tenemos en el chat

// Este es el mensaje que enviamos nosotros
const val YO = 0

// Este es el mensaje que envia la otra persona
const val OTRO = 1

// Este es el mensaje automatico del sistema
const val SISTEMA = 2

// Esta clase contiene todos los datos de un mensaje
data class Mensaje(
    val id: String,
    val remitenteId: String,
    val texto: String,
    val tipo: String,
    val fecha: Date?
) {

    // Aqui comprobamos de quien es el mensaje para mostrar un diseño u otro
    fun vista(miUid: String?): Int = when {
        tipo == "sistema" -> SISTEMA
        remitenteId == miUid -> YO
        else -> OTRO
    }

    // Esto sirve para mostrar la hora del mensaje
    val hora: String get() = formatearHora(fecha)

    companion object {

        // Aqui recogemos los datos del mensaje que tenemos guardados en Firebase
        fun desde(doc: DocumentSnapshot): Mensaje = Mensaje(
            id = doc.id,
            remitenteId = doc.getString("remitenteId") ?: "",
            texto = doc.getString("texto") ?: "",
            tipo = doc.getString("tipo") ?: "usuario",

            // Usamos una fecha aproximada mientras Firebase nos devuelve la definitiva
            fecha = doc.getTimestamp("fecha", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()
        )
    }
}

// Este es el id que usamos para los mensajes del equipo de RulaJuego
const val ID_MODERACION = "rulajuego"

// Esta clase contiene los datos de una conversacion
// Guardamos los datos del juego, los usuarios, el ultimo mensaje y la reserva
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

    // Esto sirve para saber si estamos en el chat de moderacion
    val esModeracion get() = tipo == "soporte"

    // Aqui comprobamos si somos los dueños del juego
    fun soyDueno(miUid: String?) = miUid == duenoId

    // Esto nos devuelve el id de la otra persona del chat
    fun otroId(miUid: String?) = if (soyDueno(miUid) && miUid != interesadoId) interesadoId else duenoId

    // Esto hace lo mismo pero nos devuelve su nombre
    fun otroNombre(miUid: String?) = if (soyDueno(miUid) && miUid != interesadoId) interesadoNombre else duenoNombre

    companion object {

        // Aqui recogemos todos los datos de la conversacion desde Firebase
        // Si falta algun dato ponemos un valor por defecto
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

// Esta funcion sirve para mostrar la hora o la fecha del mensaje
fun formatearHora(fecha: Date?): String {

    // Si todavia no tenemos la fecha mostramos Ahora
    if (fecha == null) return "Ahora"

    // Aqui comprobamos si el mensaje se ha enviado hoy o en otro dia
    val hoy = Calendar.getInstance()
    val dia = Calendar.getInstance().apply { time = fecha }
    val mismoDia = hoy.get(Calendar.YEAR) == dia.get(Calendar.YEAR) &&
            hoy.get(Calendar.DAY_OF_YEAR) == dia.get(Calendar.DAY_OF_YEAR)

    // Si el mensaje es de hoy mostramos la hora y si no mostramos el dia y el mes
    val formato = if (mismoDia) "HH:mm" else "dd/MM"
    return SimpleDateFormat(formato, Locale.getDefault()).format(fecha)
}