// ==========================================================================
// ARCHIVO: admin/Admin.kt
// QUÉ ES: todo lo que hace el ADMINISTRADOR con la base de datos:
//   - saber si el usuario actual es administrador
//   - leer los reportes y la conversación reportada
//   - aplicar una decisión (descartar, avisar, retirar juego, suspender, expulsar)
//   - escribir en el chat de moderación del usuario sancionado
// Las reglas de Firestore solo dejan hacer todo esto a quien tiene un documento
// en la colección "admins" (se crea a mano en la consola de Firebase).
// ==========================================================================
package com.example.rulajuego.admin

// IMPORTS: Sesion, los motivos de Reportes, el remitente de moderación, Firestore y fechas.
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

// UN REPORTE COMPLETO, tal y como lo ve el administrador:
// quién reporta y a quién (id y nombre), motivo, descripción, juego y chat de origen,
// estado, fecha, la decisión tomada y la nota interna del administrador.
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
    // textoMotivo = el texto bonito del motivo ("Spam" en vez de "spam").
    val textoMotivo get() = Reportes.MOTIVOS[motivo] ?: motivo

    // abierto = si sigue pendiente o en revisión.
    val abierto get() = Reportes.abierto(estado)

    companion object {
        // Convierte un documento de Firestore en un ReporteAdmin.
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

// "object" = solo hay uno en toda la app.
object Admin {
    // LAS DECISIONES POSIBLES: clave que se guarda -> texto que se muestra.
    val DECISIONES = mapOf(
        "descartado" to "Descartado",
        "aviso" to "Aviso enviado",
        "juego_retirado" to "Juego retirado",
        "suspension_7" to "Suspendido 7 días",
        "suspension_30" to "Suspendido 30 días",
        "expulsion" to "Expulsado"
    )

    // Atajos para la base de datos y la colección "reportes".
    private val db get() = FirebaseFirestore.getInstance()
    private val reportes get() = db.collection("reportes")

    // ¿SOY ADMINISTRADOR? Si existe el documento admins/{mi uid}, sí.
    // Si no hay sesión o falla la lectura, no.
    fun comprobar(alSaber: (Boolean) -> Unit) {
        val uid = Sesion.uid() ?: return alSaber(false)
        db.collection("admins").document(uid).get()
            .addOnSuccessListener { alSaber(it.exists()) }
            .addOnFailureListener { alSaber(false) }
    }

    // ESCUCHAR TODOS LOS REPORTES, del más reciente al más antiguo (DESCENDING).
    // Las reglas solo lo permiten a un administrador.
    fun escucharReportes(
        alCambiar: (List<ReporteAdmin>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        reportes.orderBy("fecha", Query.Direction.DESCENDING).addSnapshotListener { resultado, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            alCambiar(resultado?.documents?.map { ReporteAdmin.desde(it) } ?: emptyList())
        }

    // ESCUCHAR UN REPORTE concreto (para su pantalla de detalle).
    fun escucharReporte(id: String, alCambiar: (ReporteAdmin) -> Unit): ListenerRegistration =
        reportes.document(id).addSnapshotListener { doc, _ ->
            if (doc != null && doc.exists()) alCambiar(ReporteAdmin.desde(doc))
        }

    // CUÁNTOS REPORTES tiene un usuario en total. Como solo hay uno por pareja,
    // cada reporte es de una persona distinta.
    fun contarReportesDe(uid: String, alSaber: (Int) -> Unit) {
        reportes.whereEqualTo("reportadoId", uid).get()
            .addOnSuccessListener { alSaber(it.size()) }
    }

    // Pasa un reporte de "pendiente" a "en revisión" (se hace al abrirlo).
    fun marcarEnRevision(id: String) {
        reportes.document(id).update("estado", "en_revision")
    }

    // LEER LA CONVERSACIÓN REPORTADA, como líneas "Nombre: texto".
    // Las reglas solo lo permiten si hay un reporte entre las dos personas del chat.
    fun leerChat(chatId: String, alTerminar: (List<String>) -> Unit, alFallar: (Exception) -> Unit) {
        val chat = db.collection("chats").document(chatId)

        // 1) Leemos el chat para saber el nombre de cada participante (uid -> nombre).
        chat.get().addOnSuccessListener { c ->
            val nombres = mapOf(
                (c.getString("duenoId") ?: "") to (c.getString("duenoNombre") ?: "Dueño"),
                (c.getString("interesadoId") ?: "") to (c.getString("interesadoNombre") ?: "Interesado")
            )

            // 2) Leemos sus mensajes en orden y los convertimos en texto.
            // Los mensajes de sistema llevan "·" delante; los demás, el nombre de quien escribe.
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

    // APLICAR LA DECISIÓN sobre un reporte. Todo va en UN SOLO batch (todo o nada).
    // textoAviso = el mensaje que escribe el admin (solo en "aviso" y "juego_retirado").
    fun resolver(
        r: ReporteAdmin, decision: String, nota: String, textoAviso: String,
        alTerminar: () -> Unit, alFallar: (Exception) -> Unit
    ) {
        // El perfil del usuario reportado.
        val usuario = db.collection("usuarios").document(r.reportadoId)
        val lote = db.batch()

        // SIEMPRE: cerramos el reporte ("descartado" o "resuelto") y guardamos la decisión,
        // la nota interna, qué admin lo hizo y cuándo.
        lote.update(reportes.document(r.id), mapOf(
            "estado" to if (decision == "descartado") "descartado" else "resuelto",
            "decision" to decision,
            "notaAdmin" to nota,
            "adminId" to (Sesion.uid() ?: ""),
            "fechaResolucion" to FieldValue.serverTimestamp()
        ))
        when (decision) {
            // AVISO: solo un mensaje en su chat de moderación.
            "aviso" -> mensajeModeracion(lote, r, textoAviso)

            // RETIRAR JUEGO: borramos el juego reportado y le enviamos el mensaje.
            "juego_retirado" -> {
                if (r.juegoId.isNotEmpty()) lote.delete(db.collection("juegos").document(r.juegoId))
                mensajeModeracion(lote, r, textoAviso)
            }

            // SUSPENDER 7 o 30 DÍAS:
            "suspension_7", "suspension_30" -> {
                val dias = if (decision == "suspension_7") 7 else 30

                // fecha de fin = ahora + días x 24 horas x 60 minutos x 60 segundos x 1000 milisegundos;
                val fin = Date(System.currentTimeMillis() + dias * 24L * 60 * 60 * 1000)

                // la guardamos en su perfil con el motivo...
                lote.update(usuario, mapOf("suspendidoHasta" to Timestamp(fin), "motivoSancion" to r.textoMotivo))

                // ...y le enviamos un mensaje con la fecha de fin.
                mensajeModeracion(lote, r, "Tu cuenta ha sido suspendida $dias días (hasta el " +
                        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(fin) + ") por: ${r.textoMotivo}.")
            }

            // EXPULSAR: baneado = true con el motivo, y mensaje.
            "expulsion" -> {
                lote.update(usuario, mapOf("baneado" to true, "motivoSancion" to r.textoMotivo))
                mensajeModeracion(lote, r, "Tu cuenta ha sido expulsada de RulaJuego por: ${r.textoMotivo}.")
            }
        }

        // Guardamos todo. Si es una expulsión, además ocultamos todos sus juegos.
        lote.commit()
            .addOnSuccessListener {
                if (decision == "expulsion") ocultarJuegosDe(r.reportadoId)
                alTerminar()
            }
            .addOnFailureListener(alFallar)
    }

    // MENSAJE EN EL CHAT DE MODERACIÓN del usuario (chats/soporte_{su uid}).
    // Ese chat aparece en su lista de chats como "Equipo de RulaJuego" y es de solo lectura.
    private fun mensajeModeracion(lote: WriteBatch, r: ReporteAdmin, texto: String) {
        val chat = db.collection("chats").document("soporte_${r.reportadoId}")

        // 1) Creamos o actualizamos (merge) el chat: tipo "soporte", el "dueño" es el equipo
        // de RulaJuego, el interesado es el usuario, y el último mensaje es este.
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

        // 2) Añadimos el mensaje, con remitente "rulajuego".
        lote.set(chat.collection("mensajes").document(), mapOf(
            "remitenteId" to ID_MODERACION,
            "texto" to texto,
            "tipo" to "usuario",
            "fecha" to FieldValue.serverTimestamp()
        ))
    }

    // OCULTAR TODOS LOS JUEGOS de un usuario expulsado (disponible = false).
    private fun ocultarJuegosDe(uid: String) {
        db.collection("juegos").whereEqualTo("duenoId", uid).get().addOnSuccessListener { juegos ->
            if (juegos.isEmpty) return@addOnSuccessListener
            val lote = db.batch()
            juegos.documents.forEach { lote.update(it.reference, "disponible", false) }
            lote.commit()
        }
    }
}
