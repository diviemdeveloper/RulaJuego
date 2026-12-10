package com.example.rulajuego.catalogo

import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.example.rulajuego.seguridad.Bloqueos

// Acceso a la colección "juegos" de Firestore
object JuegosRepository {

    private val juegos get() = FirebaseFirestore.getInstance().collection("juegos")

    // Escucha los juegos disponibles (todos o los de una modalidad) y avisa en cada cambio.
    // Devuelve el registro para dejar de escuchar con remove() al salir de la pantalla.
    fun escuchar(
        modalidad: String?,
        alCambiar: (List<Juego>) -> Unit,
        alFallar: (Exception) -> Unit
    ): ListenerRegistration {
        var consulta: Query = juegos
        if (modalidad != null) consulta = consulta.whereEqualTo("modalidad", modalidad)
        // los juegos de usuarios que he bloqueado no se muestran; si bloqueo a alguien, se vuelve a filtrar
        var ultima: List<Juego> = emptyList()
        var cargado = false
        fun emitir() { if (cargado) alCambiar(ultima.filter { !Bloqueos.estaBloqueado(it.duenoId) }) }
        val dejarDeObservar = Bloqueos.observar(::emitir)
        val registro = consulta.addSnapshotListener { resultado, error ->
            if (error != null) {
                alFallar(error)
                return@addSnapshotListener
            }
            val lista = resultado?.documents
                ?.mapNotNull { Juego.desde(it) }
                ?.filter { it.disponible }
                ?.sortedByDescending { it.fecha }
                ?: emptyList()
            ultima = lista
            cargado = true
            emitir()
        }
        return ListenerRegistration {
            registro.remove()
            dejarDeObservar()
        }
    }

    // Un juego concreto en tiempo real (reserva, disponibilidad...)
    fun escucharJuego(
        juegoId: String, alCambiar: (Juego?, String?) -> Unit
    ): ListenerRegistration =
        juegos.document(juegoId).addSnapshotListener { doc, _ ->
            if (doc == null || !doc.exists()) return@addSnapshotListener alCambiar(null, null)
            alCambiar(Juego.desde(doc), doc.getString("reservadoPor"))
        }

    // Juegos que ha publicado un usuario (también los no disponibles), el más reciente primero
    fun escucharDeDueno(
        uid: String, alCambiar: (List<Juego>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        juegos.whereEqualTo("duenoId", uid).addSnapshotListener { resultado, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            alCambiar(resultado?.documents?.mapNotNull { Juego.desde(it) }
                ?.sortedByDescending { it.fecha } ?: emptyList())
        }

    // Reservar (uid) o anular la reserva (null). Las reglas solo dejan a otro usuario
    // cambiar este campo, y solo para reservar él o anular su propia reserva.
    fun cambiarReserva(juegoId: String, reservadoPor: String?): Task<Void> =
        juegos.document(juegoId).update("reservadoPor", reservadoPor)

    // Solo el dueño: marcar si se ve en el catálogo (al prestarlo, alquilarlo o devolverlo)
    fun cambiarDisponible(juegoId: String, disponible: Boolean, reservadoPor: String?): Task<Void> =
        juegos.document(juegoId).update(mapOf("disponible" to disponible, "reservadoPor" to reservadoPor))

    // Solo el dueño: quitar el juego del catálogo
    fun retirar(juegoId: String): Task<Void> = juegos.document(juegoId).delete()

    // Sube los tres juegos de ejemplo con el usuario actual como dueño en Firestore
    // (las reglas lo exigen). Si ya existen no los toca. Devuelve cuántos ha creado.
    fun crearEjemplos(uid: String, alTerminar: (Int) -> Unit, alFallar: (Exception) -> Unit) {
        val tareas: List<Task<Boolean>> = ejemplos(uid).map { (id, datos) ->
            val ref = juegos.document(id)
            ref.get().continueWithTask { lectura ->
                if (lectura.result?.exists() == true) Tasks.forResult(false)
                else ref.set(datos).continueWith { true }
            }
        }
        Tasks.whenAllSuccess<Boolean>(tareas)
            .addOnSuccessListener { creados -> alTerminar(creados.count { it }) }
            .addOnFailureListener { alFallar(it) }
    }

    private fun ejemplos(uid: String): List<Pair<String, Map<String, Any?>>> = listOf(
        "ejemplo-call" to juego(
            uid, "Call of Duty: Modern Warfare 4", "PlayStation", "PS5", "alquiler", "Como nuevo",
            "Edición física española con caja y disco impecables.\nEnvío protegido.",
            2.50, "Carlos_PS", 4.9, "call"
        ),
        "ejemplo-kart" to juego(
            uid, "Mario Kart 8 Deluxe", "Nintendo", "Switch", "intercambio", "Precintado",
            "Cartucho original en perfecto funcionamiento con su caja.",
            0.0, "ElenaSwitch", 5.0, "kart"
        ),
        "ejemplo-halo" to juego(
            uid, "Halo Infinite", "Xbox", "Xbox Series X", "prestamo", "Buen estado",
            "Juego de Xbox Series X/One listo para envío inmediato.",
            0.0, "AlexXbox", 4.8, "halo"
        )
    )

    private fun juego(
        uid: String, titulo: String, plataforma: String, consola: String, modalidad: String,
        estado: String, descripcion: String, precioDia: Double, duenoNombre: String,
        duenoValoracion: Double, caratula: String
    ): Map<String, Any?> = hashMapOf(
        "titulo" to titulo,
        "plataforma" to plataforma,
        "consola" to consola,
        "modalidad" to modalidad,
        "estado" to estado,
        "descripcion" to descripcion,
        "precioDia" to precioDia,
        "duenoId" to uid,
        "duenoNombre" to duenoNombre,
        "duenoValoracion" to duenoValoracion,
        "imagenUrl" to "",
        "caratula" to caratula,
        "disponible" to true,
        "reservadoPor" to null,
        "ejemplo" to true,
        "fechaPublicacion" to FieldValue.serverTimestamp()
    )
}
