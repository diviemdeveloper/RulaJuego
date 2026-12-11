// ==========================================================================
// ARCHIVO: envios/OperacionesRepository.kt
// QUÉ ES: el único sitio que habla con la colección "operaciones" (las solicitudes
// de envío): crearlas, escucharlas y cambiar su estado.
// ==========================================================================
package com.example.rulajuego.envios

// IMPORTS: el repositorio de juegos (para ocultar/mostrar el juego), Task y Firestore.
import com.example.rulajuego.catalogo.JuegosRepository
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

// "object" = solo hay uno en toda la app.
object OperacionesRepository {
    // Atajo para la colección "operaciones".
    private val operaciones get() = FirebaseFirestore.getInstance().collection("operaciones")

    // CREAR UNA SOLICITUD nueva en estado "pendiente".
    // La crea siempre quien pide el juego (las reglas de seguridad lo exigen).
    // "Task<*>" = una tarea que terminará más tarde (para saber si salió bien o mal).
    fun crear(
        juegoId: String, juegoTitulo: String, tipo: String,
        duenoId: String, duenoNombre: String, solicitanteId: String, solicitanteNombre: String,
        dias: Int, seguro: Boolean, precioTotal: Double,
        empresaEnvio: String, fechaRecogida: String, direccionEntrega: String

    // add() crea un documento con id automático con todos estos campos.
    // La fecha la pone el servidor (serverTimestamp).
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

    // ESCUCHAR MIS SOLICITUDES: las que YO pido y las que ME piden.
    // Las reglas solo dejan leer las operaciones donde eres dueño o solicitante,
    // y Firestore no deja hacer una consulta "A o B" así. Por eso abrimos
    // DOS escuchas y juntamos los resultados.
    // Devuelve una lista con los dos "mandos" para poder cerrarlas.
    fun escucharMias(
        uid: String, alCambiar: (List<Operacion>) -> Unit, alFallar: (Exception) -> Unit
    ): List<ListenerRegistration> {
        // Dos "cajones": las que pido y las que recibo (clave = id de la operación).
        val pedidas = HashMap<String, Operacion>()
        val recibidas = HashMap<String, Operacion>()

        // avisar() junta los dos cajones, quita repetidas (distinctBy) y ordena
        // de la más nueva a la más antigua. Luego se lo entrega a la pantalla.
        fun avisar() = alCambiar((pedidas.values + recibidas.values)
            .distinctBy { it.id }
            .sortedByDescending { it.fechaCreacion?.time ?: Long.MAX_VALUE })

        // Escucha 1: las que PIDO yo (solicitanteId = mi uid). Cada vez que cambian,
        // vaciamos su cajón, lo rellenamos y avisamos.
        val a = operaciones.whereEqualTo("solicitanteId", uid).addSnapshotListener { r, e ->
            if (e != null) return@addSnapshotListener alFallar(e)
            pedidas.clear()
            r?.documents?.forEach { pedidas[it.id] = Operacion.desde(it) }
            avisar()
        }

        // Escucha 2: las que ME PIDEN (duenoId = mi uid). Igual.
        val b = operaciones.whereEqualTo("duenoId", uid).addSnapshotListener { r, e ->
            if (e != null) return@addSnapshotListener alFallar(e)
            recibidas.clear()
            r?.documents?.forEach { recibidas[it.id] = Operacion.desde(it) }
            avisar()
        }
        return listOf(a, b)
    }

    // CAMBIAR EL ESTADO de una solicitud.
    fun cambiarEstado(op: Operacion, nuevoEstado: String, soyDueno: Boolean): Task<Void> {
        // 1) Guardamos el nuevo estado.
        val tarea = operaciones.document(op.id).update("estado", nuevoEstado)

        // 2) Si lo hace el DUEÑO, además actualizamos el juego en el catálogo:
        if (soyDueno) {
            when {
                // - al ACEPTAR: el juego deja de estar disponible y queda reservado para quien lo pidió;
                nuevoEstado == "aceptada" ->
                    JuegosRepository.cambiarDisponible(op.juegoId, false, op.solicitanteId)

                // - al DEVOLVERSE, o al CANCELAR una que ya estaba aceptada: vuelve a estar disponible.
                nuevoEstado == "devuelta" ||
                        (nuevoEstado == "cancelada" && op.estado == "aceptada") ->
                    JuegosRepository.cambiarDisponible(op.juegoId, true, null)
            }
        }
        return tarea
    }
}
