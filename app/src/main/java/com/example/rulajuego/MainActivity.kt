package com.example.rulajuego

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ListPopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.ajustes.AjustesActivity
import com.example.rulajuego.chat.ChatsListActivity
import com.example.rulajuego.envios.EnviosActivity
import com.example.rulajuego.perfil.PerfilActivity
import androidx.core.widget.addTextChangedListener
import com.example.rulajuego.catalogo.ListaJuegos

class MainActivity : AppCompatActivity() {

    // Guardan qué categoría está seleccionada, qué consola se ha filtrado y qué ha escrito el usuario en el buscador
    private var categoriaActual = "TODOS"
    private var consolaActual = "TODAS"
    private var textoBusqueda = ""
    private lateinit var listaJuegos: ListaJuegos

    // Se ejecuta una sola vez solo al abrir la pantalla
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Conecta el kt con el activity_main
        setContentView(R.layout.activity_main)

        // Cada vez que se abre la app sin sesión iniciada, se muestra el login.
        // Al registrarse, iniciar sesión o pulsar "invitado", el login se cierra y se vuelve aquí.
        // (savedInstanceState == null: solo al abrir la app, no al girar la pantalla)
        if (savedInstanceState == null && !Sesion.estaLogueado(this)) {
            Sesion.abrirLogin(this)
        }

        // Todos los juegos disponibles, desde Firestore
        listaJuegos = ListaJuegos(this, findViewById(R.id.rvJuegos), findViewById(R.id.tvVacio), null)

        // Filtros de categorías
        findViewById<TextView>(R.id.tabAll).setOnClickListener { cambiarCategoria("TODOS", R.id.tabAll) }
        cambiarCategoria("TODOS", R.id.tabAll)

        // Intercambio, Alquiler y Préstamo abren sus pantallas
        findViewById<TextView>(R.id.tabSwap).setOnClickListener {
            startActivity(Intent(this, IntercambioActivity::class.java))
        }
        findViewById<TextView>(R.id.tabRent).setOnClickListener {
            startActivity(Intent(this, AlquilerActivity::class.java))
        }
        findViewById<TextView>(R.id.tabLoan).setOnClickListener {
            startActivity(Intent(this, PrestamoActivity::class.java))
        }

        // 2. Buscador en tiempo real
        findViewById<EditText>(R.id.etSearch).addTextChangedListener { texto ->
            textoBusqueda = texto.toString().trim().lowercase()
            filtrarJuegos()
        }

        // Botones superiores
        findViewById<ImageButton>(R.id.btnChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // Botón Invitado
        findViewById<TextView>(R.id.btnGuest).setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // Avatar del usuario: permite cerrar sesión
        findViewById<TextView>(R.id.tvUserAvatar).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Sesión de ${Sesion.nombreUsuario(this)}")
                .setMessage("¿Quieres cerrar sesión?")
                .setPositiveButton("Cerrar sesión") { _, _ ->
                    Sesion.cerrarSesion(this)
                    actualizarCabecera()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        // Referencia al botón desplegable de consolas
        val btnConsoles = findViewById<TextView>(R.id.btnConsoles)

        btnConsoles.setOnClickListener { vista ->
            val opciones = listOf("Todas", "PlayStation", "Xbox", "Nintendo")

            val popupConsolas = ListPopupWindow(this)
            popupConsolas.anchorView = vista
            popupConsolas.width = 420
            popupConsolas.verticalOffset = 12

            val fondoMenu = GradientDrawable().apply {
                setColor(ContextCompat.getColor(this@MainActivity, R.color.rula_superficie_oscuro))
                cornerRadius = 32f
            }
            popupConsolas.setBackgroundDrawable(fondoMenu)

            val adaptador = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, opciones) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val fila = super.getView(position, convertView, parent) as TextView
                    val textoOpcion = opciones[position]
                    val estaSeleccionada = consolaActual == textoOpcion.uppercase()

                    fila.textSize = 14f
                    fila.setPadding(36, 24, 36, 24)
                    fila.setTextColor(
                        ContextCompat.getColor(
                            this@MainActivity,
                            if (estaSeleccionada) R.color.rula_turquesa else R.color.rula_fondo_claro
                        )
                    )
                    fila.setTypeface(null, if (estaSeleccionada) Typeface.BOLD else Typeface.NORMAL)
                    return fila
                }
            }

            popupConsolas.setAdapter(adaptador)

            popupConsolas.setOnItemClickListener { _, _, position, _ ->
                val seleccion = opciones[position]
                consolaActual = seleccion.uppercase()
                btnConsoles.text = if (seleccion == "Todas") "Consolas ⌄" else "$seleccion ⌄"
                filtrarJuegos()
                popupConsolas.dismiss()
            }

            popupConsolas.show()
        }

        // 5. Barra de Navegación inferior
        findViewById<ImageButton>(R.id.navExplore).setOnClickListener { }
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

    // Se ejecuta cada vez que la pantalla aparece o vuelves a ella desde otra pantalla
    override fun onResume() {
        super.onResume()
        actualizarCabecera()
    }

    // Muestra el botón Invitado o el avatar con la inicial, según haya sesión o no
    private fun actualizarCabecera() {
        val nombreUsuario = if (Sesion.estaLogueado(this)) Sesion.nombreUsuario(this) else ""

        val btnGuest = findViewById<TextView>(R.id.btnGuest)
        val tvUserAvatar = findViewById<TextView>(R.id.tvUserAvatar)

        if (nombreUsuario.isNotEmpty()) {
            btnGuest.visibility = View.GONE
            tvUserAvatar.visibility = View.VISIBLE
            tvUserAvatar.text = nombreUsuario.first().uppercase()
        } else {
            btnGuest.visibility = View.VISIBLE
            tvUserAvatar.visibility = View.GONE
        }
    }

    // Cambia el color de las pestañas manteniendo sus bordes redondeados XML
    private fun cambiarCategoria(nuevaCategoria: String, idPestanaPulsada: Int) {
        categoriaActual = nuevaCategoria
        val listaPestanas = listOf(R.id.tabAll, R.id.tabSwap, R.id.tabRent, R.id.tabLoan)

        for (id in listaPestanas) {
            findViewById<TextView>(id).apply {
                if (id == idPestanaPulsada) {
                    setBackgroundResource(R.drawable.borde_redondo_turquesa)
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.rula_fondo_claro))
                } else {
                    setBackgroundResource(R.drawable.borde_redondo_oscuro)
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.rula_gris_mando))
                }
            }
        }
        filtrarJuegos()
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