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

// Un reporte completo, tal y como lo ve el administrador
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
    val textoMotivo get() = Reportes.MOTIVOS[motivo] ?: motivo
    val abierto get() = Reportes.abierto(estado)

    companion object {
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

// Acceso del administrador: reportes, conversación reportada y sanciones.
// Las reglas de Firestore solo dejan hacer todo esto a quien tiene documento en admins/{uid}.
object Admin {

    // decisión guardada en el reporte -> texto que se ve en la app
    val DECISIONES = mapOf(
        "descartado" to "Descartado",
        "aviso" to "Aviso enviado",
        "juego_retirado" to "Juego retirado",
        "suspension_7" to "Suspendido 7 días",
        "suspension_30" to "Suspendido 30 días",
        "expulsion" to "Expulsado"
    )

    private val db get() = FirebaseFirestore.getInstance()
    private val reportes get() = db.collection("reportes")

    // true si el usuario actual es administrador
    fun comprobar(alSaber: (Boolean) -> Unit) {
        val uid = Sesion.uid() ?: return alSaber(false)
        db.collection("admins").document(uid).get()
            .addOnSuccessListener { alSaber(it.exists()) }
            .addOnFailureListener { alSaber(false) }
    }

    // Todos los reportes, el más reciente primero (se filtran por estado en la pantalla)
    fun escucharReportes(
        alCambiar: (List<ReporteAdmin>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        reportes.orderBy("fecha", Query.Direction.DESCENDING).addSnapshotListener { resultado, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            alCambiar(resultado?.documents?.map { ReporteAdmin.desde(it) } ?: emptyList())
        }

    fun escucharReporte(id: String, alCambiar: (ReporteAdmin) -> Unit): ListenerRegistration =
        reportes.document(id).addSnapshotListener { doc, _ ->
            if (doc != null && doc.exists()) alCambiar(ReporteAdmin.desde(doc))
        }

    // Cuántos reportes tiene un usuario en total (de distintas personas)
    fun contarReportesDe(uid: String, alSaber: (Int) -> Unit) {
        reportes.whereEqualTo("reportadoId", uid).get()
            .addOnSuccessListener { alSaber(it.size()) }
    }

    // Al abrir un reporte pendiente pasa a "en revisión"
    fun marcarEnRevision(id: String) {
        reportes.document(id).update("estado", "en_revision")
    }

    // Mensajes del chat reportado como "Nombre: texto"
    fun leerChat(chatId: String, alTerminar: (List<String>) -> Unit, alFallar: (Exception) -> Unit) {
        val chat = db.collection("chats").document(chatId)
        chat.get().addOnSuccessListener { c ->
            val nombres = mapOf(
                (c.getString("duenoId") ?: "") to (c.getString("duenoNombre") ?: "Dueño"),
                (c.getString("interesadoId") ?: "") to (c.getString("interesadoNombre") ?: "Interesado")
            )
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

    // Aplica la decisión: cierra el reporte y, si toca, sanciona al reportado.
    // textoAviso solo se usa en "aviso" y "juego_retirado".
    fun resolver(
        r: ReporteAdmin, decision: String, nota: String, textoAviso: String,
        alTerminar: () -> Unit, alFallar: (Exception) -> Unit
    ) {
        val usuario = db.collection("usuarios").document(r.reportadoId)
        val lote = db.batch()
        lote.update(reportes.document(r.id), mapOf(
            "estado" to if (decision == "descartado") "descartado" else "resuelto",
            "decision" to decision,
            "notaAdmin" to nota,
            "adminId" to (Sesion.uid() ?: ""),
            "fechaResolucion" to FieldValue.serverTimestamp()
        ))
        when (decision) {
            "aviso" -> mensajeModeracion(lote, r, textoAviso)
            "juego_retirado" -> {
                if (r.juegoId.isNotEmpty()) lote.delete(db.collection("juegos").document(r.juegoId))
                mensajeModeracion(lote, r, textoAviso)
            }
            "suspension_7", "suspension_30" -> {
                val dias = if (decision == "suspension_7") 7 else 30
                val fin = Date(System.currentTimeMillis() + dias * 24L * 60 * 60 * 1000)
                lote.update(usuario, mapOf("suspendidoHasta" to Timestamp(fin), "motivoSancion" to r.textoMotivo))
                mensajeModeracion(lote, r, "Tu cuenta ha sido suspendida $dias días (hasta el " +
                        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(fin) + ") por: ${r.textoMotivo}.")
            }
            "expulsion" -> {
                lote.update(usuario, mapOf("baneado" to true, "motivoSancion" to r.textoMotivo))
                mensajeModeracion(lote, r, "Tu cuenta ha sido expulsada de RulaJuego por: ${r.textoMotivo}.")
            }
        }
        lote.commit()
            .addOnSuccessListener {
                if (decision == "expulsion") ocultarJuegosDe(r.reportadoId)
                alTerminar()
            }
            .addOnFailureListener(alFallar)
    }

    // Deja el mensaje en el chat de moderación del usuario (soporte_{uid}), que se crea
    // la primera vez. El usuario lo ve en sus chats y no puede responder.
    private fun mensajeModeracion(lote: WriteBatch, r: ReporteAdmin, texto: String) {
        val chat = db.collection("chats").document("soporte_${r.reportadoId}")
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
        lote.set(chat.collection("mensajes").document(), mapOf(
            "remitenteId" to ID_MODERACION,
            "texto" to texto,
            "tipo" to "usuario",
            "fecha" to FieldValue.serverTimestamp()
        ))
    }

    // Los juegos de un usuario expulsado dejan de verse en el catálogo
    private fun ocultarJuegosDe(uid: String) {
        db.collection("juegos").whereEqualTo("duenoId", uid).get().addOnSuccessListener { juegos ->
            if (juegos.isEmpty) return@addOnSuccessListener
            val lote = db.batch()
            juegos.documents.forEach { lote.update(it.reference, "disponible", false) }
            lote.commit()
        }
    }
}
