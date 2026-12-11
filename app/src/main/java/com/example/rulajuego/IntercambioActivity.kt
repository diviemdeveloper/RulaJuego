// ==========================================================================
// ARCHIVO: IntercambioActivity.kt
// QUÉ ES: la pantalla del catálogo filtrada SOLO por juegos de INTERCAMBIO.
// Se abre desde la pestaña "Intercambio" de la pantalla de inicio.
// Es casi igual que MainActivity (inicio). Hay tres pantallas gemelas:
// AlquilerActivity, IntercambioActivity y PrestamoActivity; solo cambian
// el diseño que cargan, la modalidad que muestran y a qué pestañas saltan.
// SU DISEÑO ESTÁ EN: res/layout/activity_intercambio.xml
// ==========================================================================
package com.example.rulajuego

// IMPORTS: herramientas de Android (vistas, ventanas flotantes, márgenes del sistema)
// y nuestras clases (pantallas de chats y ajustes, y la lista de juegos).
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

// Esta clase es una pantalla (hereda de AppCompatActivity).
class IntercambioActivity : AppCompatActivity() {
    // consolaActual = consola elegida en el filtro ("Todas", "Xbox", "PlayStation" o "Nintendo").
    private var consolaActual = "Todas"

    // textoBusqueda = lo escrito en el buscador.
    private var textoBusqueda = ""

    // listaJuegos = el objeto que gestiona la lista de juegos (catalogo/ListaJuegos.kt).
    private lateinit var listaJuegos: ListaJuegos

    // onCreate = se ejecuta una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // La app se dibuja de borde a borde, también por debajo de la barra de estado
        // (la hora y la batería) y de la barra de gestos de abajo.
        enableEdgeToEdge()

        // Conectamos con el diseño activity_intercambio.xml.
        setContentView(R.layout.activity_intercambio)

        // Como dibujamos de borde a borde, añadimos un margen interior (padding) del
        // tamaño de las barras del sistema para que nada quede tapado.
        // "insets" = las medidas de esas barras; "systemBars" = barra de estado + barra de navegación.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Creamos la lista de juegos con el filtro "intercambio": solo se verán esos juegos.
        listaJuegos = ListaJuegos(this, findViewById(R.id.rvJuegos), findViewById(R.id.tvVacio), "intercambio")

        // CABECERA (igual que en el inicio):
        // mensajes -> lista de chats.
        findViewById<ImageButton>(R.id.btnChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }

        // engranaje -> Ajustes.
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // "Invitado" -> login.
        findViewById<TextView>(R.id.btnGuest).setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // PESTAÑAS:
        // "Todos" cierra esta pantalla (finish) y así volvemos al inicio, que muestra todos.
        findViewById<TextView>(R.id.tabAll).setOnClickListener { finish() }

        // Las otras pestañas abren su pantalla y cierran esta, para no ir apilando pantallas.
        findViewById<TextView>(R.id.tabRent).setOnClickListener {
            startActivity(Intent(this, AlquilerActivity::class.java))
            finish()
        }
        findViewById<TextView>(R.id.tabLoan).setOnClickListener {
            startActivity(Intent(this, PrestamoActivity::class.java))
            finish()
        }

        // BUSCADOR EN TIEMPO REAL: se ejecuta con cada letra que se escribe o se borra.
        // Guardamos el texto en minúsculas y sin espacios a los lados, y filtramos.
        findViewById<EditText>(R.id.etSearch).addTextChangedListener { texto ->
            textoBusqueda = texto.toString().trim().lowercase()
            filtrarJuegos()
        }

        // DESPLEGABLE DE CONSOLAS:
        // btnConsolas = el botón "Consolas ⌄"; tvConsolasSeleccionada = su texto.
        val btnConsolas = findViewById<LinearLayout>(R.id.btnConsolas)
        val tvConsolasSeleccionada = findViewById<TextView>(R.id.tvConsolasSeleccionada)

        // Al pulsar el botón...
        btnConsolas.setOnClickListener { view ->
            // 1) "Inflamos" (convertimos el XML en vistas de verdad) el menú res/layout/popup_consolas.xml.
            val popupView = layoutInflater.inflate(R.layout.popup_consolas, null)

            // 2) Lo metemos en una ventana flotante (PopupWindow):
            // WRAP_CONTENT = del tamaño justo de su contenido; true = se cierra al tocar fuera.
            val popupWindow = PopupWindow(
                popupView,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
            )

            // Sombra de la ventana flotante.
            popupWindow.elevation = 12f

            // 3) Emparejamos cada opción del menú (su TextView) con el nombre de su consola.
            val opciones = listOf(
                popupView.findViewById<TextView>(R.id.optTodas) to "Todas",
                popupView.findViewById<TextView>(R.id.optXbox) to "Xbox",
                popupView.findViewById<TextView>(R.id.optPlayStation) to "PlayStation",
                popupView.findViewById<TextView>(R.id.optNintendo) to "Nintendo"
            )

            // 4) Recorremos las 4 opciones:
            opciones.forEach { (textView, nombre) ->
                // La opción elegida ahora: fondo turquesa y texto claro.
                if (nombre == consolaActual) {
                    textView.setBackgroundResource(R.drawable.borde_redondo_turquesa)
                    textView.setTextColor(ContextCompat.getColor(this, R.color.rula_fondo_claro))

                // Las demás: sin fondo (null) y texto gris.
                } else {
                    textView.background = null
                    textView.setTextColor(ContextCompat.getColor(this, R.color.rula_gris_mando))
                }

                // Al tocar una opción: la guardamos, cambiamos el texto del botón,
                // filtramos la lista y cerramos el menú (dismiss).
                textView.setOnClickListener {
                    consolaActual = nombre
                    tvConsolasSeleccionada.text = if (nombre == "Todas") "Consolas ⌄" else "$nombre ⌄"
                    filtrarJuegos()
                    popupWindow.dismiss()
                }
            }

            // 5) Mostramos el menú debajo del botón (-40 = un poco a la izquierda, 12 = un poco más abajo).
            popupWindow.showAsDropDown(view, -40, 12)
        }

        // BARRA INFERIOR (Navegacion.kt). Sin pestaña marcada: esta pantalla no es ninguna de las 4.
        Navegacion.configurar(this)
    }

    // onResume = cada vez que la pantalla vuelve a verse (por ejemplo, al volver del login).
    // Mostramos "Invitado" si no hay sesión, o el avatar si la hay.
    override fun onResume() {
        super.onResume()
        val logueado = Sesion.estaLogueado(this)
        findViewById<TextView>(R.id.btnGuest).visibility = if (logueado) View.GONE else View.VISIBLE

        // "apply { }" = trabajar con esa vista; dentro, "this" es la propia vista.
        // Si hay sesión la mostramos y la pintamos con la foto o la inicial.
        findViewById<TextView>(R.id.tvUserAvatar).apply {
            visibility = if (logueado) View.VISIBLE else View.GONE
            if (logueado) Sesion.ponerAvatar(this)
        }
    }

    // La pantalla empieza a verse: empezamos a escuchar los juegos en Firestore.
    override fun onStart() {
        super.onStart()
        listaJuegos.empezar()
    }

    // La pantalla deja de verse: dejamos de escuchar (ahorra datos y batería).
    override fun onStop() {
        super.onStop()
        listaJuegos.parar()
    }

    // Pasa a la lista la consola y el texto para que se filtre.
    private fun filtrarJuegos() {
        listaJuegos.filtrar(consolaActual, textoBusqueda)
    }
}
