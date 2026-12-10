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

// Mis conversaciones (como dueño o como interesado), actualizadas en tiempo real
class ChatsListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatsListBinding
    private val adapter = ChatsAdapter { chat ->
        startActivity(Intent(this, ChatActivity::class.java).putExtra(ChatActivity.EXTRA_CHAT_ID, chat.id))
    }
    private var escucha: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatsListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.rvChats.layoutManager = LinearLayoutManager(this)
        binding.rvChats.adapter = adapter
        binding.btnGoCatalog.setOnClickListener { finish() }
    }

    override fun onStart() {
        super.onStart()
        val uid = Sesion.uid()
        if (uid == null || !Sesion.estaLogueado(this)) {
            // sin sesión no hay chats: se muestra el aviso y se ofrece entrar
            mostrar(emptyList())
            Toast.makeText(this, "Inicia sesión para ver tus chats", Toast.LENGTH_SHORT).show()
            return
        }
        adapter.miUid = uid
        escucha = ChatRepository.escucharMisChats(uid, ::mostrar) { e ->
            Toast.makeText(this, "No se pudieron cargar los chats: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onStop() {
        super.onStop()
        escucha?.remove()
        escucha = null
    }

    private fun mostrar(chats: List<Chat>) {
        binding.tvCount.text = if (chats.size == 1) "1 chat" else "${chats.size} chats"
        binding.emptyState.visibility = if (chats.isEmpty()) View.VISIBLE else View.GONE
        binding.rvChats.visibility = if (chats.isEmpty()) View.GONE else View.VISIBLE
        adapter.chats = chats
        adapter.notifyDataSetChanged()
    }

    class ChatsAdapter(private val alPulsar: (Chat) -> Unit) : RecyclerView.Adapter<ChatsAdapter.ChatViewHolder>() {

        var chats: List<Chat> = emptyList()
        var miUid: String? = null

        class ChatViewHolder(val b: ItemChatBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder =
            ChatViewHolder(ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
            val chat = chats[position]
            holder.b.tvOwner.text = chat.otroNombre(miUid)
            holder.b.tvGame.text = if (chat.juegoConsola.isEmpty()) chat.juegoTitulo
                else "${chat.juegoTitulo} (${chat.juegoConsola})"
            if (chat.ultimoMensaje.isEmpty()) {
                holder.b.tvTime.text = ""
                holder.b.tvLast.text = "Sin mensajes"
            } else {
                holder.b.tvTime.text = formatearHora(chat.fechaUltimoMensaje)
                holder.b.tvLast.text = if (chat.ultimoRemitenteId == miUid) "Tú: ${chat.ultimoMensaje}" else chat.ultimoMensaje
            }
            holder.b.tvReserved.visibility = if (chat.reservado) View.VISIBLE else View.GONE
            holder.b.root.setOnClickListener { alPulsar(chat) }
        }

        override fun getItemCount(): Int = chats.size
    }
}
