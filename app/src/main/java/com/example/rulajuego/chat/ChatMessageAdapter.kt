// ==========================================================================
// ARCHIVO: chat/ChatMessageAdapter.kt
// QUÉ ES: el ADAPTADOR que pinta los mensajes de una conversación.
// Es especial porque usa TRES DISEÑOS DISTINTOS de fila:
//   - item_message_me.xml     -> mis mensajes (derecha, turquesa)
//   - item_message_owner.xml  -> los de la otra persona (izquierda, oscuro)
//   - item_message_system.xml -> avisos automáticos (centro, dorado)
// ==========================================================================
package com.example.rulajuego.chat

// IMPORTS: vistas y listas.
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R

// Recibe mi uid para saber qué mensajes son míos.
class ChatMessageAdapter(private val miUid: String?) : RecyclerView.Adapter<ChatMessageAdapter.MensajeViewHolder>() {
    // La lista de mensajes (la rellena ChatActivity).
    var lista: List<Mensaje> = emptyList()

    // Las vistas de una fila: el texto del mensaje y la hora.
    // "TextView?" en la hora porque el diseño de sistema no tiene hora (puede ser null).
    class MensajeViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMessage: TextView = view.findViewById(R.id.tvMessage)
        val tvTime: TextView? = view.findViewById(R.id.tvTime)
    }

    // ¿Qué tipo de fila es cada mensaje? (YO, OTRO o SISTEMA, ver Mensaje.kt)
    override fun getItemViewType(position: Int): Int = lista[position].vista(miUid)

    // Crear una fila: elegimos el diseño según el tipo y lo inflamos.
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MensajeViewHolder {
        val layout = when (viewType) {
            YO -> R.layout.item_message_me
            OTRO -> R.layout.item_message_owner
            else -> R.layout.item_message_system
        }
        val view = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        return MensajeViewHolder(view)
    }

    // Rellenar una fila: el texto y la hora ("?." = solo si existe la vista de la hora).
    override fun onBindViewHolder(holder: MensajeViewHolder, position: Int) {
        val mensaje = lista[position]
        holder.tvMessage.text = mensaje.texto
        holder.tvTime?.text = mensaje.hora
    }

    // Cuántos mensajes hay.
    override fun getItemCount(): Int = lista.size
}
