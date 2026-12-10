package com.example.rulajuego.chat

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.rulajuego.R
import com.example.rulajuego.Sesion
import com.example.rulajuego.catalogo.JuegosRepository
import com.example.rulajuego.databinding.ActivityChatBinding
import com.example.rulajuego.seguridad.Bloqueos
import com.example.rulajuego.seguridad.OpcionesUsuario
import com.example.rulajuego.seguridad.OrigenReporte
import com.google.firebase.firestore.ListenerRegistration

// Conversación entre el dueño de un juego y un interesado, guardada en Firestore
class ChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatBinding
    private lateinit var adapter: ChatMessageAdapter
    private var chatId = ""
    private var chat: Chat? = null
    private var reservadoPor: String? = null
    private val escuchas = mutableListOf<ListenerRegistration>()
    private var escuchaJuego: ListenerRegistration? = null

    private val miUid: String? get() = Sesion.uid()
    private val miNombre: String get() = Sesion.nombreUsuario(this).ifEmpty { "Invitado" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        chatId = intent.getStringExtra(EXTRA_CHAT_ID) ?: ""
        if (chatId.isEmpty() || miUid == null) {
            finish()
            return
        }

        adapter = ChatMessageAdapter(miUid)
        binding.toolbar.setNavigationOnClickListener { finish() }
        // menú ⋮ con las opciones sobre la otra persona: bloquear o reportar
        binding.toolbar.menu.add("Bloquear o reportar")
        binding.toolbar.overflowIcon?.setTint(ContextCompat.getColor(this, R.color.rj_text))
        binding.toolbar.setOnMenuItemClickListener {
            val c = chat
            if (c != null) {
                val origen = OrigenReporte(juegoId = c.juegoId, juegoTitulo = c.juegoTitulo, chatId = c.id)
                OpcionesUsuario.mostrar(this, c.otroId(miUid), c.otroNombre(miUid), origen) { finish() }
            }
            true
        }
        binding.rvMessages.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        binding.rvMessages.adapter = adapter

        binding.btnReserve.setOnClickListener { pulsarReservar() }
        binding.btnSend.setOnClickListener { enviar(binding.etMessage.text.toString()) }
        binding.chipDisponible.setOnClickListener { enviar("¿Sigue disponible para envío esta semana?") }
        binding.chipReserva.setOnClickListener { enviar("¿Me lo puedes dejar reservado 24 h?") }
        binding.chipDisco.setOnClickListener { enviar("¿El disco y la caja están sin arañazos?") }
    }

    override fun onStart() {
        super.onStart()
        if (chatId.isEmpty()) return
        escuchas += ChatRepository.escucharChat(chatId, ::mostrarChat, ::avisarError)
        escuchas += ChatRepository.escucharMensajes(chatId, { mensajes ->
            adapter.lista = mensajes
            adapter.notifyDataSetChanged()
            if (mensajes.isNotEmpty()) binding.rvMessages.scrollToPosition(mensajes.size - 1)
        }, ::avisarError)
    }

    override fun onStop() {
        super.onStop()
        escuchas.forEach { it.remove() }
        escuchas.clear()
        escuchaJuego?.remove()
        escuchaJuego = null
    }

    // Cabecera con la otra persona y el juego
    private fun mostrarChat(nuevo: Chat) {
        val primeraVez = chat == null
        chat = nuevo
        if (nuevo.esModeracion) return mostrarModeracion(nuevo)
        binding.toolbar.title = nuevo.otroNombre(miUid)
        binding.toolbar.subtitle = if (nuevo.soyDueno(miUid)) "Interesado en tu juego" else "Dueño del juego"
        binding.tvGameTitle.text = nuevo.juegoTitulo
        binding.tvGameModality.text = "${nuevo.juegoConsola} - ${nuevo.juegoTipo}"
        // el estado de la reserva se lee del propio juego
        if (primeraVez) {
            escuchaJuego = JuegosRepository.escucharJuego(nuevo.juegoId) { _, reservado ->
                reservadoPor = reservado
                pintarReserva()
            }
        }
        pintarReserva()
    }

    // Chat de avisos del equipo de RulaJuego: solo lectura, sin juego ni reservas
    private fun mostrarModeracion(c: Chat) {
        binding.toolbar.title = c.duenoNombre
        binding.toolbar.subtitle = "Avisos de moderación"
        binding.toolbar.menu.clear()
        binding.tvGameTitle.text = "Mensajes del equipo de RulaJuego"
        binding.tvGameModality.text = "No se puede responder a este chat"
        binding.btnReserve.visibility = View.GONE
        (binding.chipDisponible.parent.parent as View).visibility = View.GONE
        binding.btnSend.visibility = View.GONE
        binding.etMessage.isEnabled = false
        binding.etMessage.hint = "Solo el equipo de RulaJuego puede escribir aquí"
    }

    private fun pintarReserva() {
        val c = chat ?: return
        val (texto, color) = when {
            reservadoPor == null -> (if (c.soyDueno(miUid)) "Sin reservar" else "Reservar") to R.color.rj_gold
            reservadoPor == c.interesadoId -> "Reservado" to R.color.rj_green
            else -> "Reservado por otro" to R.color.rj_text_muted
        }
        binding.btnReserve.text = texto
        binding.btnReserve.setTextColor(ContextCompat.getColor(this, color))
    }

    // El interesado reserva o anula su reserva; el dueño puede anular la reserva de este chat
    private fun pulsarReservar() {
        val c = chat ?: return
        val uid = miUid ?: return
        val esDueno = c.soyDueno(uid) && uid != c.interesadoId
        when {
            reservadoPor != null && reservadoPor != c.interesadoId ->
                aviso("Otra persona tiene reservado este juego")
            esDueno && reservadoPor == null ->
                aviso("Solo el interesado puede reservar el juego")
            reservadoPor == null ->
                JuegosRepository.cambiarReserva(c.juegoId, uid)
                    .addOnSuccessListener {
                        ChatRepository.marcarReservado(chatId, true)
                        ChatRepository.enviar(chatId, uid, "$miNombre ha reservado ${c.juegoTitulo}.", "sistema")
                    }
                    .addOnFailureListener { avisarError(it) }
            else ->
                JuegosRepository.cambiarReserva(c.juegoId, null)
                    .addOnSuccessListener {
                        ChatRepository.marcarReservado(chatId, false)
                        ChatRepository.enviar(chatId, uid, "$miNombre ha anulado la reserva.", "sistema")
                    }
                    .addOnFailureListener { avisarError(it) }
        }
    }

    private fun enviar(texto: String) {
        val mensaje = texto.trim()
        val uid = miUid ?: return
        if (mensaje.isEmpty()) return
        val c = chat
        if (c != null && c.esModeracion) return
        if (c != null && Bloqueos.estaBloqueado(c.otroId(uid))) {
            return aviso("Has bloqueado a ${c.otroNombre(uid)}. Desbloquéalo para escribirle")
        }
        binding.etMessage.setText("")
        ChatRepository.enviar(chatId, uid, mensaje).addOnFailureListener { e ->
            if (Bloqueos.esRechazo(e)) aviso("No puedes enviar mensajes a este usuario")
            else avisarError(e)
        }
    }

    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    private fun avisarError(e: Exception) = aviso("Error del chat: ${e.message}")

    companion object {
        const val EXTRA_CHAT_ID = "extra_chat_id"
    }
}
