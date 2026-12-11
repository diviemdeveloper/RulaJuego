package com.example.rulajuego.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R

// Este es el adaptador que se encarga de mostrar los mensajes del chat
// Hay tres diseños dependiendo de quien envie el mensaje
class ChatMessageAdapter(private val miUid: String?) : RecyclerView.Adapter<ChatMessageAdapter.MensajeViewHolder>() {

    // Aqui guardamos la lista de mensajes que recibimos desde ChatActivity
    var lista: List<Mensaje> = emptyList()

    // Esto sirve para acceder al texto del mensaje y a la hora
    // La hora puede ser null porque los mensajes del sistema no tienen hora
    class MensajeViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMessage: TextView = view.findViewById(R.id.tvMessage)
        val tvTime: TextView? = view.findViewById(R.id.tvTime)
    }

    // Aqui comprobamos si el mensaje es nuestro, de otra persona o del sistema
    override fun getItemViewType(position: Int): Int = lista[position].vista(miUid)

    // Esto sirve para elegir el diseño dependiendo de quien manda el mensaje
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MensajeViewHolder {
        val layout = when (viewType) {
            YO -> R.layout.item_message_me
            OTRO -> R.layout.item_message_owner
            else -> R.layout.item_message_system
        }
        val view = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        return MensajeViewHolder(view)
    }

    // Aqui ponemos el texto del mensaje y la hora si la tiene
    override fun onBindViewHolder(holder: MensajeViewHolder, position: Int) {
        val mensaje = lista[position]
        holder.tvMessage.text = mensaje.texto
        holder.tvTime?.text = mensaje.hora
    }

    // Esto nos devuelve la cantidad de mensajes que hay en el chat
    override fun getItemCount(): Int = lista.size
}