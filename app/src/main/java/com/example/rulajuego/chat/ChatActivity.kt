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

// Esta es la pantalla del chat entre el dueño del juego y el interesado
class ChatActivity : AppCompatActivity() {

    // Esto sirve para acceder a los elementos de la pantalla
    private lateinit var binding: ActivityChatBinding

    // Este es el adaptador que muestra los mensajes
    private lateinit var adapter: ChatMessageAdapter

    // Aqui guardamos el id del chat y sus datos
    private var chatId = ""
    private var chat: Chat? = null

    // Esto guarda quien tiene reservado el juego
    private var reservadoPor: String? = null

    // Esto sirve para escuchar los cambios de Firebase
    private val escuchas = mutableListOf<ListenerRegistration>()
    private var escuchaJuego: ListenerRegistration? = null

    // Estos son los datos del usuario que ha iniciado sesion
    private val miUid: String? get() = Sesion.uid()
    private val miNombre: String get() = Sesion.nombreUsuario(this).ifEmpty { "Invitado" }

    // Esto se ejecuta cuando entramos por primera vez en la pantalla
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Aqui comprobamos que existe el chat y que el usuario tiene sesion
        chatId = intent.getStringExtra(EXTRA_CHAT_ID) ?: ""
        if (chatId.isEmpty() || miUid == null) {
            finish()
            return
        }

        adapter = ChatMessageAdapter(miUid)

        // Esto es para volver a la pantalla anterior
        binding.toolbar.setNavigationOnClickListener { finish() }

        // Aqui añadimos la opcion de bloquear o reportar al usuario
        binding.toolbar.menu.add("Bloquear o reportar")
        binding.toolbar.overflowIcon?.setTint(ContextCompat.getColor(this, R.color.rj_text))

        // Esto se ejecuta cuando pulsamos la opcion del menu
        binding.toolbar.setOnMenuItemClickListener {
            val c = chat
            if (c != null) {
                val origen = OrigenReporte(juegoId = c.juegoId, juegoTitulo = c.juegoTitulo, chatId = c.id)
                OpcionesUsuario.mostrar(this, c.otroId(miUid), c.otroNombre(miUid), origen) { finish() }
            }
            true
        }

        // Esto sirve para que los mensajes aparezcan desde abajo
        binding.rvMessages.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        binding.rvMessages.adapter = adapter

        // Estos son los botones para reservar, enviar y responder rapido
        binding.btnReserve.setOnClickListener { pulsarReservar() }
        binding.btnSend.setOnClickListener { enviar(binding.etMessage.text.toString()) }
        binding.chipDisponible.setOnClickListener { enviar("¿Sigue disponible para envío esta semana?") }
        binding.chipReserva.setOnClickListener { enviar("¿Me lo puedes dejar reservado 24 h?") }
        binding.chipDisco.setOnClickListener { enviar("¿El disco y la caja están sin arañazos?") }
    }

    // Esto se ejecuta cuando la pantalla empieza a verse
    override fun onStart() {
        super.onStart()
        if (chatId.isEmpty()) return

        // Aqui cargamos los datos del chat
        escuchas += ChatRepository.escucharChat(chatId, ::mostrarChat, ::avisarError)

        // Esto sirve para actualizar los mensajes cuando llega uno nuevo
        escuchas += ChatRepository.escucharMensajes(chatId, { mensajes ->
            adapter.lista = mensajes
            adapter.notifyDataSetChanged()
            if (mensajes.isNotEmpty()) binding.rvMessages.scrollToPosition(mensajes.size - 1)
        }, ::avisarError)
    }

    // Esto sirve para dejar de escuchar los cambios cuando salimos del chat
    override fun onStop() {
        super.onStop()
        escuchas.forEach { it.remove() }
        escuchas.clear()
        escuchaJuego?.remove()
        escuchaJuego = null
    }

    // Aqui mostramos toda la informacion del chat
    private fun mostrarChat(nuevo: Chat) {
        val primeraVez = chat == null
        chat = nuevo

        // Si es un chat de moderacion mostramos la otra pantalla
        if (nuevo.esModeracion) return mostrarModeracion(nuevo)

        // Esto muestra el nombre de la otra persona y si es dueño o interesado
        binding.toolbar.title = nuevo.otroNombre(miUid)
        binding.toolbar.subtitle = if (nuevo.soyDueno(miUid)) "Interesado en tu juego" else "Dueño del juego"

        // Aqui aparece el nombre del juego, la consola y el tipo
        binding.tvGameTitle.text = nuevo.juegoTitulo
        binding.tvGameModality.text = "${nuevo.juegoConsola} - ${nuevo.juegoTipo}"

        // Esto sirve para saber quien tiene reservado el juego
        if (primeraVez) {
            escuchaJuego = JuegosRepository.escucharJuego(nuevo.juegoId) { _, reservado ->
                reservadoPor = reservado
                pintarReserva()
            }
        }
        pintarReserva()
    }

    // Este es el chat de moderacion donde solo se pueden leer mensajes
    private fun mostrarModeracion(c: Chat) {
        binding.toolbar.title = c.duenoNombre
        binding.toolbar.subtitle = "Avisos de moderación"

        binding.toolbar.menu.clear()

        binding.tvGameTitle.text = "Mensajes del equipo de RulaJuego"
        binding.tvGameModality.text = "No se puede responder a este chat"

        // Aqui quitamos los botones porque en este chat no se puede responder ni reservar
        binding.btnReserve.visibility = View.GONE
        (binding.chipDisponible.parent.parent as View).visibility = View.GONE
        binding.btnSend.visibility = View.GONE

        binding.etMessage.isEnabled = false
        binding.etMessage.hint = "Solo el equipo de RulaJuego puede escribir aquí"
    }

    // Esto sirve para cambiar el color y el texto del boton de reserva
    private fun pintarReserva() {
        val c = chat ?: return

        val (texto, color) = when {

            // Si nadie lo tiene reservado aparece en dorado
            reservadoPor == null -> (if (c.soyDueno(miUid)) "Sin reservar" else "Reservar") to R.color.rj_gold

            // Si lo tiene reservado el interesado aparece en verde
            reservadoPor == c.interesadoId -> "Reservado" to R.color.rj_green

            // Si lo tiene otra persona aparece en gris
            else -> "Reservado por otro" to R.color.rj_text_muted
        }

        binding.btnReserve.text = texto
        binding.btnReserve.setTextColor(ContextCompat.getColor(this, color))
    }

    // Esto es lo que pasa cuando pulsamos el boton de reservar
    private fun pulsarReservar() {
        val c = chat ?: return
        val uid = miUid ?: return

        // Aqui comprobamos si el usuario es el dueño del juego
        val esDueno = c.soyDueno(uid) && uid != c.interesadoId

        when {

            // Si otra persona tiene el juego reservado mostramos un aviso
            reservadoPor != null && reservadoPor != c.interesadoId ->
                aviso("Otra persona tiene reservado este juego")

            // El dueño no puede reservar su propio juego
            esDueno && reservadoPor == null ->
                aviso("Solo el interesado puede reservar el juego")

            // Si el juego esta disponible se reserva y se manda un mensaje al chat
            reservadoPor == null ->
                JuegosRepository.cambiarReserva(c.juegoId, uid)
                    .addOnSuccessListener {
                        ChatRepository.marcarReservado(chatId, true)
                        ChatRepository.enviar(chatId, uid, "$miNombre ha reservado ${c.juegoTitulo}.", "sistema")
                    }
                    .addOnFailureListener { avisarError(it) }

            // Esto es para cancelar la reserva y avisar a la otra persona
            else ->
                JuegosRepository.cambiarReserva(c.juegoId, null)
                    .addOnSuccessListener {
                        ChatRepository.marcarReservado(chatId, false)
                        ChatRepository.enviar(chatId, uid, "$miNombre ha anulado la reserva.", "sistema")
                    }
                    .addOnFailureListener { avisarError(it) }
        }
    }

    // Esta es la funcion que sirve para enviar los mensajes
    private fun enviar(texto: String) {
        val mensaje = texto.trim()
        val uid = miUid ?: return

        // Aqui comprobamos que el mensaje no este vacio
        if (mensaje.isEmpty()) return
        val c = chat

        // Esto evita que se puedan enviar mensajes en el chat de moderacion
        if (c != null && c.esModeracion) return

        // Aqui comprobamos si tenemos bloqueada a la otra persona
        if (c != null && Bloqueos.estaBloqueado(c.otroId(uid))) {
            return aviso("Has bloqueado a ${c.otroNombre(uid)}. Desbloquéalo para escribirle")
        }

        // Esto limpia el campo donde escribimos el mensaje
        binding.etMessage.setText("")

        // Aqui enviamos el mensaje y si hay algun problema mostramos un aviso
        ChatRepository.enviar(chatId, uid, mensaje).addOnFailureListener { e ->
            if (Bloqueos.esRechazo(e)) aviso("No puedes enviar mensajes a este usuario")
            else avisarError(e)
        }
    }

    // Esto sirve para mostrar un mensaje pequeño en la pantalla
    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    // Esto muestra el error si algo falla en el chat
    private fun avisarError(e: Exception) = aviso("Error del chat: ${e.message}")

    // Esto es la clave que usamos para pasar el id del chat
    companion object {
        const val EXTRA_CHAT_ID = "extra_chat_id"
    }
}