package com.example.rulajuego.envios

import com.example.rulajuego.Navegacion
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R
import com.example.rulajuego.Sesion
import com.example.rulajuego.ajustes.AjustesActivity
import com.example.rulajuego.chat.ChatsListActivity
import com.google.firebase.firestore.ListenerRegistration

// Pantalla que muestra y gestiona en tiempo real las solicitudes de envío enviadas y recibidas
class EnviosActivity : AppCompatActivity() {
    // Gestiona los elementos de la lista de operaciones de envío
    private lateinit var adaptador: OperacionesAdapter

    // Muestra el mensaje informativo cuando no existen envíos o ocurre un error
    private lateinit var tvVacio: TextView

    // Almacena las suscripciones activas de Firestore para cerrarlas al salir
    private var escuchas: List<ListenerRegistration> = emptyList()

    // Inicializa la pantalla de envíos, verifica la sesión y configura la lista
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Carga el diseño visual de la pantalla de envíos
        setContentView(R.layout.activity_envios)

        // Comprueba que haya sesión iniciada o redirige al login cerrando esta pantalla
        val uid = Sesion.uid()
        if (uid == null || !Sesion.estaLogueado(this)) {
            Toast.makeText(this, "Inicia sesión para ver tus envíos", Toast.LENGTH_SHORT).show()
            Sesion.abrirLogin(this)
            finish()
            return
        }

        // Inicializa el adaptador y vincula el listado desplazable de envíos
        tvVacio = findViewById(R.id.tvVacio)
        adaptador = OperacionesAdapter(uid) { op, nuevoEstado -> confirmarCambio(op, nuevoEstado, uid) }
        findViewById<RecyclerView>(R.id.rvEnvios).apply {
            layoutManager = LinearLayoutManager(this@EnviosActivity)
            adapter = adaptador
        }

        // Abre la lista de chats al pulsar el icono de mensajes
        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }

        // Abre la pantalla de ajustes al pulsar el icono de engranaje
        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // Configura la barra de navegación inferior marcando la pestaña Envíos como activa
        Navegacion.configurar(this, R.id.navShipments)
    }

    // Inicia la escucha en tiempo real de las solicitudes del usuario al hacerse visible la pantalla
    override fun onStart() {
        super.onStart()
        val uid = Sesion.uid() ?: return

        // Actualiza la lista cada vez que cambian los envíos en Firestore o muestra un aviso si está vacía
        escuchas = OperacionesRepository.escucharMias(uid, { lista ->
            adaptador.operaciones = lista
            adaptador.notifyDataSetChanged()
            tvVacio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
            tvVacio.text = "Todavía no tienes envíos.\nPide uno desde la ficha de un juego."

            // Muestra un mensaje de error si falla la carga de datos
        }, { e ->
            tvVacio.visibility = View.VISIBLE
            tvVacio.text = "No se pudieron cargar los envíos: ${e.message}"
        })
    }

    // Detiene las escuchas activas de Firestore al ocultarse la pantalla
    override fun onStop() {
        super.onStop()
        escuchas.forEach { it.remove() }
        escuchas = emptyList()
    }

    // Muestra un diálogo de confirmación antes de cambiar el estado de una solicitud de envío
    private fun confirmarCambio(op: Operacion, nuevoEstado: String, uid: String) {
        // Selecciona el mensaje de confirmación adecuado según el nuevo estado solicitado
        val pregunta = when (nuevoEstado) {
            "aceptada" -> "¿Aceptar la solicitud de ${op.solicitanteNombre}? El juego dejará de verse en el catálogo."
            "enviada" -> "¿Marcar ${op.juegoTitulo} como enviado?"
            "devuelta" -> "¿Te han devuelto ${op.juegoTitulo}? Volverá a estar disponible en el catálogo."
            else -> "¿Cancelar esta solicitud?"
        }

        // Ejecuta la actualización del estado en firestore si el usuario confirma la acción
        AlertDialog.Builder(this)
            .setMessage(pregunta)
            .setNegativeButton("No", null)
            .setPositiveButton("Sí") { _, _ ->
                OperacionesRepository.cambiarEstado(op, nuevoEstado, op.duenoId == uid)
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "No se pudo actualizar: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .show()
    }
}