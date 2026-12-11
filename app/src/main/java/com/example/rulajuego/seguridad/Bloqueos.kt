// ==========================================================================
// ARCHIVO: seguridad/Bloqueos.kt
// QUÉ ES: la lista de usuarios que YO he bloqueado.
// Se guarda en Firestore en usuarios/{miUid}/bloqueados/{suUid}
// y además tenemos una COPIA EN MEMORIA para filtrar al instante el catálogo
// y los chats (sin esperar a la base de datos).
// LAS DOS CARAS DEL BLOQUEO:
//   - si YO bloqueo: la app oculta sus juegos y su chat y no me deja escribirle.
//   - si ÉL me bloquea: las reglas de Firestore rechazan que le escriba, le pida
//     o le reserve un juego (esto se comprueba en el servidor y no se puede saltar).
// ==========================================================================
package com.example.rulajuego.seguridad

// IMPORTS: Sesion, Task y herramientas de Firestore (incluido el tipo de error).
import com.example.rulajuego.Sesion
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

// "object" = solo hay uno en toda la app.
object Bloqueos {
    // ids = mis bloqueados en memoria: uid -> nombre.
    private var ids: Map<String, String> = emptyMap()

    // uidEscuchado = de qué usuario estamos escuchando los bloqueos (cambia si se cierra sesión).
    private var uidEscuchado: String? = null

    // escucha = el mando de la escucha de Firestore.
    private var escucha: ListenerRegistration? = null

    // observadores = funciones a las que avisamos cuando cambian los bloqueos
    // (las listas del catálogo y de los chats, para volver a filtrarse).
    // "() -> Unit" = una función sin parámetros que no devuelve nada.
    private val observadores = mutableListOf<() -> Unit>()

    // Atajo para la subcolección usuarios/{uid}/bloqueados.
    private fun coleccion(uid: String) =
        FirebaseFirestore.getInstance().collection("usuarios").document(uid).collection("bloqueados")

    // EMPEZAR A ESCUCHAR MIS BLOQUEOS (o cambiar de usuario).
    // Todas las demás funciones la llaman primero, así que se pone en marcha sola.
    fun empezar() {
        val uid = Sesion.uid()

        // Si ya estamos escuchando a este mismo usuario, no hacemos nada.
        if (uid == uidEscuchado) return

        // Si ha cambiado el usuario: cerramos la escucha anterior, vaciamos la lista y avisamos.
        escucha?.remove()
        escucha = null
        uidEscuchado = uid
        ids = emptyMap()
        avisar()

        // Si ahora es un invitado, no hay nada que escuchar.
        if (uid == null) return

        // Escuchamos sus bloqueados: cada vez que cambian, rehacemos el mapa uid -> nombre
        // ("associate" convierte la lista de documentos en un mapa) y avisamos.
        escucha = coleccion(uid).addSnapshotListener { resultado, _ ->
            if (resultado == null) return@addSnapshotListener
            ids = resultado.documents.associate { it.id to (it.getString("nombre") ?: "Usuario") }
            avisar()
        }
    }

    // ¿He bloqueado a este uid? ("in" = está dentro de)
    fun estaBloqueado(uid: String): Boolean {
        empezar()
        return uid in ids
    }

    // Mis bloqueados como lista de pares (uid, nombre), ordenada por nombre. La usa Ajustes.
    fun lista(): List<Pair<String, String>> {
        empezar()
        return ids.toList().sortedBy { it.second.lowercase() }
    }

    // BLOQUEAR a alguien:
    fun bloquear(otroUid: String, otroNombre: String): Task<Void> {
        // Hace falta sesión (si no la hay, "error" lanza un fallo).
        val miUid = Sesion.uid() ?: error("Sin sesión")

        // 1) Lo añadimos YA a la lista en memoria y avisamos: la pantalla cambia al instante.
        ids = ids + (otroUid to otroNombre)
        avisar()

        // 2) Lo guardamos en Firestore con su nombre y la fecha.
        return coleccion(miUid).document(otroUid)
            .set(hashMapOf("nombre" to otroNombre, "fecha" to FieldValue.serverTimestamp()))
    }

    // DESBLOQUEAR: lo quitamos de la memoria, avisamos y borramos su documento.
    fun desbloquear(otroUid: String): Task<Void> {
        val miUid = Sesion.uid() ?: error("Sin sesión")
        ids = ids - otroUid
        avisar()
        return coleccion(miUid).document(otroUid).delete()
    }

    // APUNTARSE A LOS CAMBIOS: guarda la función y devuelve otra función para desapuntarse.
    fun observar(alCambiar: () -> Unit): () -> Unit {
        empezar()
        observadores += alCambiar
        return { observadores -= alCambiar }
    }

    // Llama a todos los observadores. (toList() hace una copia por si alguno se desapunta mientras.)
    private fun avisar() = observadores.toList().forEach { it() }

    // ¿El error es porque las REGLAS de Firestore lo han prohibido (PERMISSION_DENIED)?
    // Normalmente significa que la otra persona me ha bloqueado. Sirve para mostrar
    // un mensaje claro en vez del error técnico.
    fun esRechazo(e: Exception) =
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
}
