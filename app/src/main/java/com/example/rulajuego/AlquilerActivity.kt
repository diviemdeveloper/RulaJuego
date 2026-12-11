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
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.ajustes.AjustesActivity
import com.example.rulajuego.chat.ChatsListActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import com.example.rulajuego.catalogo.ListaJuegos

// Pantalla que muestra el catálogo de juegos disponibles en modalidad de alquiler
class AlquilerActivity : AppCompatActivity() {
    // Almacena la consola seleccionada actualmente en el filtro
    private var consolaActual = "Todas"

    // Almacena el texto introducido en el buscador
    private var textoBusqueda = ""

    // Gestiona la carga y el filtrado de la lista de juegos
    private lateinit var listaJuegos: ListaJuegos

    // Inicializa la pantalla de alquiler y configura sus vistas y eventos
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Activa el modo de pantalla completa de borde a borde
        enableEdgeToEdge()

        // Carga el diseño visual de la pantalla de alquiler
        setContentView(R.layout.activity_alquiler)

        // Ajusta los márgenes interiores para evitar solapamientos con las barras del sistema
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Inicializa la lista de juegos filtrada exclusivamente por categoría alquiler
        listaJuegos = ListaJuegos(this, findViewById(R.id.rvJuegos), findViewById(R.id.tvVacio), "alquiler")

        // Abre la lista de chats al pulsar el botón de mensajes
        findViewById<ImageButton>(R.id.btnChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }

        // Abre la pantalla de ajustes al pulsar el botón de engranaje
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // Abre el inicio de sesión al pulsar el botón Invitado
        findViewById<TextView>(R.id.btnGuest).setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // Cierra esta pantalla para volver al catálogo general al pulsar Todos
        findViewById<TextView>(R.id.tabAll).setOnClickListener { finish() }

        // Abre la pantalla de intercambio y cierra la actual
        findViewById<TextView>(R.id.tabSwap).setOnClickListener {
            startActivity(Intent(this, IntercambioActivity::class.java))
            finish()
        }

        // Abre la pantalla de préstamo y cierra la actual
        findViewById<TextView>(R.id.tabLoan).setOnClickListener {
            startActivity(Intent(this, PrestamoActivity::class.java))
            finish()
        }

        // Filtra los juegos en tiempo real según el texto escrito en el buscador
        findViewById<EditText>(R.id.etSearch).addTextChangedListener { texto ->
            textoBusqueda = texto.toString().trim().lowercase()
            filtrarJuegos()
        }

        // Obtiene las referencias del botón desplegable de consolas y su etiqueta de texto
        val btnConsolas = findViewById<LinearLayout>(R.id.btnConsolas)
        val tvConsolasSeleccionada = findViewById<TextView>(R.id.tvConsolasSeleccionada)

        // Muestra un menú desplegable personalizado para filtrar por consola al pulsar el botón
        btnConsolas.setOnClickListener { view ->
            // Convierte el diseño XML del menú desplegable en una vista
            val popupView = layoutInflater.inflate(R.layout.popup_consolas, null)

            // Crea la ventana flotante ajustada al tamaño de su contenido
            val popupWindow = PopupWindow(
                popupView,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
            )

            // Asigna elevación para proyectar sombra bajo el menú flotante
            popupWindow.elevation = 12f

            // Asocia cada vista de opción del menú con el nombre de su consola
            val opciones = listOf(
                popupView.findViewById<TextView>(R.id.optTodas) to "Todas",
                popupView.findViewById<TextView>(R.id.optXbox) to "Xbox",
                popupView.findViewById<TextView>(R.id.optPlayStation) to "PlayStation",
                popupView.findViewById<TextView>(R.id.optNintendo) to "Nintendo"
            )

            // Configura el aspecto visual y la acción al pulsar cada opción del menú
            opciones.forEach { (textView, nombre) ->
                // Resalta en turquesa la opción seleccionada actualmente
                if (nombre == consolaActual) {
                    textView.setBackgroundResource(R.drawable.borde_redondo_turquesa)
                    textView.setTextColor(ContextCompat.getColor(this, R.color.rula_fondo_claro))

                    // Deja sin fondo y con texto gris las opciones no seleccionadas
                } else {
                    textView.background = null
                    textView.setTextColor(ContextCompat.getColor(this, R.color.rula_gris_mando))
                }

                // Actualiza el filtro de consola, refresca la lista y cierra el menú al elegir una opción
                textView.setOnClickListener {
                    consolaActual = nombre
                    tvConsolasSeleccionada.text = if (nombre == "Todas") "Consolas ⌄" else "$nombre ⌄"
                    filtrarJuegos()
                    popupWindow.dismiss()
                }
            }

            // Despliega la ventana flotante debajo del botón de consolas
            popupWindow.showAsDropDown(view, -40, 12)
        }

        // Configura la barra de navegación inferior sin ninguna pestaña marcada como activa
        Navegacion.configurar(this)
    }

    // Actualiza la visibilidad del botón Invitado y del avatar cada vez que la pantalla vuelve a primer plano
    override fun onResume() {
        super.onResume()
        val logueado = Sesion.estaLogueado(this)
        findViewById<TextView>(R.id.btnGuest).visibility = if (logueado) View.GONE else View.VISIBLE

        // Muestra el avatar y carga su foto o inicial si el usuario tiene sesión iniciada
        findViewById<TextView>(R.id.tvUserAvatar).apply {
            visibility = if (logueado) View.VISIBLE else View.GONE
            if (logueado) Sesion.ponerAvatar(this)
        }
    }

    // Inicia la escucha en tiempo real de los juegos en Firestore al hacerse visible la pantalla
    override fun onStart() {
        super.onStart()
        listaJuegos.empezar()
    }

    // Detiene la escucha de datos en tiempo real al ocultarse la pantalla para ahorrar recursos
    override fun onStop() {
        super.onStop()
        listaJuegos.parar()
    }

    // Filtra la lista de juegos aplicando la consola seleccionada y el texto de búsqueda actual
    private fun filtrarJuegos() {
        listaJuegos.filtrar(consolaActual, textoBusqueda)
    }
}