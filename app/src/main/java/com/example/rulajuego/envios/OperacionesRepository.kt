package com.example.rulajuego.envios

import com.example.rulajuego.catalogo.JuegosRepository
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

// Gestiona la creación, escucha en tiempo real y actualización de estado de las operaciones de envío
object OperacionesRepository {
    // Devuelve la referencia a la colección de operaciones en Firestore
    private val operaciones get() = FirebaseFirestore.getInstance().collection("operaciones")

    // Crea una nueva solicitud de envío en estado pendiente con la marca de tiempo del servidor
    fun crear(
        juegoId: String, juegoTitulo: String, tipo: String,
        duenoId: String, duenoNombre: String, solicitanteId: String, solicitanteNombre: String,
        dias: Int, seguro: Boolean, precioTotal: Double,
        empresaEnvio: String, fechaRecogida: String, direccionEntrega: String
    ): Task<*> = operaciones.add(hashMapOf(
        "juegoId" to juegoId,
        "juegoTitulo" to juegoTitulo,
        "tipo" to tipo,
        "duenoId" to duenoId,
        "duenoNombre" to duenoNombre,
        "solicitanteId" to solicitanteId,
        "solicitanteNombre" to solicitanteNombre,
        "estado" to "pendiente",
        "dias" to dias,
        "seguro" to seguro,
        "precioTotal" to precioTotal,
        "empresaEnvio" to empresaEnvio,
        "fechaRecogida" to fechaRecogida,
        "direccionEntrega" to direccionEntrega,
        "fechaCreacion" to FieldValue.serverTimestamp()
    ))

    // Escucha en tiempo real las solicitudes enviadas y recibidas por el usuario combinando dos consultas
    fun escucharMias(
        uid: String, alCambiar: (List<Operacion>) -> Unit, alFallar: (Exception) -> Unit
    ): List<ListenerRegistration> {
        // Almacena por separado las solicitudes realizadas y recibidas indexadas por su identificador
        val pedidas = HashMap<String, Operacion>()
        val recibidas = HashMap<String, Operacion>()

        // Combina ambas colecciones, elimina duplicados, ordena por fecha descendente y notifica a la vista
        fun avisar() = alCambiar((pedidas.values + recibidas.values)
            .distinctBy { it.id }
            .sortedByDescending { it.fechaCreacion?.time ?: Long.MAX_VALUE })

        // Escucha los cambios en las solicitudes donde el usuario participa como solicitante
        val a = operaciones.whereEqualTo("solicitanteId", uid).addSnapshotListener { r, e ->
            if (e != null) return@addSnapshotListener alFallar(e)
            pedidas.clear()
            r?.documents?.forEach { pedidas[it.id] = Operacion.desde(it) }
            avisar()
        }

        // Escucha los cambios en las solicitudes donde el usuario participa como propietario del juego
        val b = operaciones.whereEqualTo("duenoId", uid).addSnapshotListener { r, e ->
            if (e != null) return@addSnapshotListener alFallar(e)
            recibidas.clear()
            r?.documents?.forEach { recibidas[it.id] = Operacion.desde(it) }
            avisar()
        }
        return listOf(a, b)
    }

    // Actualiza el estado de la solicitud y sincroniza la disponibilidad del juego si actúa el dueño
    fun cambiarEstado(op: Operacion, nuevoEstado: String, soyDueno: Boolean): Task<Void> {
        // Guarda el nuevo estado de la operación en Firestore
        val tarea = operaciones.document(op.id).update("estado", nuevoEstado)

        // Actualiza la disponibilidad del juego en el catálogo cuando la acción la realiza el propietario
        if (soyDueno) {
            when {
                // Oculta el juego del catálogo y lo marca como reservado al aceptar la solicitud
                nuevoEstado == "aceptada" ->
                    JuegosRepository.cambiarDisponible(op.juegoId, false, op.solicitanteId)

                // Restaura la disponibilidad del juego al marcarlo como devuelto o cancelar una reserva aceptada
                nuevoEstado == "devuelta" ||
                        (nuevoEstado == "cancelada" && op.estado == "aceptada") ->
                    JuegosRepository.cambiarDisponible(op.juegoId, true, null)
            }
        }
        return tarea
    }
}