package com.example.rulajuego.envios

import com.google.firebase.firestore.DocumentSnapshot
import java.util.Date
import java.util.Locale

// Modelo de datos que representa una solicitud de alquiler, préstamo o intercambio con envío
data class Operacion(
    // Identificador de la operación y datos básicos del juego solicitado
    val id: String,
    val juegoId: String,
    val juegoTitulo: String,

    // Modalidad de la operación ya sea alquiler, préstamo o intercambio
    val tipo: String,

    // Identificadores y nombres del propietario del juego y del usuario solicitante
    val duenoId: String,
    val duenoNombre: String,
    val solicitanteId: String,
    val solicitanteNombre: String,

    // Estado actual de la solicitud en su ciclo de vida
    val estado: String,

    // Duración solicitada, contratación de seguro anti-rotura e importe total
    val dias: Int,
    val seguro: Boolean,
    val precioTotal: Double,

    // Datos logísticos de empresa de mensajería, fecha de recogida y dirección de entrega
    val empresaEnvio: String,
    val fechaRecogida: String,
    val direccionEntrega: String,

    // Fecha y hora en que se creó la solicitud en el servidor
    val fechaCreacion: Date?
) {
    // Devuelve el nombre de la modalidad formateado con mayúscula inicial y tilde
    val tipoTexto: String
        get() = when (tipo) {
            "alquiler" -> "Alquiler"
            "prestamo" -> "Préstamo"
            else -> "Intercambio"
        }

    // Devuelve el estado actual formateado con mayúscula inicial para mostrar en pantalla
    val estadoTexto: String
        get() = when (estado) {
            "pendiente" -> "Pendiente"
            "aceptada" -> "Aceptada"
            "enviada" -> "Enviada"
            "devuelta" -> "Devuelta"
            else -> "Cancelada"
        }

    // Indica si la modalidad requiere devolver el juego al finalizar el plazo
    val seDevuelve: Boolean get() = tipo == "alquiler" || tipo == "prestamo"

    // Formatea el precio total con dos decimales y símbolo de euro según el estándar español
    val totalTexto: String get() = String.format(Locale("es", "ES"), "%.2f €", precioTotal)

    companion object {
        // Construye una instancia de Operacion a partir de un documento obtenido de Firestore
        fun desde(doc: DocumentSnapshot): Operacion = Operacion(
            id = doc.id,
            juegoId = doc.getString("juegoId") ?: "",
            juegoTitulo = doc.getString("juegoTitulo") ?: "",
            tipo = doc.getString("tipo") ?: "alquiler",
            duenoId = doc.getString("duenoId") ?: "",
            duenoNombre = doc.getString("duenoNombre") ?: "",
            solicitanteId = doc.getString("solicitanteId") ?: "",
            solicitanteNombre = doc.getString("solicitanteNombre") ?: "",
            estado = doc.getString("estado") ?: "pendiente",

            // Convierte el número entero almacenado como Long en Firestore a tipo Int
            dias = (doc.getLong("dias") ?: 0L).toInt(),
            seguro = doc.getBoolean("seguro") ?: false,
            precioTotal = doc.getDouble("precioTotal") ?: 0.0,
            empresaEnvio = doc.getString("empresaEnvio") ?: "",
            fechaRecogida = doc.getString("fechaRecogida") ?: "",
            direccionEntrega = doc.getString("direccionEntrega") ?: "",
            fechaCreacion = doc.getTimestamp("fechaCreacion", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()
        )
    }
}