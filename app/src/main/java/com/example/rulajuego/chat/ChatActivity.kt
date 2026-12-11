// que es: la pantalla de una conversacion entre el dueño de un juego y un interesado.
// que se ve: arriba el nombre de la otra persona y el menú
// la tarjeta del juego con el botón de reserva, los mensajes en burbujas,
// tres respuestas rápidas y el campo para escribir.
// tabien muestra el chat de moderación en modo solo lectura.

package com.example.rulajuego.chat

// imports: vistas, colores, listas, nuestras clases de sesión, juegos y seguridad, y Firestore.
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

// Esta clase es una pantalla.
class ChatActivity : AppCompatActivity() {
    // binding acceso a las vistas del diseño y adapter el que pinta los mensajes.
    private lateinit var binding: ActivityChatBinding
    private lateinit var adapter: ChatMessageAdapter

    // chatId el id de esta conversación chat sus datos.
    private var chatId = ""
    private var chat: Chat? = null

    // reservadoPor quién tiene reservado el juego.
    private var reservadoPor: String? = null

    // Los mandos de las escuchas de Firestore
    // para poder cerrarlas en onStop.
    private val escuchas = mutableListOf<ListenerRegistration>()
    private var escuchaJuego: ListenerRegistration? = null

    // Mi uid y mi nombre. Con "get()" se calculan cada vez que se usan.
    // ifEmpty { "Invitado" } = si el nombre está vacío, usa "Invitado".
    private val miUid: String? get() = Sesion.uid()
    private val miNombre: String get() = Sesion.nombreUsuario(this).ifEmpty { "Invitado" }

    // onCreate = una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inflamos el diseño con binding y lo ponemos en pantalla.
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Leemos el id del chat que nos han pasado. Si no hay id o no hay sesión, cerramos.
        chatId = intent.getStringExtra(EXTRA_CHAT_ID) ?: ""
        if (chatId.isEmpty() || miUid == null) {
            finish()
            return
        }

        // Creamos el adaptador de mensajes (necesita mi uid para saber qué burbujas son mías).
        adapter = ChatMessageAdapter(miUid)

        // Flecha de volver: cierra el chat.
        binding.toolbar.setNavigationOnClickListener { finish() }

        // MENÚ ⋮ DE ARRIBA A LA DERECHA:
        // añadimos la opción "Bloquear o reportar" y pintamos los tres puntos en color claro.
        binding.toolbar.menu.add("Bloquear o reportar")
        binding.toolbar.overflowIcon?.setTint(ContextCompat.getColor(this, R.color.rj_text))

        // Al pulsar la opción, abrimos el menú de bloquear/reportar (seguridad/OpcionesUsuario.kt)
        // sobre la otra persona, indicando este chat como origen del reporte.
        // Si la bloqueamos, "{ finish() }" cierra el chat. "true" = ya hemos gestionado el clic.
        binding.toolbar.setOnMenuItemClickListener {
            val c = chat
            if (c != null) {
                val origen = OrigenReporte(juegoId = c.juegoId, juegoTitulo = c.juegoTitulo, chatId = c.id)
                OpcionesUsuario.mostrar(this, c.otroId(miUid), c.otroNombre(miUid), origen) { finish() }
            }
            true
        }

        // La lista de mensajes empieza por abajo (stackFromEnd), como en cualquier app de mensajería.
        binding.rvMessages.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        binding.rvMessages.adapter = adapter

        // BOTONES: reservar, enviar lo escrito y las tres respuestas rápidas (envían un texto fijo).
        binding.btnReserve.setOnClickListener { pulsarReservar() }
        binding.btnSend.setOnClickListener { enviar(binding.etMessage.text.toString()) }
        binding.chipDisponible.setOnClickListener { enviar("¿Sigue disponible para envío esta semana?") }
        binding.chipReserva.setOnClickListener { enviar("¿Me lo puedes dejar reservado 24 h?") }
        binding.chipDisco.setOnClickListener { enviar("¿El disco y la caja están sin arañazos?") }
    }

    // onStart = la pantalla empieza a verse: escuchamos el chat y sus mensajes.
    override fun onStart() {
        super.onStart()
        if (chatId.isEmpty()) return

        // Datos del chat -> mostrarChat. "+=" añade el mando a la lista "escuchas".
        escuchas += ChatRepository.escucharChat(chatId, ::mostrarChat, ::avisarError)

        // Mensajes: cada vez que cambian, los pasamos al adaptador, repintamos y bajamos al último.
        escuchas += ChatRepository.escucharMensajes(chatId, { mensajes ->
            adapter.lista = mensajes
            adapter.notifyDataSetChanged()
            if (mensajes.isNotEmpty()) binding.rvMessages.scrollToPosition(mensajes.size - 1)
        }, ::avisarError)
    }

    // onStop = deja de verse: cerramos todas las escuchas.
    override fun onStop() {
        super.onStop()
        escuchas.forEach { it.remove() }
        escuchas.clear()
        escuchaJuego?.remove()
        escuchaJuego = null
    }

    // PINTA LA CABECERA con los datos del chat.
    private fun mostrarChat(nuevo: Chat) {
        // ¿Es la primera vez que llegan los datos? Guardamos los nuevos.
        val primeraVez = chat == null
        chat = nuevo

        // Si es el chat de moderación, se pinta de otra forma (función siguiente).
        if (nuevo.esModeracion) return mostrarModeracion(nuevo)

        // Título: el nombre de la otra persona. Subtítulo: su papel.
        binding.toolbar.title = nuevo.otroNombre(miUid)
        binding.toolbar.subtitle = if (nuevo.soyDueno(miUid)) "Interesado en tu juego" else "Dueño del juego"

        // La tarjeta del juego: título y "consola - tipo".
        binding.tvGameTitle.text = nuevo.juegoTitulo
        binding.tvGameModality.text = "${nuevo.juegoConsola} - ${nuevo.juegoTipo}"

        // Solo la primera vez: empezamos a escuchar el juego para saber quién lo tiene reservado.
        if (primeraVez) {
            escuchaJuego = JuegosRepository.escucharJuego(nuevo.juegoId) { _, reservado ->
                reservadoPor = reservado

                // Pintamos el botón de reserva.
                pintarReserva()
            }
        }
        pintarReserva()
    }

    // CHAT DE MODERACIÓN (solo lectura): el título es "Equipo de RulaJuego" y
    // quitamos todo lo que permite escribir o actuar:
    private fun mostrarModeracion(c: Chat) {
        binding.toolbar.title = c.duenoNombre
        binding.toolbar.subtitle = "Avisos de moderación"

        // sin menú ⋮,
        binding.toolbar.menu.clear()

        // textos explicativos en la tarjeta,
        binding.tvGameTitle.text = "Mensajes del equipo de RulaJuego"
        binding.tvGameModality.text = "No se puede responder a este chat"

        // sin botón de reserva,
        binding.btnReserve.visibility = View.GONE

        // sin respuestas rápidas (ocultamos su contenedor: el "abuelo" del primer chip),
        (binding.chipDisponible.parent.parent as View).visibility = View.GONE

        // sin botón de enviar y con el campo de texto desactivado.
        binding.btnSend.visibility = View.GONE
        binding.etMessage.isEnabled = false
        binding.etMessage.hint = "Solo el equipo de RulaJuego puede escribir aquí"
    }

    // TEXTO Y COLOR DEL BOTÓN DE RESERVA:
    private fun pintarReserva() {
        val c = chat ?: return

        // "val (a, b) =" saca dos valores a la vez de un par ("texto to color").
        val (texto, color) = when {
            // nadie lo ha reservado: "Reservar" (o "Sin reservar" si soy el dueño), en dorado;
            reservadoPor == null -> (if (c.soyDueno(miUid)) "Sin reservar" else "Reservar") to R.color.rj_gold

            // lo ha reservado el interesado de este chat: "Reservado", en verde;
            reservadoPor == c.interesadoId -> "Reservado" to R.color.rj_green

            // lo ha reservado otra persona: en gris.
            else -> "Reservado por otro" to R.color.rj_text_muted
        }
        binding.btnReserve.text = texto
        binding.btnReserve.setTextColor(ContextCompat.getColor(this, color))
    }

    // AL PULSAR EL BOTÓN DE RESERVA:
    private fun pulsarReservar() {
        val c = chat ?: return
        val uid = miUid ?: return

        // ¿Soy el dueño?
        val esDueno = c.soyDueno(uid) && uid != c.interesadoId
        when {
            // Si lo tiene reservado otra persona, avisamos.
            reservadoPor != null && reservadoPor != c.interesadoId ->
                aviso("Otra persona tiene reservado este juego")

            // El dueño no puede reservar su propio juego.
            esDueno && reservadoPor == null ->
                aviso("Solo el interesado puede reservar el juego")

            // Nadie lo tiene: el interesado lo RESERVA. Si va bien, marcamos el chat como
            // reservado y enviamos un mensaje de sistema ("Ana ha reservado Halo.").
            reservadoPor == null ->
                JuegosRepository.cambiarReserva(c.juegoId, uid)
                    .addOnSuccessListener {
                        ChatRepository.marcarReservado(chatId, true)
                        ChatRepository.enviar(chatId, uid, "$miNombre ha reservado ${c.juegoTitulo}.", "sistema")
                    }
                    .addOnFailureListener { avisarError(it) }

            // Ya está reservado por este interesado: se ANULA la reserva (lo puede hacer
            // el interesado o el dueño) y se avisa con un mensaje de sistema.
            else ->
                JuegosRepository.cambiarReserva(c.juegoId, null)
                    .addOnSuccessListener {
                        ChatRepository.marcarReservado(chatId, false)
                        ChatRepository.enviar(chatId, uid, "$miNombre ha anulado la reserva.", "sistema")
                    }
                    .addOnFailureListener { avisarError(it) }
        }
    }

    // ENVIAR UN MENSAJE:
    private fun enviar(texto: String) {
        // 1) Quitamos espacios. Si está vacío o no hay sesión, no hacemos nada.
        val mensaje = texto.trim()
        val uid = miUid ?: return
        if (mensaje.isEmpty()) return
        val c = chat

        // 2) En el chat de moderación no se puede escribir.
        if (c != null && c.esModeracion) return

        // 3) Si he bloqueado a la otra persona, aviso y no envío.
        if (c != null && Bloqueos.estaBloqueado(c.otroId(uid))) {
            return aviso("Has bloqueado a ${c.otroNombre(uid)}. Desbloquéalo para escribirle")
        }

        // 4) Vaciamos el campo y enviamos.
        binding.etMessage.setText("")

        // 5) Si falla porque la otra persona me ha bloqueado (lo rechazan las reglas), lo explicamos.
        ChatRepository.enviar(chatId, uid, mensaje).addOnFailureListener { e ->
            if (Bloqueos.esRechazo(e)) aviso("No puedes enviar mensajes a este usuario")
            else avisarError(e)
        }
    }

    // Mensajes cortos flotantes (Toast).
    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    private fun avisarError(e: Exception) = aviso("Error del chat: ${e.message}")

    // EXTRA_CHAT_ID = la clave para pasar el id del chat al abrir esta pantalla.
    companion object {
        const val EXTRA_CHAT_ID = "extra_chat_id"
    }
}
