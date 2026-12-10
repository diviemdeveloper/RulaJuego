package com.example.rulajuego.seguridad

import com.example.rulajuego.Sesion
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

// Usuarios que he bloqueado, en usuarios/{miUid}/bloqueados/{suUid}.
// Se mantiene una copia en memoria para filtrar el catálogo y los chats al momento.
// Que el bloqueado no pueda escribirme ni pedirme juegos lo comprueban las reglas de Firestore.
object Bloqueos {

    private var ids: Map<String, String> = emptyMap() // uid -> nombre
    private var uidEscuchado: String? = null
    private var escucha: ListenerRegistration? = null
    private val observadores = mutableListOf<() -> Unit>()

    private fun coleccion(uid: String) =
        FirebaseFirestore.getInstance().collection("usuarios").document(uid).collection("bloqueados")

    // Empieza a escuchar mis bloqueos (o cambia de usuario si se ha cerrado sesión)
    fun empezar() {
        val uid = Sesion.uid()
        if (uid == uidEscuchado) return
        escucha?.remove()
        escucha = null
        uidEscuchado = uid
        ids = emptyMap()
        avisar()
        if (uid == null) return
        escucha = coleccion(uid).addSnapshotListener { resultado, _ ->
            if (resultado == null) return@addSnapshotListener
            ids = resultado.documents.associate { it.id to (it.getString("nombre") ?: "Usuario") }
            avisar()
        }
    }

    fun estaBloqueado(uid: String): Boolean {
        empezar()
        return uid in ids
    }

    // Lista para Ajustes: (uid, nombre) ordenada por nombre
    fun lista(): List<Pair<String, String>> {
        empezar()
        return ids.toList().sortedBy { it.second.lowercase() }
    }

    fun bloquear(otroUid: String, otroNombre: String): Task<Void> {
        val miUid = Sesion.uid() ?: error("Sin sesión")
        ids = ids + (otroUid to otroNombre)
        avisar()
        return coleccion(miUid).document(otroUid)
            .set(hashMapOf("nombre" to otroNombre, "fecha" to FieldValue.serverTimestamp()))
    }

    fun desbloquear(otroUid: String): Task<Void> {
        val miUid = Sesion.uid() ?: error("Sin sesión")
        ids = ids - otroUid
        avisar()
        return coleccion(miUid).document(otroUid).delete()
    }

    // Avisa cuando cambian los bloqueos. Devuelve la función para dejar de avisar.
    fun observar(alCambiar: () -> Unit): () -> Unit {
        empezar()
        observadores += alCambiar
        return { observadores -= alCambiar }
    }

    private fun avisar() = observadores.toList().forEach { it() }

    // true si Firestore ha rechazado algo por las reglas (por ejemplo, porque esa persona me ha bloqueado)
    fun esRechazo(e: Exception) =
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
}
