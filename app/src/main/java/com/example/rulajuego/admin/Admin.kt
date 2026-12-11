package com.example.rulajuego.admin

import com.example.rulajuego.Sesion
import com.example.rulajuego.seguridad.Reportes
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import com.example.rulajuego.chat.ID_MODERACION
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date

// Modelo de datos completo de un reporte para su revisión en el panel de administración
data class ReporteAdmin(
    val id: String,
    val reportadorId: String,
    val reportadorNombre: String,
    val reportadoId: String,
    val reportadoNombre: String,
    val motivo: String,
    val descripcion: String,
    val juegoId: String,
    val juegoTitulo: String,
    val chatId: String,
    val estado: String,
    val fecha: Date?,
    val decision: String,
    val notaAdmin: String
) {
    // Devuelve el texto descriptivo correspondiente a la clave interna del motivo
    val textoMotivo get() = Reportes.MOTIVOS[motivo] ?: motivo

    // Indica si el reporte sigue abierto pendiente de resolución
    val abierto get() = Reportes.abierto(estado)

    companion object {
        // Construye una instancia de ReporteAdmin a partir de un documento de Firestore
        fun desde(doc: DocumentSnapshot) = ReporteAdmin(
            id = doc.id,
            reportadorId = doc.getString("reportadorId") ?: "",
            reportadorNombre = doc.getString("reportadorNombre") ?: "",
            reportadoId = doc.getString("reportadoId") ?: "",
            reportadoNombre = doc.getString("reportadoNombre") ?: "",
            motivo = doc.getString("motivo") ?: "",
            descripcion = doc.getString("descripcion") ?: "",
            juegoId = doc.getString("juegoId") ?: "",
            juegoTitulo = doc.getString("juegoTitulo") ?: "",
            chatId = doc.getString("chatId") ?: "",
            estado = doc.getString("estado") ?: "pendiente",
            fecha = doc.getTimestamp("fecha")?.toDate(),
            decision = doc.getString("decision") ?: "",
            notaAdmin = doc.getString("notaAdmin") ?: ""
        )
    }
}

// Gestiona las consultas, lectura de chats reportados y aplicación de sanciones de administración
object Admin {
    // Define el mapa de claves internas y etiquetas visibles para las resoluciones administrativas
    val DECISIONES = mapOf(
        "descartado" to "Descartado",
        "aviso" to "Aviso enviado",
        "juego_retirado" to "Juego retirado",
        "suspension_7" to "Suspendido 7 días",
        "suspension_30" to "Suspendido 30 días",
        "expulsion" to "Expulsado"
    )

    // Devuelve las referencias principales de la base de datos y la colección de reportes
    private val db get() = FirebaseFirestore.getInstance()
    private val reportes get() = db.collection("reportes")

    // Comprueba si el usuario actual tiene permisos de administrador registrados en Firestore
    fun comprobar(alSaber: (Boolean) -> Unit) {
        val uid = Sesion.uid() ?: return alSaber(false)
        db.collection("admins").document(uid).get()
            .addOnSuccessListener { alSaber(it.exists()) }
            .addOnFailureListener { alSaber(false) }
    }

    // Escucha en tiempo real todos los reportes ordenados del más reciente al más antiguo
    fun escucharReportes(
        alCambiar: (List<ReporteAdmin>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        reportes.orderBy("fecha", Query.Direction.DESCENDING).addSnapshotListener { resultado, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            alCambiar(resultado?.documents?.map { ReporteAdmin.desde(it) } ?: emptyList())
        }

    // Escucha en tiempo real los cambios de un reporte específico para su vista detallada
    fun escucharReporte(id: String, alCambiar: (ReporteAdmin) -> Unit): ListenerRegistration =
        reportes.document(id).addSnapshotListener { doc, _ ->
            if (doc != null && doc.exists()) alCambiar(ReporteAdmin.desde(doc))
        }

    // Consulta el número total de reportes recibidos por un usuario concreto
    fun contarReportesDe(uid: String, alSaber: (Int) -> Unit) {
        reportes.whereEqualTo("reportadoId", uid).get()
            .addOnSuccessListener { alSaber(it.size()) }
    }

    // Actualiza el estado de un reporte a en revisión al abrir su detalle
    fun marcarEnRevision(id: String) {
        reportes.document(id).update("estado", "en_revision")
    }

    // Recupera los mensajes de una conversación reportada formateados con el nombre de cada autor
    fun leerChat(chatId: String, alTerminar: (List<String>) -> Unit, alFallar: (Exception) -> Unit) {
        val chat = db.collection("chats").document(chatId)

        // Obtiene los nombres de ambos participantes del documento principal del chat
        chat.get().addOnSuccessListener { c ->
            val nombres = mapOf(
                (c.getString("duenoId") ?: "") to (c.getString("duenoNombre") ?: "Dueño"),
                (c.getString("interesadoId") ?: "") to (c.getString("interesadoNombre") ?: "Interesado")
            )

            // Lee los mensajes ordenados cronológicamente y antepone el remitente o marcador de sistema
            chat.collection("mensajes").orderBy("fecha").get()
                .addOnSuccessListener { mensajes ->
                    alTerminar(mensajes.documents.map {
                        val texto = it.getString("texto") ?: ""
                        if (it.getString("tipo") == "sistema") "· $texto"
                        else "${nombres[it.getString("remitenteId")] ?: "?"}: $texto"
                    })
                }
                .addOnFailureListener(alFallar)
        }.addOnFailureListener(alFallar)
    }

    // Ejecuta de forma atómica el cierre del reporte, la sanción aplicable y el aviso al usuario
    fun resolver(
        r: ReporteAdmin, decision: String, nota: String, textoAviso: String,
        alTerminar: () -> Unit, alFallar: (Exception) -> Unit
    ) {
        // Prepara la referencia del usuario sancionado y el lote de escritura atómica
        val usuario = db.collection("usuarios").document(r.reportadoId)
        val lote = db.batch()

        // Actualiza el reporte como descartado o resuelto registrando la decisión y el administrador
        lote.update(reportes.document(r.id), mapOf(
            "estado" to if (decision == "descartado") "descartado" else "resuelto",
            "decision" to decision,
            "notaAdmin" to nota,
            "adminId" to (Sesion.uid() ?: ""),
            "fechaResolucion" to FieldValue.serverTimestamp()
        ))
        when (decision) {
            // Envía únicamente un mensaje informativo al chat de moderación del usuario
            "aviso" -> mensajeModeracion(lote, r, textoAviso)

            // Elimina el juego denunciado del catálogo y notifica al usuario en su chat de soporte
            "juego_retirado" -> {
                if (r.juegoId.isNotEmpty()) lote.delete(db.collection("juegos").document(r.juegoId))
                mensajeModeracion(lote, r, textoAviso)
            }

            // Aplica una suspensión temporal de siete o treinta días y notifica la fecha límite
            "suspension_7", "suspension_30" -> {
                val dias = if (decision == "suspension_7") 7 else 30

                // Calcula la marca de tiempo exacta en que finalizará la suspensión
                val fin = Date(System.currentTimeMillis() + dias * 24L * 60 * 60 * 1000)

                // Registra la fecha límite de suspensión y el motivo en el perfil del usuario
                lote.update(usuario, mapOf("suspendidoHasta" to Timestamp(fin), "motivoSancion" to r.textoMotivo))

                // Envía el aviso de suspensión indicando la duración y fecha de finalización
                mensajeModeracion(lote, r, "Tu cuenta ha sido suspendida $dias días (hasta el " +
                        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(fin) + ") por: ${r.textoMotivo}.")
            }

            // Marca la cuenta como expulsada permanentemente y envía la notificación de cierre
            "expulsion" -> {
                lote.update(usuario, mapOf("baneado" to true, "motivoSancion" to r.textoMotivo))
                mensajeModeracion(lote, r, "Tu cuenta ha sido expulsada de RulaJuego por: ${r.textoMotivo}.")
            }
        }

        // Confirma las operaciones en Firestore y oculta los juegos publicados si hubo expulsión
        lote.commit()
            .addOnSuccessListener {
                if (decision == "expulsion") ocultarJuegosDe(r.reportadoId)
                alTerminar()
            }
            .addOnFailureListener(alFallar)
    }

    // Crea o actualiza el chat oficial de moderación del usuario y añade el mensaje de aviso
    private fun mensajeModeracion(lote: WriteBatch, r: ReporteAdmin, texto: String) {
        val chat = db.collection("chats").document("soporte_${r.reportadoId}")

        // Configura los metadatos de la conversación de soporte en modo solo lectura
        lote.set(chat, mapOf(
            "tipo" to "soporte",
            "juegoId" to "",
            "juegoTitulo" to "Avisos de moderación",
            "juegoConsola" to "",
            "juegoTipo" to "",
            "duenoId" to ID_MODERACION,
            "duenoNombre" to "Equipo de RulaJuego",
            "interesadoId" to r.reportadoId,
            "interesadoNombre" to r.reportadoNombre,
            "participantes" to listOf(ID_MODERACION, r.reportadoId),
            "ultimoMensaje" to texto,
            "ultimoRemitenteId" to ID_MODERACION,
            "fechaUltimoMensaje" to FieldValue.serverTimestamp()
        ), SetOptions.merge())

        // Inserta el nuevo mensaje oficial enviado por el equipo de moderación
        lote.set(chat.collection("mensajes").document(), mapOf(
            "remitenteId" to ID_MODERACION,
            "texto" to texto,
            "tipo" to "usuario",
            "fecha" to FieldValue.serverTimestamp()
        ))
    }

    // Marca como no disponibles todos los juegos publicados por un usuario expulsado
    private fun ocultarJuegosDe(uid: String) {
        db.collection("juegos").whereEqualTo("duenoId", uid).get().addOnSuccessListener { juegos ->
            if (juegos.isEmpty) return@addOnSuccessListener
            val lote = db.batch()
            juegos.documents.forEach { lote.update(it.reference, "disponible", false) }
            lote.commit()
        }
    }
}