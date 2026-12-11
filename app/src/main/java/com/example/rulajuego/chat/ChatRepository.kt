package com.example.rulajuego.chat

import com.example.rulajuego.seguridad.Bloqueos
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

// Esto es el repositorio que se encarga de gestionar los chats y mensajes con Firebase
object ChatRepository {

    // Aqui accedemos a la coleccion de chats
    private val chats get() = FirebaseFirestore.getInstance().collection("chats")

    // Esto sirve para que no se creen varios chats entre el mismo interesado y el mismo juego
    fun idChat(juegoId: String, interesadoId: String) = "${juegoId}_$interesadoId"

    // Esta funcion sirve para abrir un chat o crearlo si no existe
    fun abrirChat(
        juegoId: String, juegoTitulo: String, juegoConsola: String, juegoTipo: String,
        duenoId: String, duenoNombre: String, interesadoId: String, interesadoNombre: String,
        alTerminar: (String) -> Unit, alFallar: (Exception) -> Unit
    ) {
        val id = idChat(juegoId, interesadoId)

        // Aqui guardamos los datos del juego y de las dos personas que participan en el chat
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

        // Si el chat ya existe actualizamos los datos sin borrar los mensajes anteriores
        chats.document(id).set(datos, SetOptions.merge())
            .addOnSuccessListener { alTerminar(id) }
            .addOnFailureListener(alFallar)
    }

    // Esto sirve para obtener todos los chats del usuario y actualizarlos en tiempo real
    fun escucharMisChats(
        uid: String, alCambiar: (List<Chat>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration {

        var ultima: List<Chat> = emptyList()
        var cargado = false

        // Aqui filtramos los chats para que no aparezcan los usuarios que tenemos bloqueados
        fun emitir() { if (cargado) alCambiar(ultima.filter { !Bloqueos.estaBloqueado(it.otroId(uid)) }) }
        val dejarDeObservar = Bloqueos.observar(::emitir)

        // Buscamos los chats en los que participa nuestro usuario
        val registro = chats.whereArrayContains("participantes", uid).addSnapshotListener { resultado, error ->
            if (error != null) return@addSnapshotListener alFallar(error)

            // Aqui ordenamos los chats para que aparezcan primero los mas recientes
            ultima = resultado?.documents?.map { Chat.desde(it) }
                ?.sortedByDescending { it.fechaUltimoMensaje?.time ?: 0L } ?: emptyList()

            cargado = true
            emitir()
        }

        // Esto sirve para dejar de escuchar los cambios cuando ya no hace falta
        return ListenerRegistration {
            registro.remove()
            dejarDeObservar()
        }
    }

    // Esto sirve para estar pendiente de los cambios de una conversacion concreta
    fun escucharChat(
        chatId: String, alCambiar: (Chat) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        chats.document(chatId).addSnapshotListener { doc, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            if (doc != null && doc.exists()) alCambiar(Chat.desde(doc))
        }

    // Aqui obtenemos los mensajes del chat y los ordenamos del mas antiguo al mas nuevo
    // Asi los mensajes nuevos aparecen abajo de la conversacion
    fun escucharMensajes(
        chatId: String, alCambiar: (List<Mensaje>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        chats.document(chatId).collection("mensajes")
            .orderBy("fecha", Query.Direction.ASCENDING)
            .addSnapshotListener { resultado, error ->
                if (error != null) return@addSnapshotListener alFallar(error)
                alCambiar(resultado?.documents?.map { Mensaje.desde(it) } ?: emptyList())
            }

    // Esta es la funcion que usamos para enviar mensajes normales o avisos del sistema
    fun enviar(chatId: String, uid: String, texto: String, tipo: String = "usuario"): Task<Void> {
        val db = FirebaseFirestore.getInstance()
        val chat = chats.document(chatId)

        // Usamos batch para que las dos operaciones se hagan juntas o no se haga ninguna
        return db.batch()

            // Aqui guardamos el mensaje con su texto, quien lo envia y la fecha
            .set(chat.collection("mensajes").document(), hashMapOf(
                "remitenteId" to uid,
                "texto" to texto,
                "tipo" to tipo,
                "fecha" to FieldValue.serverTimestamp()
            ))

            // Esto actualiza el ultimo mensaje que aparece en la lista de conversaciones
            .update(chat, mapOf(
                "ultimoMensaje" to texto,
                "ultimoRemitenteId" to uid,
                "fechaUltimoMensaje" to FieldValue.serverTimestamp()
            ))
            .commit()
    }

    // Esto sirve para indicar en el chat si el juego esta reservado o no
    fun marcarReservado(chatId: String, reservado: Boolean) {
        chats.document(chatId).update("reservado", reservado)
    }
}