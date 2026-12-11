// ==========================================================================
// ARCHIVO: envios/Operacion.kt
// QUÉ ES: el "molde" de una SOLICITUD de alquiler, préstamo o intercambio con
// envío por paquetería (colección "operaciones" de Firestore).
// CICLO DE ESTADOS:
//   pendiente -> aceptada -> enviada -> devuelta   (alquiler y préstamo)
//   pendiente -> aceptada -> enviada               (intercambio: no se devuelve)
//   pendiente -> cancelada                         (rechazada o cancelada)
// ==========================================================================
package com.example.rulajuego.envios

// IMPORTS: el documento de Firestore, fechas y formato de números.
import com.google.firebase.firestore.DocumentSnapshot
import java.util.Date
import java.util.Locale

// "data class" = clase solo para guardar datos. Cada "val" es un campo:
data class Operacion(
    // id = identificador de la solicitud; juegoId y juegoTitulo = el juego pedido.
    val id: String,
    val juegoId: String,
    val juegoTitulo: String,

    // tipo = "alquiler", "prestamo" o "intercambio".
    val tipo: String,

    // dueño = quien presta el juego; solicitante = quien lo pide (id y nombre de cada uno).
    val duenoId: String,
    val duenoNombre: String,
    val solicitanteId: String,
    val solicitanteNombre: String,

    // estado = pendiente, aceptada, enviada, devuelta o cancelada.
    val estado: String,

    // dias = días pedidos (Int = número entero); seguro = si lleva seguro; precioTotal = total en euros.
    val dias: Int,
    val seguro: Boolean,
    val precioTotal: Double,

    // Datos del envío: empresa, fecha de recogida (dd/MM/aaaa) y dirección de entrega.
    val empresaEnvio: String,
    val fechaRecogida: String,
    val direccionEntrega: String,

    // fechaCreacion = cuándo se hizo la solicitud.
    val fechaCreacion: Date?
) {
    // PROPIEDADES CALCULADAS (se calculan al pedirlas):
    // tipoTexto = el tipo con mayúscula y tilde, para mostrarlo.
    val tipoTexto: String
        get() = when (tipo) {
            "alquiler" -> "Alquiler"
            "prestamo" -> "Préstamo"
            else -> "Intercambio"
        }

    // estadoTexto = el estado con mayúscula, para mostrarlo.
    val estadoTexto: String
        get() = when (estado) {
            "pendiente" -> "Pendiente"
            "aceptada" -> "Aceptada"
            "enviada" -> "Enviada"
            "devuelta" -> "Devuelta"
            else -> "Cancelada"
        }

    // seDevuelve = el alquiler y el préstamo se devuelven; el intercambio no.
    val seDevuelve: Boolean get() = tipo == "alquiler" || tipo == "prestamo"

    // totalTexto = el total con formato español, por ejemplo "8,00 €".
    val totalTexto: String get() = String.format(Locale("es", "ES"), "%.2f €", precioTotal)

    companion object {
        // Convierte un documento de Firestore en una Operacion (con valores por defecto si falta algo).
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

            // Firestore guarda los enteros como Long (número grande); lo pasamos a Int.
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
