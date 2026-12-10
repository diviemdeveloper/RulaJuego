package com.example.rulajuego.envios

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R

// Tarjetas de la pantalla Envíos. Los botones cambian según quién soy y el estado:
//  dueño:       pendiente -> Aceptar / Rechazar · aceptada -> Marcar enviado · enviada -> Marcar devuelto
//  solicitante: pendiente -> Cancelar
class OperacionesAdapter(
    private val miUid: String,
    private val alCambiarEstado: (Operacion, String) -> Unit
) : RecyclerView.Adapter<OperacionesAdapter.Tarjeta>() {

    var operaciones: List<Operacion> = emptyList()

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

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Tarjeta(LayoutInflater.from(parent.context).inflate(R.layout.item_envio, parent, false))

    override fun getItemCount() = operaciones.size

    override fun onBindViewHolder(t: Tarjeta, position: Int) {
        val op = operaciones[position]
        val contexto = t.itemView.context
        fun color(id: Int) = ContextCompat.getColor(contexto, id)
        val soyDueno = op.duenoId == miUid

        // Etiqueta del tipo con los colores del catálogo
        t.tvTipo.text = op.tipoTexto
        when (op.tipo) {
            "intercambio" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_naranja)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
            }
            "prestamo" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_dorado))
            }
            else -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
            }
        }

        t.tvEstado.text = op.estadoTexto
        t.tvEstado.setTextColor(color(when (op.estado) {
            "pendiente" -> R.color.rula_dorado
            "aceptada", "enviada" -> R.color.rula_turquesa
            "cancelada" -> R.color.rula_naranja
            else -> R.color.rula_gris_mando
        }))

        t.tvTitulo.text = op.juegoTitulo
        t.tvPersona.text = if (soyDueno) "Te lo pide ${op.solicitanteNombre}" else "Lo pides a ${op.duenoNombre}"

        val partes = mutableListOf(op.empresaEnvio, "recogida ${op.fechaRecogida}")
        if (op.seDevuelve) partes += if (op.dias == 1) "1 día" else "${op.dias} días"
        partes += if (op.seguro) "con seguro" else "sin seguro"
        t.tvDetalle.text = partes.joinToString(" · ")
        t.tvDireccion.text = "Entrega en: ${op.direccionEntrega}"
        t.tvTotal.text = "Total: ${op.totalTexto}"

        // Acciones posibles
        val principal: Pair<String, String>? = when {
            soyDueno && op.estado == "pendiente" -> "Aceptar" to "aceptada"
            soyDueno && op.estado == "aceptada" -> "Marcar enviado" to "enviada"
            soyDueno && op.estado == "enviada" && op.seDevuelve -> "Marcar devuelto" to "devuelta"
            else -> null
        }
        val secundaria: Pair<String, String>? = when {
            soyDueno && op.estado == "pendiente" -> "Rechazar" to "cancelada"
            !soyDueno && op.estado == "pendiente" -> "Cancelar" to "cancelada"
            else -> null
        }
        ponerBoton(t.btnPrincipal, principal, op)
        ponerBoton(t.btnSecundario, secundaria, op)
    }

    private fun ponerBoton(boton: TextView, accion: Pair<String, String>?, op: Operacion) {
        if (accion == null) {
            boton.visibility = View.GONE
            boton.setOnClickListener(null)
        } else {
            boton.visibility = View.VISIBLE
            boton.text = accion.first
            boton.setOnClickListener { alCambiarEstado(op, accion.second) }
        }
    }
}
