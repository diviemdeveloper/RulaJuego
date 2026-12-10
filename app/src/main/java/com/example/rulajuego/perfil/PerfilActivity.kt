package com.example.rulajuego.perfil

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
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
import com.example.rulajuego.catalogo.Juego
import com.example.rulajuego.catalogo.JuegosAdapter
import com.example.rulajuego.catalogo.JuegosRepository
import com.example.rulajuego.catalogo.ListaJuegos
import com.example.rulajuego.chat.ChatsListActivity
import com.example.rulajuego.envios.EnviosActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

// Pantalla Perfil: mis datos (usuarios/{uid} y su parte privada) y mis juegos publicados
class PerfilActivity : AppCompatActivity() {

    private lateinit var etCiudad: EditText
    private lateinit var etDireccion: EditText
    private lateinit var tvSinJuegos: TextView
    private val adaptador = JuegosAdapter { juego -> opcionesJuego(juego) }
    private var escuchaJuegos: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perfil)

        val uid = Sesion.uid()
        if (uid == null || !Sesion.estaLogueado(this)) {
            Toast.makeText(this, "Inicia sesión para ver tu perfil", Toast.LENGTH_SHORT).show()
            Sesion.abrirLogin(this)
            finish()
            return
        }

        etCiudad = findViewById(R.id.etCiudadPerfil)
        etDireccion = findViewById(R.id.etDireccionPerfil)
        tvSinJuegos = findViewById(R.id.tvSinJuegos)
        findViewById<RecyclerView>(R.id.rvMisJuegos).apply {
            layoutManager = LinearLayoutManager(this@PerfilActivity)
            adapter = adaptador
        }

        val nombre = Sesion.nombreUsuario(this)
        findViewById<TextView>(R.id.tvAvatarGrande).text = nombre.first().uppercase()
        findViewById<TextView>(R.id.tvNombrePerfil).text = nombre
        cargarDatos(uid)

        findViewById<TextView>(R.id.btnGuardarPerfil).setOnClickListener { guardar(uid) }
        findViewById<TextView>(R.id.btnCerrarSesionPerfil).setOnClickListener {
            AlertDialog.Builder(this)
                .setMessage("¿Cerrar sesión?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Cerrar sesión") { _, _ ->
                    Sesion.cerrarSesion(this)
                    Toast.makeText(this, "Sesión cerrada", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .show()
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
        findViewById<ImageButton>(R.id.navShipments).setOnClickListener {
            startActivity(Intent(this, EnviosActivity::class.java))
        }
        findViewById<ImageButton>(R.id.navProfile).setOnClickListener { }
    }

    override fun onStart() {
        super.onStart()
        val uid = Sesion.uid() ?: return
        escuchaJuegos = JuegosRepository.escucharDeDueno(uid, { juegos ->
            adaptador.actualizar(juegos)
            tvSinJuegos.visibility = if (juegos.isEmpty()) View.VISIBLE else View.GONE
        }, { e ->
            tvSinJuegos.visibility = View.VISIBLE
            tvSinJuegos.text = "No se pudieron cargar tus juegos: ${e.message}"
        })
    }

    override fun onStop() {
        super.onStop()
        escuchaJuegos?.remove()
        escuchaJuegos = null
    }

    // Lee el perfil público (ciudad, valoración) y el privado (correo, dirección)
    private fun cargarDatos(uid: String) {
        val usuario = FirebaseFirestore.getInstance().collection("usuarios").document(uid)
        usuario.get().addOnSuccessListener { doc ->
            etCiudad.setText(doc.getString("ciudad") ?: "")
            val valoracion = doc.getDouble("valoracion") ?: 0.0
            val opiniones = doc.getLong("numValoraciones") ?: 0L
            findViewById<TextView>(R.id.tvValoracionPerfil).text =
                if (opiniones == 0L) "★ Nuevo" else String.format(Locale.US, "★ %.1f (%d)", valoracion, opiniones)
        }
        usuario.collection("privado").document("perfil").get().addOnSuccessListener { doc ->
            findViewById<TextView>(R.id.tvEmailPerfil).text = doc.getString("email") ?: ""
            etDireccion.setText(doc.getString("direccion") ?: "")
        }
    }

    // Guarda ciudad y dirección en Firestore y en la copia local
    private fun guardar(uid: String) {
        val ciudad = etCiudad.text.toString().trim()
        val direccion = etDireccion.text.toString().trim()
        if (ciudad.isEmpty()) {
            etCiudad.error = "Indica tu ciudad"
            return
        }
        if (direccion.isEmpty()) {
            etDireccion.error = "Indica una dirección para envíos"
            return
        }

        val db = FirebaseFirestore.getInstance()
        val usuario = db.collection("usuarios").document(uid)
        db.batch()
            .update(usuario, "ciudad", ciudad)
            .update(usuario.collection("privado").document("perfil"), "direccion", direccion)
            .commit()
            .addOnSuccessListener {
                getSharedPreferences(Sesion.PREFS, Context.MODE_PRIVATE).edit()
                    .putString("city", ciudad).putString("address", direccion).apply()
                Toast.makeText(this, "Datos guardados", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "No se pudieron guardar: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // Al pulsar uno de mis juegos: ver su ficha, volver a ponerlo disponible o retirarlo
    private fun opcionesJuego(juego: Juego) {
        val opciones = mutableListOf("Ver ficha", "Editar")
        if (!juego.disponible) opciones += "Volver a ponerlo disponible"
        opciones += "Retirar del catálogo"
        AlertDialog.Builder(this)
            .setTitle(juego.titulo)
            .setItems(opciones.toTypedArray()) { _, i ->
                when (opciones[i]) {
                    "Ver ficha" -> ListaJuegos.abrirFicha(this, juego)
                    "Editar" -> startActivity(
                        Intent(this, PublicarActivity::class.java).putExtra(PublicarActivity.EDITAR_JUEGO_ID, juego.id)
                    )
                    "Volver a ponerlo disponible" -> JuegosRepository.cambiarDisponible(juego.id, true, null)
                    else -> confirmarRetirar(juego)
                }
            }
            .show()
    }

    private fun confirmarRetirar(juego: Juego) {
        AlertDialog.Builder(this)
            .setMessage("¿Retirar ${juego.titulo} del catálogo? Se borrará y no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Retirar") { _, _ ->
                JuegosRepository.retirar(juego.id)
                    .addOnSuccessListener { Toast.makeText(this, "Juego retirado", Toast.LENGTH_SHORT).show() }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "No se pudo retirar: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .show()
    }
}
