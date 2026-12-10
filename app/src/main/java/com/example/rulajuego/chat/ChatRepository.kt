package com.example.rulajuego.chat

import com.example.rulajuego.seguridad.Bloqueos
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

// Chats y mensajes guardados en Firestore (colecciones chats y chats/{id}/mensajes)
object ChatRepository {

    private val chats get() = FirebaseFirestore.getInstance().collection("chats")

    // Un chat por juego y por interesado: así cada persona tiene su conversación con el dueño
    fun idChat(juegoId: String, interesadoId: String) = "${juegoId}_$interesadoId"

    // Crea el chat si no existe (o lo deja igual si ya existía) y devuelve su id.
    // Se usa set con merge para no tener que leerlo antes: las reglas no dejan leer
    // un chat que todavía no existe.
    fun abrirChat(
        juegoId: String, juegoTitulo: String, juegoConsola: String, juegoTipo: String,
        duenoId: String, duenoNombre: String, interesadoId: String, interesadoNombre: String,
        alTerminar: (String) -> Unit, alFallar: (Exception) -> Unit
    ) {
        val id = idChat(juegoId, interesadoId)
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
        chats.document(id).set(datos, SetOptions.merge())
            .addOnSuccessListener { alTerminar(id) }
            .addOnFailureListener(alFallar)
    }

    // Mis chats (soy dueño o interesado), el más reciente primero
    fun escucharMisChats(
        uid: String, alCambiar: (List<Chat>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration {
        // los chats con usuarios que he bloqueado no se muestran
        var ultima: List<Chat> = emptyList()
        var cargado = false
        fun emitir() { if (cargado) alCambiar(ultima.filter { !Bloqueos.estaBloqueado(it.otroId(uid)) }) }
        val dejarDeObservar = Bloqueos.observar(::emitir)
        val registro = chats.whereArrayContains("participantes", uid).addSnapshotListener { resultado, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            ultima = resultado?.documents?.map { Chat.desde(it) }
                ?.sortedByDescending { it.fechaUltimoMensaje?.time ?: 0L } ?: emptyList()
            cargado = true
            emitir()
        }
        return ListenerRegistration {
            registro.remove()
            dejarDeObservar()
        }
    }

    // Datos de un chat (cabecera, reserva...)
    fun escucharChat(
        chatId: String, alCambiar: (Chat) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        chats.document(chatId).addSnapshotListener { doc, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            if (doc != null && doc.exists()) alCambiar(Chat.desde(doc))
        }

    // Mensajes de un chat, del más antiguo al más nuevo
    fun escucharMensajes(
        chatId: String, alCambiar: (List<Mensaje>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        chats.document(chatId).collection("mensajes")
            .orderBy("fecha", Query.Direction.ASCENDING)
            .addSnapshotListener { resultado, error ->
                if (error != null) return@addSnapshotListener alFallar(error)
                alCambiar(resultado?.documents?.map { Mensaje.desde(it) } ?: emptyList())
            }

    // Guarda un mensaje y actualiza el último mensaje del chat, todo a la vez
    // Falla si la otra persona me ha bloqueado (lo impiden las reglas de Firestore)
    fun enviar(chatId: String, uid: String, texto: String, tipo: String = "usuario"): Task<Void> {
        val db = FirebaseFirestore.getInstance()
        val chat = chats.document(chatId)
        return db.batch()
            .set(chat.collection("mensajes").document(), hashMapOf(
                "remitenteId" to uid,
                "texto" to texto,
                "tipo" to tipo,
                "fecha" to FieldValue.serverTimestamp()
            ))
            .update(chat, mapOf(
                "ultimoMensaje" to texto,
                "ultimoRemitenteId" to uid,
                "fechaUltimoMensaje" to FieldValue.serverTimestamp()
            ))
            .commit()
    }

    // Marca en el chat si el juego está reservado (lo ve la lista de chats)
    fun marcarReservado(chatId: String, reservado: Boolean) {
        chats.document(chatId).update("reservado", reservado)
    }
}
