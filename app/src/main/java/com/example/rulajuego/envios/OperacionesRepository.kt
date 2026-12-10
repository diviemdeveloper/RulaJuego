package com.example.rulajuego.envios

import com.example.rulajuego.catalogo.JuegosRepository
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

// Solicitudes de envío guardadas en la colección "operaciones"
object OperacionesRepository {

    private val operaciones get() = FirebaseFirestore.getInstance().collection("operaciones")

    // Crea la solicitud en estado "pendiente" (la crea siempre el solicitante, como piden las reglas)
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

    // Mis operaciones: las que pido y las que me piden. Las reglas solo dejan leer las propias,
    // así que se hacen dos consultas y se juntan (la más reciente primero).
    fun escucharMias(
        uid: String, alCambiar: (List<Operacion>) -> Unit, alFallar: (Exception) -> Unit
    ): List<ListenerRegistration> {
        val pedidas = HashMap<String, Operacion>()
        val recibidas = HashMap<String, Operacion>()
        fun avisar() = alCambiar((pedidas.values + recibidas.values)
            .distinctBy { it.id }
            .sortedByDescending { it.fechaCreacion?.time ?: Long.MAX_VALUE })

        val a = operaciones.whereEqualTo("solicitanteId", uid).addSnapshotListener { r, e ->
            if (e != null) return@addSnapshotListener alFallar(e)
            pedidas.clear()
            r?.documents?.forEach { pedidas[it.id] = Operacion.desde(it) }
            avisar()
        }
        val b = operaciones.whereEqualTo("duenoId", uid).addSnapshotListener { r, e ->
            if (e != null) return@addSnapshotListener alFallar(e)
            recibidas.clear()
            r?.documents?.forEach { recibidas[it.id] = Operacion.desde(it) }
            avisar()
        }
        return listOf(a, b)
    }

    // Cambia el estado y, si lo hace el dueño, actualiza el juego en el catálogo:
    // aceptada -> deja de estar disponible; devuelta o cancelada tras aceptar -> vuelve a estarlo
    fun cambiarEstado(op: Operacion, nuevoEstado: String, soyDueno: Boolean): Task<Void> {
        val tarea = operaciones.document(op.id).update("estado", nuevoEstado)
        if (soyDueno) {
            when {
                nuevoEstado == "aceptada" ->
                    JuegosRepository.cambiarDisponible(op.juegoId, false, op.solicitanteId)
                nuevoEstado == "devuelta" ||
                        (nuevoEstado == "cancelada" && op.estado == "aceptada") ->
                    JuegosRepository.cambiarDisponible(op.juegoId, true, null)
            }
        }
        return tarea
    }
}
