package com.example.rulajuego.seguridad

import com.example.rulajuego.Sesion
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
// Gestiona la lista de usuarios bloqueados en memoria y sincroniza los cambios con Firestore
object Bloqueos {
    // Almacena en memoria los usuarios bloqueados asociando su identificador con su nombre
    private var ids: Map<String, String> = emptyMap()

    // Guarda el identificador del usuario cuyos bloqueos se están escuchando actualmente
    private var uidEscuchado: String? = null

    // Mantiene la referencia de la suscripción activa en Firestore para poder detenerla
    private var escucha: ListenerRegistration? = null

    // Lista de funciones que se ejecutan automáticamente cuando cambia el estado de los bloqueos
    private val observadores = mutableListOf<() -> Unit>()

    // Devuelve la referencia a la subcolección de bloqueados de un usuario en Firestore
    private fun coleccion(uid: String) =
        FirebaseFirestore.getInstance().collection("usuarios").document(uid).collection("bloqueados")

    // Inicia o reinicia la escucha en tiempo real de los bloqueos del usuario con sesión activa
    fun empezar() {
        val uid = Sesion.uid()

        // Evita reiniciar la escucha si ya corresponde al usuario actual
        if (uid == uidEscuchado) return

        // Detiene la escucha anterior, limpia los datos en memoria y notifica a los observadores
        escucha?.remove()
        escucha = null
        uidEscuchado = uid
        ids = emptyMap()
        avisar()

        // Detiene el proceso si no hay ningún usuario con sesión iniciada
        if (uid == null) return

        // Escucha los cambios en Firestore y actualiza el mapa de bloqueados en tiempo real
        escucha = coleccion(uid).addSnapshotListener { resultado, _ ->
            if (resultado == null) return@addSnapshotListener
            ids = resultado.documents.associate { it.id to (it.getString("nombre") ?: "Usuario") }
            avisar()
        }
    }

    // Comprueba si un identificador de usuario se encuentra en la lista de bloqueados
    fun estaBloqueado(uid: String): Boolean {
        empezar()
        return uid in ids
    }

    // Devuelve la lista de usuarios bloqueados ordenada alfabéticamente por nombre
    fun lista(): List<Pair<String, String>> {
        empezar()
        return ids.toList().sortedBy { it.second.lowercase() }
    }

    // Añade un usuario a la lista de bloqueados en memoria y guarda el registro en Firestore
    fun bloquear(otroUid: String, otroNombre: String): Task<Void> {
        // Verifica que exista una sesión iniciada antes de realizar el bloqueo
        val miUid = Sesion.uid() ?: error("Sin sesión")

        // Actualiza inmediatamente la memoria local y notifica para reflejar el cambio al instante
        ids = ids + (otroUid to otroNombre)
        avisar()

        // Guarda el bloqueo con el nombre y la fecha en la base de datos
        return coleccion(miUid).document(otroUid)
            .set(hashMapOf("nombre" to otroNombre, "fecha" to FieldValue.serverTimestamp()))
    }

    // Elimina un usuario de la lista de bloqueados en memoria y borra su documento en Firestore
    fun desbloquear(otroUid: String): Task<Void> {
        val miUid = Sesion.uid() ?: error("Sin sesión")
        ids = ids - otroUid
        avisar()
        return coleccion(miUid).document(otroUid).delete()
    }

    // Registra una función observadora y devuelve otra función para cancelar la suscripción
    fun observar(alCambiar: () -> Unit): () -> Unit {
        empezar()
        observadores += alCambiar
        return { observadores -= alCambiar }
    }

    // Ejecuta todas las funciones observadoras registradas sobre una copia segura de la lista
    private fun avisar() = observadores.toList().forEach { it() }

    // Comprueba si una excepción corresponde a un permiso denegado por bloqueo en Firestore
    fun esRechazo(e: Exception) =
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
}
