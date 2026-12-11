// ==========================================================================
// ARCHIVO: seguridad/Reportes.kt
// QUÉ ES: todo lo de REPORTAR a un usuario (colección "reportes" de Firestore):
//   - OrigenReporte: desde dónde se reporta (un juego o un chat)
//   - Reporte: un reporte en versión resumida, para "Mis reportes"
//   - Reportes: los motivos y las funciones para crear y leer reportes
// Los reportes los revisa un administrador en el panel de administración.
// ==========================================================================
package com.example.rulajuego.seguridad

// IMPORTS: Sesion, Firestore y fechas.
import com.example.rulajuego.Sesion
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Date

// DESDE DÓNDE SE REPORTA: el juego (id y título) y/o el chat.
// Todos valen "" por defecto. El chatId permite al administrador leer esa conversación.
data class OrigenReporte(
    val juegoId: String = "",
    val juegoTitulo: String = "",
    val chatId: String = ""
)

// UN REPORTE RESUMIDO para "Mis reportes": a quién, por qué motivo, en qué estado y cuándo.
data class Reporte(
    val id: String,
    val reportadoNombre: String,
    val motivo: String,
    val estado: String,
    val fecha: Date?
)

// "object" = solo hay uno en toda la app.
object Reportes {
    // LOS MOTIVOS: clave que se guarda en Firestore -> texto que ve el usuario.
    // linkedMapOf conserva el orden en que se escriben (así salen en este orden en el formulario).
    // Las mismas claves están en firestore.rules: cualquier otra se rechaza.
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

    // QUÉ VE QUIEN REPORTÓ: "Pendiente de revisar", "En revisión" o, si ya está cerrado,
    // solo "Revisado" (no se le dice qué sanción se puso).
    fun textoEstado(estado: String) = when (estado) {
        "pendiente" -> "Pendiente de revisar"
        "en_revision" -> "En revisión"
        else -> "Revisado"
    }

    // ¿El reporte sigue abierto? (pendiente o en revisión)
    fun abierto(estado: String) = estado == "pendiente" || estado == "en_revision"

    // Atajo para la colección "reportes".
    private val reportes get() = FirebaseFirestore.getInstance().collection("reportes")

    // CREAR UN REPORTE.
    fun crear(
        reportadoId: String, reportadoNombre: String, motivo: String, descripcion: String,
        origen: OrigenReporte, alTerminar: () -> Unit, alFallar: (String) -> Unit
    ) {
        // Hace falta sesión.
        val miUid = Sesion.uid() ?: return alFallar("Inicia sesión para reportar")

        // EL ID DEL REPORTE es "miUid_uidDelReportado": así solo puede haber UN reporte
        // por cada pareja (yo -> él). Evita que alguien llene el panel de reportes repetidos.
        val doc = reportes.document("${miUid}_$reportadoId")

        // 1) Leemos si ya existe ese reporte.
        doc.get().addOnSuccessListener { actual ->
            // Si existe y sigue abierto, no dejamos repetirlo.
            if (actual.exists() && abierto(actual.getString("estado") ?: "")) {
                return@addOnSuccessListener alFallar("Ya tienes un reporte abierto sobre $reportadoNombre. Lo revisaremos pronto.")
            }

            // 2) Preparamos los datos: quién, a quién, motivo, descripción, origen,
            // estado "pendiente" y la fecha del servidor.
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

            // 3) Leemos mi nombre (para que el administrador sepa quién reporta)...
            FirebaseFirestore.getInstance().collection("usuarios").document(miUid).get()
                .addOnCompleteListener { usuario ->
                    datos["reportadorNombre"] = usuario.result?.getString("username") ?: ""

                    // ...y guardamos el reporte. Si había uno antiguo ya cerrado, se sustituye
                    // (las reglas solo lo permiten si el anterior está resuelto o descartado).
                    doc.set(datos)
                        .addOnSuccessListener { alTerminar() }
                        .addOnFailureListener { e -> alFallar("No se pudo enviar el reporte: ${e.message}") }
                }

        // Si algo falla, avisamos con el motivo.
        }.addOnFailureListener { e -> alFallar("No se pudo enviar el reporte: ${e.message}") }
    }

    // LEER MIS REPORTES (los que yo he enviado), del más nuevo al más antiguo.
    // Devuelve null si no hay sesión.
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
