package com.example.rulajuego.chat

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.databinding.ActivityChatsListBinding
import com.example.rulajuego.databinding.ItemChatBinding

class ChatsListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatsListBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatsListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.rvChats.layoutManager = LinearLayoutManager(this)
        binding.btnGoCatalog.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        val chats = ChatRepository.chatsAbiertos()

        if (chats.size == 1) {
            binding.tvCount.text = "1 chat"
        } else {
            binding.tvCount.text = chats.size.toString() + " chats"
        }

        if (chats.isEmpty()) {
            binding.emptyState.visibility = View.VISIBLE
            binding.rvChats.visibility = View.GONE
        } else {
            binding.emptyState.visibility = View.GONE
            binding.rvChats.visibility = View.VISIBLE
        }

        binding.rvChats.adapter = ChatsAdapter(chats) { juego ->
            val intent = Intent(this, ChatActivity::class.java)
            intent.putExtra(ChatActivity.EXTRA_GAME_ID, juego.id)
            startActivity(intent)
        }
    }

    class ChatsAdapter(
        private val chats: List<Pair<ChatJuego, Mensaje?>>,
        private val onClick: (ChatJuego) -> Unit
    ) : RecyclerView.Adapter<ChatsAdapter.ChatViewHolder>() {

        class ChatViewHolder(val b: ItemChatBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
            val b = ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ChatViewHolder(b)
        }

        override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
            val juego = chats[position].first
            val ultimo = chats[position].second

            holder.b.tvOwner.text = juego.propietario
            holder.b.tvGame.text = juego.titulo + " (" + juego.plataforma + ")"

            if (ultimo != null) {
                holder.b.tvTime.text = ultimo.hora
                if (ultimo.remitente == YO) {
                    holder.b.tvLast.text = "Tu: " + ultimo.texto
                } else {
                    holder.b.tvLast.text = ultimo.texto
                }
            } else {
                holder.b.tvTime.text = ""
                holder.b.tvLast.text = "Sin mensajes"
            }

            if (juego.reservadoPor != null) {
                holder.b.tvReserved.visibility = View.VISIBLE
            } else {
                holder.b.tvReserved.visibility = View.GONE
            }

            holder.b.root.setOnClickListener { onClick(juego) }
        }

        override fun getItemCount(): Int {
            return chats.size
        }
    }
}
