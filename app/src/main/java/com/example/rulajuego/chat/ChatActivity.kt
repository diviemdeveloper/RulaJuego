package com.example.rulajuego.chat

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.rulajuego.R
import com.example.rulajuego.Sesion
import com.example.rulajuego.databinding.ActivityChatBinding

class ChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatBinding
    private val adapter = ChatMessageAdapter()
    private val handler = Handler(Looper.getMainLooper())
    private var gameId = -1
    private val nombreUsuario: String
        get() = Sesion.nombreUsuario(this).ifEmpty { "Invitado" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        gameId = intent.getIntExtra(EXTRA_GAME_ID, -1)
        val juego = ChatRepository.getJuego(gameId)
        if (juego == null) {
            finish()
            return
        }

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.title = juego.propietario
        binding.toolbar.subtitle = "En linea - Chat directo"
        binding.tvGameTitle.text = juego.titulo
        binding.tvGameModality.text = juego.plataforma + " - " + juego.modalidad

        binding.rvMessages.layoutManager = LinearLayoutManager(this)
        binding.rvMessages.adapter = adapter

        binding.btnReserve.setOnClickListener {
            val reservado = ChatRepository.cambiarReserva(gameId, nombreUsuario)
            if (reservado) {
                responderDueno("Perfecto $nombreUsuario, te lo dejo reservado 24 horas para que confirmes el envio.")
            }
            actualizar()
        }

        binding.btnSend.setOnClickListener {
            enviar(binding.etMessage.text.toString())
        }
        binding.chipDisponible.setOnClickListener {
            enviar("Sigue disponible para envio esta semana?")
        }
        binding.chipReserva.setOnClickListener {
            enviar("Me lo puedes dejar reservado 24h?")
        }
        binding.chipDisco.setOnClickListener {
            enviar("El disco y la caja estan sin aranazos?")
        }

        actualizar()
    }

    private fun enviar(texto: String) {
        val mensaje = texto.trim()
        if (mensaje.isEmpty()) {
            return
        }
        binding.etMessage.setText("")
        ChatRepository.anadirMensaje(gameId, YO, mensaje)
        responderDueno(ChatRepository.respuestaAutomatica(mensaje))
        actualizar()
    }

    private fun responderDueno(respuesta: String) {
        handler.postDelayed({
            ChatRepository.anadirMensaje(gameId, DUENO, respuesta)
            actualizar()
        }, 650)
    }

    private fun actualizar() {
        adapter.lista = ChatRepository.getMensajes(gameId)
        adapter.notifyDataSetChanged()
        if (adapter.itemCount > 0) {
            binding.rvMessages.scrollToPosition(adapter.itemCount - 1)
        }

        val reservado = ChatRepository.getJuego(gameId)?.reservadoPor != null
        if (reservado) {
            binding.btnReserve.text = "Reservado"
            binding.btnReserve.setTextColor(ContextCompat.getColor(this, R.color.rj_green))
        } else {
            binding.btnReserve.text = "Reservar"
            binding.btnReserve.setTextColor(ContextCompat.getColor(this, R.color.rj_gold))
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_GAME_ID = "extra_game_id"
    }
}
