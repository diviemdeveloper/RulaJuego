// ==========================================================================
// ARCHIVO: chat/ChatsListActivity.kt
// QUÉ ES: la pantalla "Chats Abiertos": la lista de MIS CONVERSACIONES,
// actualizada en tiempo real. Al tocar una, se abre la conversación.
// SU DISEÑO ESTÁ EN: res/layout/activity_chats_list.xml (y cada fila en item_chat.xml)
// USA "VIEW BINDING": en vez de findViewById, Android genera una clase
// (ActivityChatsListBinding) con una propiedad por cada id: binding.rvChats...
// ==========================================================================
package com.example.rulajuego.chat

// IMPORTS: vistas, listas, las clases de binding generadas y Firestore.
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

// Esta clase es una pantalla.
class ChatsListActivity : AppCompatActivity() {
    // binding = acceso directo a todas las vistas del diseño.
    private lateinit var binding: ActivityChatsListBinding

    // El adaptador de la lista: al tocar un chat, abre ChatActivity con su id.
    private val adapter = ChatsAdapter { chat ->
        startActivity(Intent(this, ChatActivity::class.java).putExtra(ChatActivity.EXTRA_CHAT_ID, chat.id))
    }

    // El "mando" de la escucha de Firestore.
    private var escucha: ListenerRegistration? = null

    // onCreate = una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // "Inflamos" el diseño con binding y lo ponemos en pantalla.
        binding = ActivityChatsListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Flecha de volver de la barra de arriba: cierra la pantalla.
        binding.toolbar.setNavigationOnClickListener { finish() }

        // La lista: una fila debajo de otra, con nuestro adaptador.
        binding.rvChats.layoutManager = LinearLayoutManager(this)
        binding.rvChats.adapter = adapter

        // "Ir al catálogo" (sale cuando no hay chats): vuelve atrás.
        binding.btnGoCatalog.setOnClickListener { finish() }
    }

    // onStart = la pantalla empieza a verse.
    override fun onStart() {
        super.onStart()
        val uid = Sesion.uid()

        // Sin sesión no hay chats: mostramos la lista vacía y avisamos.
        if (uid == null || !Sesion.estaLogueado(this)) {
            mostrar(emptyList())
            Toast.makeText(this, "Inicia sesión para ver tus chats", Toast.LENGTH_SHORT).show()
            return
        }

        // Con sesión: le decimos al adaptador quién soy y escuchamos mis chats.
        // "::mostrar" = la función mostrar (se llamará con cada lista nueva).
        adapter.miUid = uid
        escucha = ChatRepository.escucharMisChats(uid, ::mostrar) { e ->
            Toast.makeText(this, "No se pudieron cargar los chats: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // onStop = deja de verse: dejamos de escuchar.
    override fun onStop() {
        super.onStop()
        escucha?.remove()
        escucha = null
    }

    // Pinta la lista:
    private fun mostrar(chats: List<Chat>) {
        // el contador ("1 chat" / "3 chats"),
        binding.tvCount.text = if (chats.size == 1) "1 chat" else "${chats.size} chats"

        // la tarjeta de "No tienes chats abiertos" (solo si no hay ninguno) o la lista,
        binding.emptyState.visibility = if (chats.isEmpty()) View.VISIBLE else View.GONE
        binding.rvChats.visibility = if (chats.isEmpty()) View.GONE else View.VISIBLE

        // y los chats en el adaptador, que repinta todo.
        adapter.chats = chats
        adapter.notifyDataSetChanged()
    }

    // ADAPTADOR DE LA LISTA DE CHATS (clase dentro de la pantalla).
    class ChatsAdapter(private val alPulsar: (Chat) -> Unit) : RecyclerView.Adapter<ChatsAdapter.ChatViewHolder>() {
        // La lista de chats y mi uid (para saber quién es "la otra persona").
        var chats: List<Chat> = emptyList()
        var miUid: String? = null

        // Cada fila guarda su "binding" (acceso a las vistas de item_chat.xml).
        class ChatViewHolder(val b: ItemChatBinding) : RecyclerView.ViewHolder(b.root)

        // Crear una fila nueva inflando item_chat.xml.
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder =
            ChatViewHolder(ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        // Rellenar una fila con su chat:
        override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
            val chat = chats[position]

            // nombre de la otra persona;
            holder.b.tvOwner.text = chat.otroNombre(miUid)

            // el juego, con la consola entre paréntesis si la hay (el chat de moderación no tiene);
            holder.b.tvGame.text = if (chat.juegoConsola.isEmpty()) chat.juegoTitulo
                else "${chat.juegoTitulo} (${chat.juegoConsola})"

            // si no hay mensajes: "Sin mensajes" y sin hora;
            if (chat.ultimoMensaje.isEmpty()) {
                holder.b.tvTime.text = ""
                holder.b.tvLast.text = "Sin mensajes"

            // si los hay: la hora y el último mensaje ("Tú: ..." si lo envié yo);
            } else {
                holder.b.tvTime.text = formatearHora(chat.fechaUltimoMensaje)
                holder.b.tvLast.text = if (chat.ultimoRemitenteId == miUid) "Tú: ${chat.ultimoMensaje}" else chat.ultimoMensaje
            }

            // la etiqueta "Reservado" si el juego está reservado;
            holder.b.tvReserved.visibility = if (chat.reservado) View.VISIBLE else View.GONE

            // y al tocar la fila, abrimos el chat.
            holder.b.root.setOnClickListener { alPulsar(chat) }
        }

        // Cuántas filas hay.
        override fun getItemCount(): Int = chats.size
    }
}
