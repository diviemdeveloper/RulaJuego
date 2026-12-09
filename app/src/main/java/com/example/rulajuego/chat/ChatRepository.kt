package com.example.rulajuego.chat

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ChatRepository {

    private val chats = LinkedHashMap<Int, MutableList<Mensaje>>()
    private val juegos = HashMap<Int, ChatJuego>()

    fun chatsAbiertos(): List<Pair<ChatJuego, Mensaje?>> {
        val lista = ArrayList<Pair<ChatJuego, Mensaje?>>()
        for (id in chats.keys) {
            val juego = juegos[id] ?: continue
            lista.add(Pair(juego, chats[id]?.lastOrNull()))
        }
        return lista
    }

    fun getJuego(id: Int): ChatJuego? {
        return juegos[id]
    }

    fun getMensajes(id: Int): List<Mensaje> {
        return chats[id]?.toList() ?: emptyList()
    }

    fun abrirChat(juego: ChatJuego, nombre: String) {
        juegos[juego.id] = juego
        if (!chats.containsKey(juego.id)) {
            val lista = ArrayList<Mensaje>()
            lista.add(
                Mensaje(
                    DUENO,
                    "Hola $nombre, soy ${juego.propietario}. El juego ${juego.titulo} esta listo para enviar por paqueteria. Quieres que te lo deje reservado?",
                    "Ahora"
                )
            )
            chats[juego.id] = lista
        }
    }

    fun anadirMensaje(id: Int, remitente: Int, texto: String) {
        if (!chats.containsKey(id)) {
            chats[id] = ArrayList()
        }
        val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        chats[id]!!.add(Mensaje(remitente, texto, hora))
    }

    fun respuestaAutomatica(texto: String): String {
        val t = texto.lowercase()
        if (t.contains("reserv")) {
            return "Claro, pulsa el boton Reservar de arriba y te lo guardo."
        }
        if (t.contains("disco") || t.contains("estado") || t.contains("aranaz")) {
            return "Esta en perfecto estado, lo probe antes de guardarlo."
        }
        if (t.contains("disponible")) {
            return "Si, sigue disponible. Lo podemos enviar por Correos."
        }
        return "Perfecto, lo tengo en su caja original. Si quieres reservalo o tramita el envio."
    }

    fun cambiarReserva(id: Int, nombre: String): Boolean {
        val juego = juegos[id] ?: return false
        if (juego.reservadoPor != null) {
            juego.reservadoPor = null
            anadirMensaje(id, SISTEMA, "Has cancelado la reserva del videojuego.")
            return false
        }
        juego.reservadoPor = nombre
        anadirMensaje(id, YO, "Hola, acabo de solicitar la reserva de ${juego.titulo}.")
        return true
    }
}
