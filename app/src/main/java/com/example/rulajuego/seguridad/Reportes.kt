package com.example.rulajuego.seguridad

import com.example.rulajuego.Sesion
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Date

// Desde dónde se reporta: la ficha de un juego o un chat
data class OrigenReporte(
    val juegoId: String = "",
    val juegoTitulo: String = "",
    val chatId: String = ""
)

// Un reporte de reportes/{reportadorUid}_{reportadoUid}
data class Reporte(
    val id: String,
    val reportadoNombre: String,
    val motivo: String,
    val estado: String,
    val fecha: Date?
)

// Reportes de usuarios, colección "reportes". Los revisa un administrador.
// Cada persona solo puede tener un reporte abierto sobre el mismo usuario: el id es
// {reportadorUid}_{reportadoUid}, y las reglas solo dejan reemplazarlo cuando ya está cerrado.
object Reportes {

    // clave guardada en Firestore -> texto que se ve en la app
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

    // texto del estado para quien reportó (no ve la decisión concreta)
    fun textoEstado(estado: String) = when (estado) {
        "pendiente" -> "Pendiente de revisar"
        "en_revision" -> "En revisión"
        else -> "Revisado"
    }

    fun abierto(estado: String) = estado == "pendiente" || estado == "en_revision"

    private val reportes get() = FirebaseFirestore.getInstance().collection("reportes")

    fun crear(
        reportadoId: String, reportadoNombre: String, motivo: String, descripcion: String,
        origen: OrigenReporte, alTerminar: () -> Unit, alFallar: (String) -> Unit
    ) {
        val miUid = Sesion.uid() ?: return alFallar("Inicia sesión para reportar")
        val doc = reportes.document("${miUid}_$reportadoId")
        doc.get().addOnSuccessListener { actual ->
            if (actual.exists() && abierto(actual.getString("estado") ?: "")) {
                return@addOnSuccessListener alFallar("Ya tienes un reporte abierto sobre $reportadoNombre. Lo revisaremos pronto.")
            }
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
            // el nombre de quien reporta lo ve el administrador
            FirebaseFirestore.getInstance().collection("usuarios").document(miUid).get()
                .addOnCompleteListener { usuario ->
                    datos["reportadorNombre"] = usuario.result?.getString("username") ?: ""
                    doc.set(datos)
                        .addOnSuccessListener { alTerminar() }
                        .addOnFailureListener { e -> alFallar("No se pudo enviar el reporte: ${e.message}") }
                }
        }.addOnFailureListener { e -> alFallar("No se pudo enviar el reporte: ${e.message}") }
    }

    // Reportes que he enviado, el más reciente primero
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
