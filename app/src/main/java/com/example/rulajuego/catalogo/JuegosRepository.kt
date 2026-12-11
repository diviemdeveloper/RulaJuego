// ==========================================================================
// ARCHIVO: catalogo/JuegosRepository.kt
// QUÉ ES: el ÚNICO sitio que habla con la colección "juegos" de Firestore.
// Las pantallas le piden datos ("dame los juegos", "reserva este juego"...)
// y él se encarga de leer o escribir en la base de datos.
// Separar esto de las pantallas hace el código más ordenado ("patrón repositorio").
// ==========================================================================
package com.example.rulajuego.catalogo

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

// IMPORTS: Bloqueos (para ocultar juegos de usuarios bloqueados), Task (una tarea
// que termina más tarde) y las herramientas de Firestore.
import com.example.rulajuego.seguridad.Bloqueos

// "object" = solo existe un JuegosRepository en toda la app.
object JuegosRepository {
    // Atajo para la colección "juegos" de Firestore.
    private val juegos get() = FirebaseFirestore.getInstance().collection("juegos")

    // ESCUCHAR EL CATÁLOGO EN TIEMPO REAL.
    // Parámetros:
    // - modalidad: "alquiler", "prestamo", "intercambio" o null (todos)
    // - alCambiar: función a la que llamamos con la lista de juegos cada vez que cambia algo
    // - alFallar: función a la que llamamos si hay un error
    // Devuelve un "ListenerRegistration": el mando para dejar de escuchar con remove().
    fun escuchar(
        modalidad: String?,
        alCambiar: (List<Juego>) -> Unit,
        alFallar: (Exception) -> Unit
    ): ListenerRegistration {
        // PASO 1: la consulta empieza siendo "toda la colección"...
        var consulta: Query = juegos

        // ...y si hay modalidad, nos quedamos solo con los juegos de esa modalidad.
        if (modalidad != null) consulta = consulta.whereEqualTo("modalidad", modalidad)

        // PASO 2: guardamos la última lista recibida y si ya ha llegado alguna.
        var ultima: List<Juego> = emptyList()
        var cargado = false

        // emitir() entrega la lista QUITANDO los juegos de usuarios que he bloqueado.
        fun emitir() { if (cargado) alCambiar(ultima.filter { !Bloqueos.estaBloqueado(it.duenoId) }) }

        // Nos apuntamos a los cambios de bloqueos: si bloqueo a alguien, la lista se
        // vuelve a filtrar al momento, sin recargar. "::emitir" = la función emitir.
        val dejarDeObservar = Bloqueos.observar(::emitir)

        // PASO 3: addSnapshotListener deja una ESCUCHA abierta: Firestore llama a este
        // bloque al principio y cada vez que un juego se añade, cambia o se borra.
        val registro = consulta.addSnapshotListener { resultado, error ->
            // Si hay error, avisamos y salimos.
            if (error != null) {
                alFallar(error)
                return@addSnapshotListener
            }

            // PASO 4: convertimos los documentos en la lista final:
            // - mapNotNull: los pasamos a Juego (descartando los que dan null)
            // - filter: solo los disponibles
            // - sortedByDescending: del más nuevo al más antiguo
            val lista = resultado?.documents
                ?.mapNotNull { Juego.desde(it) }
                ?.filter { it.disponible }
                ?.sortedByDescending { it.fecha }
                ?: emptyList()

            // PASO 5: la guardamos y la entregamos (ya filtrada por bloqueos).
            ultima = lista
            cargado = true
            emitir()
        }

        // Devolvemos nuestro propio "mando": al hacer remove() cierra la escucha de
        // Firestore y deja de observar los bloqueos.
        return ListenerRegistration {
            registro.remove()
            dejarDeObservar()
        }
    }

    // ESCUCHAR UN SOLO JUEGO en tiempo real.
    // Lo usa el chat para saber quién tiene el juego reservado.
    fun escucharJuego(
        juegoId: String, alCambiar: (Juego?, String?) -> Unit
    ): ListenerRegistration =
        juegos.document(juegoId).addSnapshotListener { doc, _ ->
            // Si el juego ya no existe, avisamos con null.
            if (doc == null || !doc.exists()) return@addSnapshotListener alCambiar(null, null)

            // Si existe, entregamos el juego y el uid de quien lo ha reservado.
            alCambiar(Juego.desde(doc), doc.getString("reservadoPor"))
        }

    // ESCUCHAR LOS JUEGOS DE UN USUARIO (también los no disponibles).
    // Lo usa el Perfil para "Mis juegos publicados".
    // whereEqualTo("duenoId", uid) = solo los juegos cuyo dueño es ese uid.
    fun escucharDeDueno(
        uid: String, alCambiar: (List<Juego>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        juegos.whereEqualTo("duenoId", uid).addSnapshotListener { resultado, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            alCambiar(resultado?.documents?.mapNotNull { Juego.desde(it) }
                ?.sortedByDescending { it.fecha } ?: emptyList())
        }

    // RESERVAR (uid) o ANULAR la reserva (null).
    // Las reglas de Firestore solo dejan a otro usuario cambiar este campo
    // para reservarlo él mismo o anular su propia reserva.
    fun cambiarReserva(juegoId: String, reservadoPor: String?): Task<Void> =
        juegos.document(juegoId).update("reservadoPor", reservadoPor)

    // MOSTRAR u OCULTAR el juego en el catálogo (solo el dueño).
    // Se usa al aceptar una solicitud (se oculta) y al devolverse el juego (vuelve a verse).
    fun cambiarDisponible(juegoId: String, disponible: Boolean, reservadoPor: String?): Task<Void> =
        juegos.document(juegoId).update(mapOf("disponible" to disponible, "reservadoPor" to reservadoPor))

    // BORRAR el juego del catálogo (solo el dueño o un administrador).
    fun retirar(juegoId: String): Task<Void> = juegos.document(juegoId).delete()
}
