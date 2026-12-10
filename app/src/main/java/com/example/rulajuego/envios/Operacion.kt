package com.example.rulajuego.envios

import com.google.firebase.firestore.DocumentSnapshot
import java.util.Date
import java.util.Locale

// Una solicitud de alquiler, préstamo o intercambio con envío (colección "operaciones")
data class Operacion(
    val id: String,
    val juegoId: String,
    val juegoTitulo: String,
    val tipo: String,              // alquiler, prestamo o intercambio
    val duenoId: String,
    val duenoNombre: String,
    val solicitanteId: String,
    val solicitanteNombre: String,
    val estado: String,            // pendiente, aceptada, enviada, devuelta o cancelada
    val dias: Int,
    val seguro: Boolean,
    val precioTotal: Double,
    val empresaEnvio: String,
    val fechaRecogida: String,     // dd/MM/aaaa
    val direccionEntrega: String,
    val fechaCreacion: Date?
) {
    val tipoTexto: String
        get() = when (tipo) {
            "alquiler" -> "Alquiler"
            "prestamo" -> "Préstamo"
            else -> "Intercambio"
        }

    val estadoTexto: String
        get() = when (estado) {
            "pendiente" -> "Pendiente"
            "aceptada" -> "Aceptada"
            "enviada" -> "Enviada"
            "devuelta" -> "Devuelta"
            else -> "Cancelada"
        }

    // El alquiler y el préstamo se devuelven; el intercambio termina al enviarse
    val seDevuelve: Boolean get() = tipo == "alquiler" || tipo == "prestamo"

    val totalTexto: String get() = String.format(Locale("es", "ES"), "%.2f €", precioTotal)

    companion object {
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
