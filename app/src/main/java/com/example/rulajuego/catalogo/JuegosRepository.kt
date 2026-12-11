package com.example.rulajuego.catalogo

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.example.rulajuego.seguridad.Bloqueos

// Repositorio centralizado que gestiona las consultas, escuchas y actualizaciones de juegos en Firestore
object JuegosRepository {
    // Devuelve la referencia a la colección de juegos en Firestore
    private val juegos get() = FirebaseFirestore.getInstance().collection("juegos")

    // Escucha en tiempo real los juegos disponibles filtrando por modalidad y usuarios bloqueados
    fun escuchar(
        modalidad: String?,
        alCambiar: (List<Juego>) -> Unit,
        alFallar: (Exception) -> Unit
    ): ListenerRegistration {
        // Inicia la consulta base sobre toda la colección de juegos
        var consulta: Query = juegos

        // Filtra la consulta por modalidad si se especifica una concreta
        if (modalidad != null) consulta = consulta.whereEqualTo("modalidad", modalidad)

        // Almacena la última lista recibida y marca si ya se completó la carga inicial
        var ultima: List<Juego> = emptyList()
        var cargado = false

        // Entrega la lista actual excluyendo los juegos de usuarios bloqueados
        fun emitir() { if (cargado) alCambiar(ultima.filter { !Bloqueos.estaBloqueado(it.duenoId) }) }

        // Observa cambios en la lista de bloqueados para refiltrar el catálogo al instante
        val dejarDeObservar = Bloqueos.observar(::emitir)

        // Suscribe la escucha en tiempo real a los cambios de la consulta en Firestore
        val registro = consulta.addSnapshotListener { resultado, error ->
            // Notifica el error y detiene el procesamiento si falla la consulta
            if (error != null) {
                alFallar(error)
                return@addSnapshotListener
            }

            // Convierte los documentos válidos, filtra los disponibles y los ordena por fecha descendente
            val lista = resultado?.documents
                ?.mapNotNull { Juego.desde(it) }
                ?.filter { it.disponible }
                ?.sortedByDescending { it.fecha }
                ?: emptyList()

            // Actualiza la caché local y emite la lista filtrada a la vista
            ultima = lista
            cargado = true
            emitir()
        }

        // Devuelve un registro compuesto que cancela tanto la consulta de Firestore como la de bloqueos
        return ListenerRegistration {
            registro.remove()
            dejarDeObservar()
        }
    }

    // Escucha en tiempo real un juego específico para conocer su estado y quién lo tiene reservado
    fun escucharJuego(
        juegoId: String, alCambiar: (Juego?, String?) -> Unit
    ): ListenerRegistration =
        juegos.document(juegoId).addSnapshotListener { doc, _ ->
            // Notifica valores nulos si el documento del juego ya no existe
            if (doc == null || !doc.exists()) return@addSnapshotListener alCambiar(null, null)

            // Entrega el modelo del juego junto con el identificador del usuario que lo reservó
            alCambiar(Juego.desde(doc), doc.getString("reservadoPor"))
        }

    // Escucha en tiempo real todos los juegos publicados por un usuario ordenados por fecha
    fun escucharDeDueno(
        uid: String, alCambiar: (List<Juego>) -> Unit, alFallar: (Exception) -> Unit
    ): ListenerRegistration =
        juegos.whereEqualTo("duenoId", uid).addSnapshotListener { resultado, error ->
            if (error != null) return@addSnapshotListener alFallar(error)
            alCambiar(resultado?.documents?.mapNotNull { Juego.desde(it) }
                ?.sortedByDescending { it.fecha } ?: emptyList())
        }

    // Asigna o libera el identificador del usuario que tiene reservado el juego
    fun cambiarReserva(juegoId: String, reservadoPor: String?): Task<Void> =
        juegos.document(juegoId).update("reservadoPor", reservadoPor)

    // Actualiza la visibilidad del juego en el catálogo y su estado de reserva
    fun cambiarDisponible(juegoId: String, disponible: Boolean, reservadoPor: String?): Task<Void> =
        juegos.document(juegoId).update(mapOf("disponible" to disponible, "reservadoPor" to reservadoPor))

    // Elimina permanentemente el documento del juego de la base de datos
    fun retirar(juegoId: String): Task<Void> = juegos.document(juegoId).delete()
}