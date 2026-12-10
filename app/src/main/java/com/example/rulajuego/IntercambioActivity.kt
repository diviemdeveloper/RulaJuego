package com.example.rulajuego

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.ajustes.AjustesActivity
import com.example.rulajuego.chat.ChatsListActivity
import com.example.rulajuego.envios.EnviosActivity
import com.example.rulajuego.perfil.PerfilActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import com.example.rulajuego.catalogo.ListaJuegos

// Pantalla de Intercambio: mismo diseño y botones que la pantalla de inicio (activity_main.xml)
class IntercambioActivity : AppCompatActivity() {

    private var consolaActual = "Todas"
    private var textoBusqueda = ""
    private lateinit var listaJuegos: ListaJuegos

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_intercambio)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Juegos de intercambio desde Firestore
        listaJuegos = ListaJuegos(this, findViewById(R.id.rvJuegos), findViewById(R.id.tvVacio), "intercambio")

        // Cabecera (igual que en inicio)
        findViewById<ImageButton>(R.id.btnChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }
        findViewById<TextView>(R.id.btnGuest).setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // Pestañas: Todos vuelve a inicio y las demás cambian de pantalla
        findViewById<TextView>(R.id.tabAll).setOnClickListener { finish() }
        findViewById<TextView>(R.id.tabRent).setOnClickListener {
            startActivity(Intent(this, AlquilerActivity::class.java))
            finish()
        }
        findViewById<TextView>(R.id.tabLoan).setOnClickListener {
            startActivity(Intent(this, PrestamoActivity::class.java))
            finish()
        }

        // Buscador en tiempo real
        findViewById<EditText>(R.id.etSearch).addTextChangedListener { texto ->
            textoBusqueda = texto.toString().trim().lowercase()
            filtrarJuegos()
        }

        // Desplegable de consolas
        val btnConsolas = findViewById<LinearLayout>(R.id.btnConsolas)
        val tvConsolasSeleccionada = findViewById<TextView>(R.id.tvConsolasSeleccionada)

        btnConsolas.setOnClickListener { view ->
            val popupView = layoutInflater.inflate(R.layout.popup_consolas, null)
            val popupWindow = PopupWindow(
                popupView,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
            )
            popupWindow.elevation = 12f

            val opciones = listOf(
                popupView.findViewById<TextView>(R.id.optTodas) to "Todas",
                popupView.findViewById<TextView>(R.id.optXbox) to "Xbox",
                popupView.findViewById<TextView>(R.id.optPlayStation) to "PlayStation",
                popupView.findViewById<TextView>(R.id.optNintendo) to "Nintendo"
            )

            opciones.forEach { (textView, nombre) ->
                if (nombre == consolaActual) {
                    textView.setBackgroundResource(R.drawable.borde_redondo_turquesa)
                    textView.setTextColor(ContextCompat.getColor(this, R.color.rula_fondo_claro))
                } else {
                    textView.background = null
                    textView.setTextColor(ContextCompat.getColor(this, R.color.rula_gris_mando))
                }

                textView.setOnClickListener {
                    consolaActual = nombre
                    tvConsolasSeleccionada.text = if (nombre == "Todas") "Consolas ⌄" else "$nombre ⌄"
                    filtrarJuegos()
                    popupWindow.dismiss()
                }
            }

            popupWindow.showAsDropDown(view, -40, 12)
        }

        // Barra inferior (igual que en inicio)
        findViewById<ImageButton>(R.id.navExplore).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.navPublish).setOnClickListener {
            startActivity(Intent(this, PublicarActivity::class.java))
        }
        findViewById<ImageButton>(R.id.navShipments).setOnClickListener {
            startActivity(Intent(this, EnviosActivity::class.java))
        }
        findViewById<ImageButton>(R.id.navProfile).setOnClickListener {
            startActivity(Intent(this, PerfilActivity::class.java))
        }
    }

    // Al volver del login, mostrar el avatar en vez de "Invitado"
    override fun onResume() {
        super.onResume()
        val logueado = Sesion.estaLogueado(this)
        findViewById<TextView>(R.id.btnGuest).visibility = if (logueado) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tvUserAvatar).apply {
            visibility = if (logueado) View.VISIBLE else View.GONE
            if (logueado) text = Sesion.nombreUsuario(this@IntercambioActivity).first().uppercase()
        }
    }

    // Escucha Firestore solo mientras la pantalla está visible
    override fun onStart() {
        super.onStart()
        listaJuegos.empezar()
    }

    override fun onStop() {
        super.onStop()
        listaJuegos.parar()
    }

    // Filtra la lista por consola y por lo escrito en el buscador
    private fun filtrarJuegos() {
        listaJuegos.filtrar(consolaActual, textoBusqueda)
    }
}
