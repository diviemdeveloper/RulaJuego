package com.example.rulajuego.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R

// Burbujas de la conversación: mías a la derecha, de la otra persona a la izquierda, avisos en el centro
class ChatMessageAdapter(private val miUid: String?) : RecyclerView.Adapter<ChatMessageAdapter.MensajeViewHolder>() {

    var lista: List<Mensaje> = emptyList()

    class MensajeViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMessage: TextView = view.findViewById(R.id.tvMessage)
        val tvTime: TextView? = view.findViewById(R.id.tvTime)
    }

    override fun getItemViewType(position: Int): Int = lista[position].vista(miUid)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MensajeViewHolder {
        val layout = when (viewType) {
            YO -> R.layout.item_message_me
            OTRO -> R.layout.item_message_owner
            else -> R.layout.item_message_system
        }
        val view = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        return MensajeViewHolder(view)
    }

    override fun onBindViewHolder(holder: MensajeViewHolder, position: Int) {
        val mensaje = lista[position]
        holder.tvMessage.text = mensaje.texto
        holder.tvTime?.text = mensaje.hora
    }

    override fun getItemCount(): Int = lista.size
}
