// ==========================================================================
// ARCHIVO: envios/OperacionesAdapter.kt
// QUÉ ES: el ADAPTADOR de la lista de la pantalla Envíos. Pinta cada solicitud
// con el diseño res/layout/item_envio.xml y decide QUÉ BOTONES salen:
//   quién soy     estado      botón principal      botón secundario
//   dueño         pendiente   Aceptar              Rechazar
//   dueño         aceptada    Marcar enviado       -
//   dueño         enviada     Marcar devuelto (*)  -
//   solicitante   pendiente   -                    Cancelar
//   (*) solo en alquiler y préstamo, que se devuelven.
// ==========================================================================
package com.example.rulajuego.envios

// IMPORTS: vistas, colores y listas.
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R

// Recibe:
// - miUid: mi uid, para saber si en cada solicitud soy el dueño o quien la pide
// - alCambiarEstado: función que se llama al pulsar un botón (con la solicitud y el nuevo estado)
class OperacionesAdapter(
    private val miUid: String,
    private val alCambiarEstado: (Operacion, String) -> Unit
) : RecyclerView.Adapter<OperacionesAdapter.Tarjeta>() {
    // La lista de solicitudes (la rellena EnviosActivity).
    var operaciones: List<Operacion> = emptyList()

    // Las vistas de una tarjeta (item_envio.xml), buscadas una sola vez.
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

    // Crear una tarjeta nueva inflando item_envio.xml.
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Tarjeta(LayoutInflater.from(parent.context).inflate(R.layout.item_envio, parent, false))

    // Cuántas tarjetas hay.
    override fun getItemCount() = operaciones.size

    // Rellenar una tarjeta con su solicitud:
    override fun onBindViewHolder(t: Tarjeta, position: Int) {
        val op = operaciones[position]
        val contexto = t.itemView.context

        // Función de ayuda para leer colores.
        fun color(id: Int) = ContextCompat.getColor(contexto, id)

        // ¿Soy el dueño del juego en esta solicitud?
        val soyDueno = op.duenoId == miUid

        // ETIQUETA DEL TIPO, con los colores del catálogo:
        t.tvTipo.text = op.tipoTexto
        when (op.tipo) {
            // intercambio: fondo naranja;
            "intercambio" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_naranja)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
            }

            // préstamo: turquesa oscuro con letra dorada;
            "prestamo" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_dorado))
            }

            // alquiler: turquesa oscuro con letra clara.
            else -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
            }
        }

        // ESTADO con su color: pendiente dorado; aceptada/enviada turquesa; cancelada naranja; devuelta gris.
        t.tvEstado.text = op.estadoTexto
        t.tvEstado.setTextColor(color(when (op.estado) {
            "pendiente" -> R.color.rula_dorado
            "aceptada", "enviada" -> R.color.rula_turquesa
            "cancelada" -> R.color.rula_naranja
            else -> R.color.rula_gris_mando
        }))

        // Título del juego y quién es la otra persona ("Te lo pide..." o "Lo pides a...").
        t.tvTitulo.text = op.juegoTitulo
        t.tvPersona.text = if (soyDueno) "Te lo pide ${op.solicitanteNombre}" else "Lo pides a ${op.duenoNombre}"

        // DETALLE: juntamos los trozos de texto con " · ":
        // empresa · recogida dd/MM/aaaa · N días (si se devuelve) · con/sin seguro.
        val partes = mutableListOf(op.empresaEnvio, "recogida ${op.fechaRecogida}")
        if (op.seDevuelve) partes += if (op.dias == 1) "1 día" else "${op.dias} días"
        partes += if (op.seguro) "con seguro" else "sin seguro"
        t.tvDetalle.text = partes.joinToString(" · ")

        // Dirección de entrega y total.
        t.tvDireccion.text = "Entrega en: ${op.direccionEntrega}"
        t.tvTotal.text = "Total: ${op.totalTexto}"

        // BOTÓN PRINCIPAL: un par (texto del botón, estado al que pasa), o null si no hay botón.
        // "Pair" = dos valores juntos; "to" crea el par.
        val principal: Pair<String, String>? = when {
            soyDueno && op.estado == "pendiente" -> "Aceptar" to "aceptada"
            soyDueno && op.estado == "aceptada" -> "Marcar enviado" to "enviada"
            soyDueno && op.estado == "enviada" && op.seDevuelve -> "Marcar devuelto" to "devuelta"
            else -> null
        }

        // BOTÓN SECUNDARIO: rechazar (dueño) o cancelar (solicitante) mientras está pendiente.
        val secundaria: Pair<String, String>? = when {
            soyDueno && op.estado == "pendiente" -> "Rechazar" to "cancelada"
            !soyDueno && op.estado == "pendiente" -> "Cancelar" to "cancelada"
            else -> null
        }

        // Configuramos los dos botones.
        ponerBoton(t.btnPrincipal, principal, op)
        ponerBoton(t.btnSecundario, secundaria, op)
    }

    // Configura un botón:
    private fun ponerBoton(boton: TextView, accion: Pair<String, String>?, op: Operacion) {
        // sin acción: se oculta y se le quita el clic;
        if (accion == null) {
            boton.visibility = View.GONE
            boton.setOnClickListener(null)

        // con acción: se muestra, se le pone el texto (first) y al pulsarlo se pide el cambio al estado (second).
        } else {
            boton.visibility = View.VISIBLE
            boton.text = accion.first
            boton.setOnClickListener { alCambiarEstado(op, accion.second) }
        }
    }
}
