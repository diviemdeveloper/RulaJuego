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
import androidx.core.widget.addTextChangedListener

class MainActivity : AppCompatActivity() {

    // Guardan qué categoría está seleccionada, qué consola se ha filtrado y qué ha escrito el usuario en el buscador
    private var categoriaActual = "TODOS"
    private var consolaActual = "TODAS"
    private var textoBusqueda = ""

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

        // 4. Tarjeta de los Juegos -> Abre FichaTecnicaActivity con los datos de cada juego
        findViewById<LinearLayout>(R.id.cardGame1).setOnClickListener {
            abrirFichaTecnica(
                titulo = "Call of Duty: Modern Warfare 4",
                plataforma = "PS5",
                tipo = "Alquiler",
                estado = "Como nuevo",
                dueno = "Carlos_PS",
                valoracion = "4.9",
                descripcion = "Edición física española con caja y disco impecables.\nEnvío protegido."
            )
        }

        findViewById<LinearLayout>(R.id.cardGame2).setOnClickListener {
            abrirFichaTecnica(
                titulo = "Mario Kart 8 Deluxe",
                plataforma = "Switch",
                tipo = "Intercambio",
                estado = "Precintado",
                dueno = "Laura_Nintendo",
                valoracion = "5",
                descripcion = "Cartucho original en perfecto funcionamiento con su caja."
            )
        }

        findViewById<LinearLayout>(R.id.cardGame3).setOnClickListener {
            abrirFichaTecnica(
                titulo = "Halo Infinite",
                plataforma = "Xbox",
                tipo = "Préstamo",
                estado = "Buen estado",
                dueno = "Alex_Xbox",
                valoracion = "4.8",
                descripcion = "Juego de Xbox Series X/One listo para envío inmediato."
            )
        }

        // 5. Barra de Navegación inferior
        findViewById<ImageButton>(R.id.navExplore).setOnClickListener { }
        findViewById<ImageButton>(R.id.navPublish).setOnClickListener {
            startActivity(Intent(this, PublicarActivity::class.java))
        }
        findViewById<ImageButton>(R.id.navShipments).setOnClickListener { }
        findViewById<ImageButton>(R.id.navProfile).setOnClickListener { }
    }

    // Abre la pantalla de Ficha Técnica pasando todos los datos del juego pulsado
    private fun abrirFichaTecnica(
        titulo: String,
        plataforma: String,
        tipo: String,
        estado: String,
        dueno: String,
        valoracion: String,
        descripcion: String
    ) {
        val intent = Intent(this, FichaTecnicaActivity::class.java).apply {
            putExtra("TITULO", titulo)
            putExtra("PLATAFORMA", plataforma)
            putExtra("TIPO", tipo)
            putExtra("ESTADO", estado)
            putExtra("DUENO", dueno)
            putExtra("VALORACION", valoracion)
            putExtra("DESCRIPCION", descripcion)
        }
        startActivity(intent)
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

    // Comprueba qué tarjetas cumplen con la categoría, la consola seleccionada y lo escrito en el buscador
    private fun filtrarJuegos() {
        val mostrarJuego1 = (categoriaActual == "TODOS" || categoriaActual == "ALQUILER") &&
                (consolaActual == "TODAS" || consolaActual == "PLAYSTATION") &&
                "call of duty: modern warfare 4".contains(textoBusqueda)
        findViewById<LinearLayout>(R.id.cardGame1).visibility = if (mostrarJuego1) View.VISIBLE else View.GONE

        val mostrarJuego2 = (categoriaActual == "TODOS" || categoriaActual == "INTERCAMBIO") &&
                (consolaActual == "TODAS" || consolaActual == "NINTENDO") &&
                "mario kart 8 deluxe".contains(textoBusqueda)
        findViewById<LinearLayout>(R.id.cardGame2).visibility = if (mostrarJuego2) View.VISIBLE else View.GONE

        val mostrarJuego3 = (categoriaActual == "TODOS" || categoriaActual == "PRESTAMO") &&
                (consolaActual == "TODAS" || consolaActual == "XBOX") &&
                "halo infinite".contains(textoBusqueda)
        findViewById<LinearLayout>(R.id.cardGame3).visibility = if (mostrarJuego3) View.VISIBLE else View.GONE
    }
}