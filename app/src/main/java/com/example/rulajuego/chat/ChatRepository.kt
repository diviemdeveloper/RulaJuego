// ==========================================================================
// ARCHIVO: chat/ChatRepository.kt
// QUÉ ES: el único sitio que habla con la colección "chats" de Firestore
// (y con su subcolección "mensajes"). Abre chats, los escucha y envía mensajes.
// ==========================================================================
package com.example.rulajuego.chat

// IMPORTS: Bloqueos (para ocultar chats con usuarios bloqueados), Task y Firestore.
import com.example.rulajuego.seguridad.Bloqueos
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

// "object" = solo hay uno en toda la app.
object ChatRepository {
    // Atajo para la colección "chats".
    private val chats get() = FirebaseFirestore.getInstance().collection("chats")

    // El id de un chat es "idDelJuego_uidDelInteresado".
    // Así hay UN SOLO chat por juego y por interesado: si vuelves a pulsar
    // "Chat" en el mismo juego, se abre la misma conversación.
    fun idChat(juegoId: String, interesadoId: String) = "${juegoId}_$interesadoId"

    // ABRIR (o crear) EL CHAT entre el interesado y el dueño de un juego.
    // Al terminar llama a alTerminar con el id del chat; si falla, a alFallar.
    fun abrirChat(
        juegoId: String, juegoTitulo: String, juegoConsola: String, juegoTipo: String,
        duenoId: String, duenoNombre: String, interesadoId: String, interesadoNombre: String,
        alTerminar: (String) -> Unit, alFallar: (Exception) -> Unit
    ) {
        val id = idChat(juegoId, interesadoId)

        // Los datos del chat: el juego, las dos personas y "participantes"
        // (la lista con los dos uid). "participantes" es la clave de las reglas de
        // seguridad y de la búsqueda de "mis chats".
        val datos = hashMapOf(
            "juegoId" to juegoId,
            "juegoTitulo" to juegoTitulo,
            "juegoConsola" to juegoConsola,
            "juegoTipo" to juegoTipo,
            "duenoId" to duenoId,
            "duenoNombre" to duenoNombre,
            "interesadoId" to interesadoId,
            "interesadoNombre" to interesadoNombre,
            "participantes" to listOf(duenoId, interesadoId)
        )

        // set con merge: si el chat no existe lo crea; si ya existe, actualiza estos
        // datos SIN borrar el resto (por ejemplo, el último mensaje).
        // Lo hacemos así porque las reglas no dejan LEER un chat que todavía no existe.
        chats.document(id).set(datos, SetOptions.merge())
            .addOnSuccessListener { alTerminar(id) }
            .addOnFailureListener(alFallar)
    }

    // ESCUCHAR MIS CHATS en tiempo real (como dueño o como interesado).
    fun escucharMisChats(
        uid: String, alCambiar: (List<Chat>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration {
        // Igual que el catálogo: guardamos la última lista y la entregamos quitando
        // los chats con personas que he bloqueado. Si bloqueo a alguien, se refiltra al momento.
        var ultima: List<Chat> = emptyList()
        var cargado = false
        fun emitir() { if (cargado) alCambiar(ultima.filter { !Bloqueos.estaBloqueado(it.otroId(uid)) }) }
        val dejarDeObservar = Bloqueos.observar(::emitir)

        // whereArrayContains = los chats cuya lista "participantes" contiene mi uid.
        val registro = chats.whereArrayContains("participantes", uid).addSnapshotListener { resultado, error ->
            if (error != null) return@addSnapshotListener alFallar(error)

            // Los convertimos en Chat y los ordenamos: el del último mensaje más reciente, primero.
            ultima = resultado?.documents?.map { Chat.desde(it) }
                ?.sortedByDescending { it.fechaUltimoMensaje?.time ?: 0L } ?: emptyList()
            cargado = true
            emitir()
        }

        // Nuestro "mando" para dejar de escuchar: cierra Firestore y deja de observar bloqueos.
        return ListenerRegistration {
            registro.remove()
            dejarDeObservar()
        }
    }

    // ESCUCHAR UN CHAT (para la cabecera y la reserva de la conversación).
    fun escucharChat(
        chatId: String, alCambiar: (Chat) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        chats.document(chatId).addSnapshotListener { doc, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            if (doc != null && doc.exists()) alCambiar(Chat.desde(doc))
        }

    // ESCUCHAR LOS MENSAJES de un chat, ordenados del más antiguo al más nuevo
    // (ASCENDING), para que los nuevos salgan abajo.
    fun escucharMensajes(
        chatId: String, alCambiar: (List<Mensaje>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        chats.document(chatId).collection("mensajes")
            .orderBy("fecha", Query.Direction.ASCENDING)
            .addSnapshotListener { resultado, error ->
                if (error != null) return@addSnapshotListener alFallar(error)
                alCambiar(resultado?.documents?.map { Mensaje.desde(it) } ?: emptyList())
            }

    // ENVIAR UN MENSAJE. tipo = "usuario" (normal) o "sistema" (aviso automático).
    // Devuelve la tarea para poder avisar si falla (por ejemplo, si la otra persona
    // te ha bloqueado, las reglas lo rechazan).
    fun enviar(chatId: String, uid: String, texto: String, tipo: String = "usuario"): Task<Void> {
        val db = FirebaseFirestore.getInstance()
        val chat = chats.document(chatId)

        // En un "batch" (todo a la vez o nada):
        return db.batch()

            // 1) creamos el mensaje (document() sin nada = id automático)
            .set(chat.collection("mensajes").document(), hashMapOf(
                "remitenteId" to uid,
                "texto" to texto,
                "tipo" to tipo,
                "fecha" to FieldValue.serverTimestamp()
            ))

            // 2) actualizamos en el chat el último mensaje, quién lo envió y cuándo
            // (es lo que se ve en la lista de chats)
            .update(chat, mapOf(
                "ultimoMensaje" to texto,
                "ultimoRemitenteId" to uid,
                "fechaUltimoMensaje" to FieldValue.serverTimestamp()
            ))
            .commit()
    }

    // Marca en el chat si el juego está reservado (para la etiqueta "Reservado" de la lista).
    fun marcarReservado(chatId: String, reservado: Boolean) {
        chats.document(chatId).update("reservado", reservado)
    }
}
