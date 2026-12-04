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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.addTextChangedListener

class MainActivity : AppCompatActivity() {

    // Guardan qué categoría está seleccionada, qué consola se ha filtrado y qué ha escrito el usuario en el buscador
    private var categoriaActual = "TODOS"
    private var consolaActual = "TODAS"
    private var textoBusqueda = ""

    // se ejecuta una sola vez solo al abrir la pantallla
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // conecta el kt con el activity main
        setContentView(R.layout.activity_main)

        // filtros de categorias
        // solo todos de momento esta abierto porque las demas las ha hecho mis compañeros
        findViewById<TextView>(R.id.tabAll).setOnClickListener { cambiarCategoria("TODOS", R.id.tabAll) }
        cambiarCategoria("TODOS", R.id.tabAll)

        // Al pulsar Intercambio, Alquiler o Préstamo no lleva a ningún sitio ni cambia la vista actual ya que
        // lo conectaremos con las de mi compañero
        findViewById<TextView>(R.id.tabSwap).setOnClickListener { }
        findViewById<TextView>(R.id.tabRent).setOnClickListener { }
        findViewById<TextView>(R.id.tabLoan).setOnClickListener { }

        // 2. Buscador en tiempo real
        // Detecta cada letra que escribes o borras en la barra de búsqueda
        findViewById<EditText>(R.id.etSearch).addTextChangedListener { texto ->
            // Guarda lo escrito en minúsculas y sin espacios sobrantes a los lados
            textoBusqueda = texto.toString().trim().lowercase()
            // Vuelve a comprobar qué juegos deben verse según lo escrito
            filtrarJuegos()
        }

        // Botones superiores
        // Muestra un mensaje flotante abajo al pulsar Chat o Ajustes
        findViewById<ImageButton>(R.id.btnChat).setOnClickListener {
            Toast.makeText(this, "Abriendo Chat...", Toast.LENGTH_SHORT).show()
        }
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            Toast.makeText(this, "Abriendo Ajustes...", Toast.LENGTH_SHORT).show()
        }

        // Botón Invitado: redirige a la pantalla de Login
        findViewById<TextView>(R.id.btnGuest).setOnClickListener {
            //val intent = Intent(this, LoginActivity::class.java)
            //startActivity(intent)
        }

        // Referencia al botón desplegable de consolas
        val btnConsoles = findViewById<TextView>(R.id.btnConsoles)

        // Al pulsar el botón de consolas, abre un desplegable personalizado con los colores de RulaJuego
        btnConsoles.setOnClickListener { vista ->
            val opciones = listOf("Todas", "PlayStation", "Xbox", "Nintendo")

            // Crea la ventana desplegable anclada justo debajo del botón
            val popupConsolas = ListPopupWindow(this)
            popupConsolas.anchorView = vista
            popupConsolas.width = 420 // Ancho cómodo en píxeles para que quepa bien la palabra PlayStation
            popupConsolas.verticalOffset = 12 // Pequeña separación respecto al botón

            // Pinta el fondo del desplegable con el color oscuro oficial y esquinas redondeadas
            val fondoMenu = GradientDrawable().apply {
                setColor(ContextCompat.getColor(this@MainActivity, R.color.rula_superficie_oscuro))
                cornerRadius = 32f
            }
            popupConsolas.setBackgroundDrawable(fondoMenu)

            // Adaptador nativo para pintar cada fila con los colores de la app
            val adaptador = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, opciones) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val fila = super.getView(position, convertView, parent) as TextView
                    val textoOpcion = opciones[position]
                    val estaSeleccionada = consolaActual == textoOpcion.uppercase()

                    // Estiliza el tamaño, margen interior y color de texto de cada opción
                    fila.textSize = 14f
                    fila.setPadding(36, 24, 36, 24)
                    fila.setTextColor(
                        ContextCompat.getColor(
                            this@MainActivity,
                            if (estaSeleccionada) R.color.rula_turquesa else R.color.rula_fondo_claro
                        )
                    )
                    // Resalta en negrita la consola que está activa actualmente
                    fila.setTypeface(null, if (estaSeleccionada) Typeface.BOLD else Typeface.NORMAL)
                    return fila
                }
            }

            popupConsolas.setAdapter(adaptador)

            // Detecta qué plataforma pulsa el usuario
            popupConsolas.setOnItemClickListener { _, _, position, _ ->
                val seleccion = opciones[position]

                // Actualiza la consola seleccionada en mayúsculas y cambia el texto del botón
                consolaActual = seleccion.uppercase()
                btnConsoles.text = if (seleccion == "Todas") "Consolas ⌄" else "$seleccion ⌄"

                // Vuelve a filtrar las tarjetas combinando categoría, búsqueda y consola, y cierra el menú
                filtrarJuegos()
                popupConsolas.dismiss()
            }

            // Muestra el menú desplegable en pantalla
            popupConsolas.show()
        }

        // 4. Tarjeta de los Juegos
        // Detecta cuando el usuario toca cualquiera de las 3 tarjetas de juegos
        findViewById<LinearLayout>(R.id.cardGame1).setOnClickListener {
            Toast.makeText(this, "Ficha: Call of Duty: Modern Warfare 4", Toast.LENGTH_SHORT).show()
        }
        findViewById<LinearLayout>(R.id.cardGame2).setOnClickListener {
            Toast.makeText(this, "Ficha: Mario Kart 8 Deluxe", Toast.LENGTH_SHORT).show()
        }
        findViewById<LinearLayout>(R.id.cardGame3).setOnClickListener {
            Toast.makeText(this, "Ficha: Halo Infinite", Toast.LENGTH_SHORT).show()
        }

        // 5. Barra de Navegacion inferior
        // De momento no abren ninguna ventana hasta que las enlacemos más adelante
        findViewById<ImageButton>(R.id.navExplore).setOnClickListener { }
        findViewById<ImageButton>(R.id.navPublish).setOnClickListener { }
        findViewById<ImageButton>(R.id.navShipments).setOnClickListener { }
        findViewById<ImageButton>(R.id.navProfile).setOnClickListener { }
    }

    // Se ejecuta cada vez que la pantalla aparece o vuelves a ella desde otra pantalla
    override fun onResume() {
        super.onResume()
        // Abre la memoria compartida donde el registro guarda el nombre
        val preferencias = getSharedPreferences("RulaJuegoPrefs", MODE_PRIVATE)
        // Lee el nombre guardado; si todavía no existe lo devuelve vacio
        val nombreUsuario = preferencias.getString("NOMBRE_USUARIO", "") ?: ""

        val btnGuest = findViewById<TextView>(R.id.btnGuest)
        val tvUserAvatar = findViewById<TextView>(R.id.tvUserAvatar)

        if (nombreUsuario.isNotEmpty()) {
            // Si ya se ha registrado/logueado, quita el botón dorado y muestra su avatar con la inicial
            btnGuest.visibility = View.GONE
            tvUserAvatar.visibility = View.VISIBLE
            tvUserAvatar.text = nombreUsuario.first().uppercase()
        } else {
            // Si aún no ha iniciado sesión, muestra el botón de Invitado y oculta el avatar
            btnGuest.visibility = View.VISIBLE
            tvUserAvatar.visibility = View.GONE
        }
    }

    // Cambia el color de las pestañas manteniendo sus bordes redondeados XML
    private fun cambiarCategoria(nuevaCategoria: String, idPestanaPulsada: Int) {
        categoriaActual = nuevaCategoria
        // Lista con los IDs de las 4 pestañas de categorías
        val listaPestanas = listOf(R.id.tabAll, R.id.tabSwap, R.id.tabRent, R.id.tabLoan)

        // Recorre las 4 pestañas una por una para pintarlas sin borrar su forma redonda
        for (id in listaPestanas) {
            findViewById<TextView>(id).apply {
                if (id == idPestanaPulsada) {
                    // Si es la que acabas de pulsar, usa el fondo redondo Turquesa Rula con texto claro
                    setBackgroundResource(R.drawable.borde_redondo_turquesa)
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.rula_fondo_claro))
                } else {
                    // Las demás las deja apagadas con el fondo redondo oscuro y texto gris
                    setBackgroundResource(R.drawable.borde_redondo_oscuro)
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.rula_gris_mando))
                }
            }
        }
        // Aplica el filtro para ocultar o mostrar las tarjetas correspondientes
        filtrarJuegos()
    }

    // Comprueba qué tarjetas cumplen con la categoría, la consola seleccionada y lo escrito en el buscador
    private fun filtrarJuegos() {
        // Tarjeta 1: Call of Duty es de tipo play y alquiler
        val mostrarJuego1 = (categoriaActual == "TODOS" || categoriaActual == "ALQUILER") &&
                (consolaActual == "TODAS" || consolaActual == "PLAYSTATION") &&
                "call of duty: modern warfare 4".contains(textoBusqueda)
        // Si cumple las tres condiciones se muestra (VISIBLE), si no se oculta (GONE)
        findViewById<LinearLayout>(R.id.cardGame1).visibility = if (mostrarJuego1) View.VISIBLE else View.GONE

        // Tarjeta 2: Mario Kart es de tipo intercambio y nintendo
        val mostrarJuego2 = (categoriaActual == "TODOS" || categoriaActual == "INTERCAMBIO") &&
                (consolaActual == "TODAS" || consolaActual == "NINTENDO") &&
                "mario kart 8 deluxe".contains(textoBusqueda)
        findViewById<LinearLayout>(R.id.cardGame2).visibility = if (mostrarJuego2) View.VISIBLE else View.GONE

        // Tarjeta 3: Halo Infinite es de tipo prestamo y de XBOX
        val mostrarJuego3 = (categoriaActual == "TODOS" || categoriaActual == "PRESTAMO") &&
                (consolaActual == "TODAS" || consolaActual == "XBOX") &&
                "halo infinite".contains(textoBusqueda)
        findViewById<LinearLayout>(R.id.cardGame3).visibility = if (mostrarJuego3) View.VISIBLE else View.GONE
    }
}