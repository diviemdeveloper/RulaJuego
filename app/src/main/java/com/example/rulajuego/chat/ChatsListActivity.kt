package com.example.rulajuego.chat

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.Sesion
import com.example.rulajuego.databinding.ActivityChatsListBinding
import com.example.rulajuego.databinding.ItemChatBinding
import com.google.firebase.firestore.ListenerRegistration

// Esta es la pantalla donde aparecen todos los chats que tiene abiertos el usuario
class ChatsListActivity : AppCompatActivity() {

    // Esto sirve para acceder a los elementos de la pantalla
    private lateinit var binding: ActivityChatsListBinding

    // Aqui abrimos la conversacion cuando pulsamos sobre un chat
    private val adapter = ChatsAdapter { chat ->
        startActivity(Intent(this, ChatActivity::class.java).putExtra(ChatActivity.EXTRA_CHAT_ID, chat.id))
    }

    // Esto sirve para escuchar los cambios de Firebase
    private var escucha: ListenerRegistration? = null

    // Esto se ejecuta cuando se crea la pantalla
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityChatsListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Esto es para volver a la pantalla anterior
        binding.toolbar.setNavigationOnClickListener { finish() }

        // Aqui configuramos la lista donde van a aparecer los chats
        binding.rvChats.layoutManager = LinearLayoutManager(this)
        binding.rvChats.adapter = adapter

        // Este boton sirve para volver al catalogo
        binding.btnGoCatalog.setOnClickListener { finish() }
    }

    // Esto se ejecuta cuando la pantalla empieza a verse
    override fun onStart() {
        super.onStart()
        val uid = Sesion.uid()

        // Aqui comprobamos si el usuario ha iniciado sesion
        if (uid == null || !Sesion.estaLogueado(this)) {
            mostrar(emptyList())
            Toast.makeText(this, "Inicia sesión para ver tus chats", Toast.LENGTH_SHORT).show()
            return
        }

        // Si tiene sesion cargamos sus chats y mostramos un aviso si hay algun error
        adapter.miUid = uid
        escucha = ChatRepository.escucharMisChats(uid, ::mostrar) { e ->
            Toast.makeText(this, "No se pudieron cargar los chats: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // Esto sirve para dejar de escuchar los cambios cuando salimos de la pantalla
    override fun onStop() {
        super.onStop()
        escucha?.remove()
        escucha = null
    }

    // Esta funcion se encarga de mostrar los chats del usuario
    private fun mostrar(chats: List<Chat>) {

        // Aqui mostramos la cantidad de chats que tiene abiertos
        binding.tvCount.text = if (chats.size == 1) "1 chat" else "${chats.size} chats"

        // Si no tiene ningun chat mostramos un aviso en vez de la lista
        binding.emptyState.visibility = if (chats.isEmpty()) View.VISIBLE else View.GONE
        binding.rvChats.visibility = if (chats.isEmpty()) View.GONE else View.VISIBLE

        // Esto sirve para actualizar la lista de conversaciones
        adapter.chats = chats
        adapter.notifyDataSetChanged()
    }

    // Este es el adaptador que se encarga de mostrar cada chat en la lista
    class ChatsAdapter(private val alPulsar: (Chat) -> Unit) : RecyclerView.Adapter<ChatsAdapter.ChatViewHolder>() {

        // Aqui guardamos los chats y el id de nuestro usuario
        var chats: List<Chat> = emptyList()
        var miUid: String? = null

        // Esto sirve para acceder a los elementos del diseño de cada chat
        class ChatViewHolder(val b: ItemChatBinding) : RecyclerView.ViewHolder(b.root)

        // Aqui creamos el diseño de cada fila de la lista
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder =
            ChatViewHolder(ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        // Esto sirve para rellenar cada fila con los datos de la conversacion
        override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
            val chat = chats[position]

            // Aqui mostramos el nombre de la otra persona
            holder.b.tvOwner.text = chat.otroNombre(miUid)

            // Esto muestra el nombre del juego y la consola si tiene
            holder.b.tvGame.text = if (chat.juegoConsola.isEmpty()) chat.juegoTitulo
            else "${chat.juegoTitulo} (${chat.juegoConsola})"

            // Si todavia no hay mensajes mostramos Sin mensajes
            if (chat.ultimoMensaje.isEmpty()) {
                holder.b.tvTime.text = ""
                holder.b.tvLast.text = "Sin mensajes"

                // Si hay mensajes mostramos el ultimo y la hora a la que se envio
            } else {
                holder.b.tvTime.text = formatearHora(chat.fechaUltimoMensaje)
                holder.b.tvLast.text = if (chat.ultimoRemitenteId == miUid) "Tú: ${chat.ultimoMensaje}" else chat.ultimoMensaje
            }

            // Aqui mostramos la etiqueta de reservado si el juego esta reservado
            holder.b.tvReserved.visibility = if (chat.reservado) View.VISIBLE else View.GONE

            // Esto sirve para abrir la conversacion cuando pulsamos sobre ella
            holder.b.root.setOnClickListener { alPulsar(chat) }
        }

        // Esto devuelve la cantidad de chats que hay en la lista
        override fun getItemCount(): Int = chats.size
    }
}