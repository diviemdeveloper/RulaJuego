package com.example.rulajuego.envios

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
import com.example.rulajuego.PublicarActivity
import com.example.rulajuego.R
import com.example.rulajuego.Sesion
import com.example.rulajuego.ajustes.AjustesActivity
import com.example.rulajuego.chat.ChatsListActivity
import com.example.rulajuego.perfil.PerfilActivity
import com.google.firebase.firestore.ListenerRegistration

// Pantalla Envíos: solicitudes que hago y que recibo, en tiempo real
class EnviosActivity : AppCompatActivity() {

    private lateinit var adaptador: OperacionesAdapter
    private lateinit var tvVacio: TextView
    private var escuchas: List<ListenerRegistration> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_envios)

        val uid = Sesion.uid()
        if (uid == null || !Sesion.estaLogueado(this)) {
            Toast.makeText(this, "Inicia sesión para ver tus envíos", Toast.LENGTH_SHORT).show()
            Sesion.abrirLogin(this)
            finish()
            return
        }

        tvVacio = findViewById(R.id.tvVacio)
        adaptador = OperacionesAdapter(uid) { op, nuevoEstado -> confirmarCambio(op, nuevoEstado, uid) }
        findViewById<RecyclerView>(R.id.rvEnvios).apply {
            layoutManager = LinearLayoutManager(this@EnviosActivity)
            adapter = adaptador
        }

        // Cabecera
        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // Barra inferior
        findViewById<ImageButton>(R.id.navExplore).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.navPublish).setOnClickListener {
            startActivity(Intent(this, PublicarActivity::class.java))
        }
        findViewById<ImageButton>(R.id.navShipments).setOnClickListener { }
        findViewById<ImageButton>(R.id.navProfile).setOnClickListener {
            startActivity(Intent(this, PerfilActivity::class.java))
        }
    }

    override fun onStart() {
        super.onStart()
        val uid = Sesion.uid() ?: return
        escuchas = OperacionesRepository.escucharMias(uid, { lista ->
            adaptador.operaciones = lista
            adaptador.notifyDataSetChanged()
            tvVacio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
            tvVacio.text = "Todavía no tienes envíos.\nPide uno desde la ficha de un juego."
        }, { e ->
            tvVacio.visibility = View.VISIBLE
            tvVacio.text = "No se pudieron cargar los envíos: ${e.message}"
        })
    }

    override fun onStop() {
        super.onStop()
        escuchas.forEach { it.remove() }
        escuchas = emptyList()
    }

    // Pide confirmación antes de cambiar el estado de una solicitud
    private fun confirmarCambio(op: Operacion, nuevoEstado: String, uid: String) {
        val pregunta = when (nuevoEstado) {
            "aceptada" -> "¿Aceptar la solicitud de ${op.solicitanteNombre}? El juego dejará de verse en el catálogo."
            "enviada" -> "¿Marcar ${op.juegoTitulo} como enviado?"
            "devuelta" -> "¿Te han devuelto ${op.juegoTitulo}? Volverá a estar disponible en el catálogo."
            else -> "¿Cancelar esta solicitud?"
        }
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
