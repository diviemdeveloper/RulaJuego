// ==========================================================================
// ARCHIVO: envios/EnviosActivity.kt
// QUÉ ES: la pestaña "Mis envíos": las solicitudes que HAGO y las que ME HACEN,
// en tiempo real, con botones para aceptar, rechazar, marcar enviado, etc.
// SU DISEÑO ESTÁ EN: res/layout/activity_envios.xml (cada tarjeta en item_envio.xml)
// ==========================================================================
package com.example.rulajuego.envios

// IMPORTS: la barra inferior, vistas, diálogos, listas, nuestras clases y Firestore.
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

// Esta clase es una pantalla.
class EnviosActivity : AppCompatActivity() {
    // VARIABLES: el adaptador de la lista, el texto de "lista vacía" y los mandos de las escuchas.
    private lateinit var adaptador: OperacionesAdapter
    private lateinit var tvVacio: TextView
    private var escuchas: List<ListenerRegistration> = emptyList()

    // onCreate = una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conectamos con el diseño activity_envios.xml.
        setContentView(R.layout.activity_envios)

        // Sin sesión no hay envíos: avisamos, abrimos el login y cerramos esta pantalla.
        val uid = Sesion.uid()
        if (uid == null || !Sesion.estaLogueado(this)) {
            Toast.makeText(this, "Inicia sesión para ver tus envíos", Toast.LENGTH_SHORT).show()
            Sesion.abrirLogin(this)
            finish()
            return
        }

        // Preparamos la lista. Al pulsar un botón de una tarjeta se llama a confirmarCambio.
        tvVacio = findViewById(R.id.tvVacio)
        adaptador = OperacionesAdapter(uid) { op, nuevoEstado -> confirmarCambio(op, nuevoEstado, uid) }
        findViewById<RecyclerView>(R.id.rvEnvios).apply {
            layoutManager = LinearLayoutManager(this@EnviosActivity)
            adapter = adaptador
        }

        // CABECERA: mensajes -> chats; engranaje -> Ajustes.
        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // BARRA INFERIOR (Navegacion.kt). Estamos en la pestaña "Envíos".
        Navegacion.configurar(this, R.id.navShipments)
    }

    // onStart = la pantalla empieza a verse: escuchamos mis solicitudes.
    override fun onStart() {
        super.onStart()
        val uid = Sesion.uid() ?: return

        // Cada vez que cambian: las pasamos al adaptador, repintamos y mostramos
        // un texto de ayuda si no hay ninguna ("\n" = salto de línea).
        escuchas = OperacionesRepository.escucharMias(uid, { lista ->
            adaptador.operaciones = lista
            adaptador.notifyDataSetChanged()
            tvVacio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
            tvVacio.text = "Todavía no tienes envíos.\nPide uno desde la ficha de un juego."

        // Si falla, mostramos el error.
        }, { e ->
            tvVacio.visibility = View.VISIBLE
            tvVacio.text = "No se pudieron cargar los envíos: ${e.message}"
        })
    }

    // onStop = deja de verse: cerramos las dos escuchas.
    override fun onStop() {
        super.onStop()
        escuchas.forEach { it.remove() }
        escuchas = emptyList()
    }

    // Pregunta antes de cambiar el estado de una solicitud.
    private fun confirmarCambio(op: Operacion, nuevoEstado: String, uid: String) {
        // El texto de la pregunta según la acción.
        val pregunta = when (nuevoEstado) {
            "aceptada" -> "¿Aceptar la solicitud de ${op.solicitanteNombre}? El juego dejará de verse en el catálogo."
            "enviada" -> "¿Marcar ${op.juegoTitulo} como enviado?"
            "devuelta" -> "¿Te han devuelto ${op.juegoTitulo}? Volverá a estar disponible en el catálogo."
            else -> "¿Cancelar esta solicitud?"
        }

        // Diálogo "Sí / No". Si dice que sí, cambiamos el estado (le decimos si soy el dueño)
        // y, si falla, avisamos.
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
