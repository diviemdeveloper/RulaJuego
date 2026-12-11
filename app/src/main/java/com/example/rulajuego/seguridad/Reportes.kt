package com.example.rulajuego.seguridad

import com.example.rulajuego.Sesion
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Date

// Representa el contexto desde el que se realiza un reporte ya sea un juego o un chat
data class OrigenReporte(
    val juegoId: String = "",
    val juegoTitulo: String = "",
    val chatId: String = ""
)

// Representa la información resumida de un reporte para mostrar en el historial del usuario
data class Reporte(
    val id: String,
    val reportadoNombre: String,
    val motivo: String,
    val estado: String,
    val fecha: Date?
)

// Gestiona los motivos, la creación y la consulta en tiempo real de reportes en Firestore
object Reportes {
    // Define el mapa ordenado de claves internas y textos visibles para los motivos de reporte
    val MOTIVOS = linkedMapOf(
        "estafa" to "Estafa o intento de fraude",
        "no_devuelto" to "No devolvió el juego",
        "no_como_anuncio" to "El juego no era como en el anuncio",
        "acoso" to "Acoso, insultos o amenazas",
        "inapropiado" to "Contenido inapropiado",
        "suplantacion" to "Suplantación o perfil falso",
        "spam" to "Spam",
        "otro" to "Otro motivo"
    )

    // Traduce el estado interno del reporte al texto comprensible para el usuario
    fun textoEstado(estado: String) = when (estado) {
        "pendiente" -> "Pendiente de revisar"
        "en_revision" -> "En revisión"
        else -> "Revisado"
    }

    // Indica si el reporte sigue activo pendiente de resolución por un administrador
    fun abierto(estado: String) = estado == "pendiente" || estado == "en_revision"

    // Devuelve la referencia a la colección de reportes en Firestore
    private val reportes get() = FirebaseFirestore.getInstance().collection("reportes")

    // Valida que no exista un reporte abierto duplicado y guarda uno nuevo en Firestore
    fun crear(
        reportadoId: String, reportadoNombre: String, motivo: String, descripcion: String,
        origen: OrigenReporte, alTerminar: () -> Unit, alFallar: (String) -> Unit
    ) {
        // Verifica que exista una sesión iniciada antes de continuar
        val miUid = Sesion.uid() ?: return alFallar("Inicia sesión para reportar")

        // Construye el identificador único combinando el usuario que reporta y el reportado
        val doc = reportes.document("${miUid}_$reportadoId")

        // Comprueba si ya existe un reporte previo entre ambos usuarios
        doc.get().addOnSuccessListener { actual ->
            // Impide enviar un nuevo reporte si el anterior todavía sigue abierto
            if (actual.exists() && abierto(actual.getString("estado") ?: "")) {
                return@addOnSuccessListener alFallar("Ya tienes un reporte abierto sobre $reportadoNombre. Lo revisaremos pronto.")
            }

            // Prepara el mapa de datos del reporte con estado pendiente y fecha del servidor
            val datos = hashMapOf<String, Any>(
                "reportadorId" to miUid,
                "reportadoId" to reportadoId,
                "reportadoNombre" to reportadoNombre,
                "motivo" to motivo,
                "descripcion" to descripcion,
                "juegoId" to origen.juegoId,
                "juegoTitulo" to origen.juegoTitulo,
                "chatId" to origen.chatId,
                "estado" to "pendiente",
                "fecha" to FieldValue.serverTimestamp()
            )

            // Obtiene el nombre del usuario que reporta y guarda el documento en Firestore
            FirebaseFirestore.getInstance().collection("usuarios").document(miUid).get()
                .addOnCompleteListener { usuario ->
                    datos["reportadorNombre"] = usuario.result?.getString("username") ?: ""

                    // Guarda o sobrescribe el documento del reporte en la base de datos
                    doc.set(datos)
                        .addOnSuccessListener { alTerminar() }
                        .addOnFailureListener { e -> alFallar("No se pudo enviar el reporte: ${e.message}") }
                }

            // Notifica el error si falla la consulta inicial del reporte
        }.addOnFailureListener { e -> alFallar("No se pudo enviar el reporte: ${e.message}") }
    }

    // Escucha en tiempo real los reportes enviados por el usuario actual ordenados por fecha
    fun escucharMios(alCambiar: (List<Reporte>) -> Unit): ListenerRegistration? {
        val miUid = Sesion.uid() ?: return null
        return reportes.whereEqualTo("reportadorId", miUid).addSnapshotListener { resultado, _ ->
            val lista = resultado?.documents?.map {
                Reporte(
                    id = it.id,
                    reportadoNombre = it.getString("reportadoNombre") ?: "",
                    motivo = it.getString("motivo") ?: "",
                    estado = it.getString("estado") ?: "pendiente",
                    fecha = it.getTimestamp("fecha", com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()
                )
            }?.sortedByDescending { it.fecha?.time ?: 0L } ?: emptyList()
            alCambiar(lista)
        }
    }
}