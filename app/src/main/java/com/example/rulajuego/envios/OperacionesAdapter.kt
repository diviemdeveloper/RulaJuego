package com.example.rulajuego.envios

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R

// Adaptador que pinta las tarjetas de solicitudes de envío y gestiona sus botones de acción
class OperacionesAdapter(
    private val miUid: String,
    private val alCambiarEstado: (Operacion, String) -> Unit
) : RecyclerView.Adapter<OperacionesAdapter.Tarjeta>() {
    // Almacena el listado de operaciones de envío que se muestran en pantalla
    var operaciones: List<Operacion> = emptyList()

    // Contiene las referencias a las vistas internas de cada tarjeta de envío
    class Tarjeta(v: View) : RecyclerView.ViewHolder(v) {
        val tvTipo: TextView = v.findViewById(R.id.tvTipoEnvio)
        val tvEstado: TextView = v.findViewById(R.id.tvEstadoEnvio)
        val tvTitulo: TextView = v.findViewById(R.id.tvTituloEnvio)
        val tvPersona: TextView = v.findViewById(R.id.tvPersonaEnvio)
        val tvDetalle: TextView = v.findViewById(R.id.tvDetalleEnvio)
        val tvDireccion: TextView = v.findViewById(R.id.tvDireccionEnvio)
        val tvTotal: TextView = v.findViewById(R.id.tvTotalEnvio)
        val btnPrincipal: TextView = v.findViewById(R.id.btnAccionPrincipal)
        val btnSecundario: TextView = v.findViewById(R.id.btnAccionSecundaria)
    }

    // Crea una nueva tarjeta inflando su diseño XML correspondiente
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Tarjeta(LayoutInflater.from(parent.context).inflate(R.layout.item_envio, parent, false))

    // Devuelve el número total de solicitudes en la lista
    override fun getItemCount() = operaciones.size

    // Rellena los datos visuales y configura los botones de acción de una tarjeta concreta
    override fun onBindViewHolder(t: Tarjeta, position: Int) {
        val op = operaciones[position]
        val contexto = t.itemView.context

        // Obtiene un recurso de color usando el contexto de la vista
        fun color(id: Int) = ContextCompat.getColor(contexto, id)

        // Comprueba si el usuario actual es el propietario del juego solicitado
        val soyDueno = op.duenoId == miUid

        // Asigna el texto y los colores de la etiqueta según la modalidad de operación
        t.tvTipo.text = op.tipoTexto
        when (op.tipo) {
            // Aplica fondo naranja y texto claro para intercambios
            "intercambio" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_naranja)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
            }

            // Aplica fondo turquesa oscuro y texto dorado para préstamos
            "prestamo" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_dorado))
            }

            // Aplica fondo turquesa oscuro y texto claro para alquileres
            else -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
            }
        }

        // Muestra el estado de la solicitud con su color identificativo correspondiente
        t.tvEstado.text = op.estadoTexto
        t.tvEstado.setTextColor(color(when (op.estado) {
            "pendiente" -> R.color.rula_dorado
            "aceptada", "enviada" -> R.color.rula_turquesa
            "cancelada" -> R.color.rula_naranja
            else -> R.color.rula_gris_mando
        }))

        // Asigna el título del juego y la relación con la otra persona implicada
        t.tvTitulo.text = op.juegoTitulo
        t.tvPersona.text = if (soyDueno) "Te lo pide ${op.solicitanteNombre}" else "Lo pides a ${op.duenoNombre}"

        // Construye la línea de detalles logísticos uniendo empresa, fecha, duración y seguro
        val partes = mutableListOf(op.empresaEnvio, "recogida ${op.fechaRecogida}")
        if (op.seDevuelve) partes += if (op.dias == 1) "1 día" else "${op.dias} días"
        partes += if (op.seguro) "con seguro" else "sin seguro"
        t.tvDetalle.text = partes.joinToString(" · ")

        // Muestra la dirección de entrega y el importe total de la operación
        t.tvDireccion.text = "Entrega en: ${op.direccionEntrega}"
        t.tvTotal.text = "Total: ${op.totalTexto}"

        // Determina el texto y el estado destino del botón principal según el rol y estado actual
        val principal: Pair<String, String>? = when {
            soyDueno && op.estado == "pendiente" -> "Aceptar" to "aceptada"
            soyDueno && op.estado == "aceptada" -> "Marcar enviado" to "enviada"
            soyDueno && op.estado == "enviada" && op.seDevuelve -> "Marcar devuelto" to "devuelta"
            else -> null
        }

        // Determina el texto y el estado destino del botón secundario mientras la solicitud está pendiente
        val secundaria: Pair<String, String>? = when {
            soyDueno && op.estado == "pendiente" -> "Rechazar" to "cancelada"
            !soyDueno && op.estado == "pendiente" -> "Cancelar" to "cancelada"
            else -> null
        }

        // Aplica la configuración visual y los eventos de clic a ambos botones
        ponerBoton(t.btnPrincipal, principal, op)
        ponerBoton(t.btnSecundario, secundaria, op)
    }

    // Muestra u oculta un botón de acción y vincula su evento de cambio de estado
    private fun ponerBoton(boton: TextView, accion: Pair<String, String>?, op: Operacion) {
        // Oculta el botón y limpia su evento si no hay acción disponible
        if (accion == null) {
            boton.visibility = View.GONE
            boton.setOnClickListener(null)

            // Muestra el botón con su etiqueta y dispara el cambio de estado al pulsarlo
        } else {
            boton.visibility = View.VISIBLE
            boton.text = accion.first
            boton.setOnClickListener { alCambiarEstado(op, accion.second) }
        }
    }
}