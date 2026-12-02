package com.example.rulajuego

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

    // Se ejecuta una sola vez al abrir esta pantalla por primera vez
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Conecta este archivo Kotlin con tu diseño visual (activity_main.xml)
        setContentView(R.layout.activity_main)

        // 1. FILTROS DE CATEGORÍA
        // Solo 'Todos' está activo en esta pantalla; el resto de pestañas las gestiona otro compañero
        findViewById<TextView>(R.id.tabAll).setOnClickListener { cambiarCategoria("TODOS", R.id.tabAll) }
        cambiarCategoria("TODOS", R.id.tabAll)

        // Al pulsar Intercambio, Alquiler o Préstamo no lleva a ningún sitio ni cambia la vista actual
        findViewById<TextView>(R.id.tabSwap).setOnClickListener { }
        findViewById<TextView>(R.id.tabRent).setOnClickListener { }
        findViewById<TextView>(R.id.tabLoan).setOnClickListener { }

        // 2. BUSCADOR EN TIEMPO REAL
        // Detecta cada letra que escribes o borras en la barra de búsqueda
        findViewById<EditText>(R.id.etSearch).addTextChangedListener { texto ->
            // Guarda lo escrito en minúsculas y sin espacios sobrantes a los lados
            textoBusqueda = texto.toString().trim().lowercase()
            // Vuelve a comprobar qué juegos deben verse según lo escrito
            filtrarJuegos()
        }

        // 3. BOTONES SUPERIORES (Chat, Ajustes y Desplegable de Consolas)
        // Muestra un mensaje flotante abajo (Toast) al pulsar Chat o Ajustes
        findViewById<ImageButton>(R.id.btnChat).setOnClickListener {
            Toast.makeText(this, "Abriendo Chat...", Toast.LENGTH_SHORT).show()
        }
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            Toast.makeText(this, "Abriendo Ajustes...", Toast.LENGTH_SHORT).show()
        }

        // Referencia al botón desplegable de consolas
        val btnConsoles = findViewById<TextView>(R.id.btnConsoles)

        // Al pulsar el botón de consolas, abre un desplegable personalizado con los colores de RulaJuego
        btnConsoles.setOnClickListener { vista ->
            val opciones = listOf("Todas", "PlayStation", "Xbox", "Nintendo")

            // Crea la ventana desplegable anclada justo debajo del botón
            val popupConsolas = ListPopupWindow(this)
            popupConsolas.anchorView = vista
            popupConsolas.width = 420 // Ancho cómodo en píxeles para que quepa bien "PlayStation"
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

        // 4. TARJETAS DE LOS JUEGOS
        // Detecta cuando el usuario toca cualquiera de las 3 tarjetas de juegos
        findViewById<LinearLayout>(R.id.cardGame1).setOnClickListener {
            Toast.makeText(this, "Ficha: God of War Ragnarök", Toast.LENGTH_SHORT).show()
        }
        findViewById<LinearLayout>(R.id.cardGame2).setOnClickListener {
            Toast.makeText(this, "Ficha: The Legend of Zelda: Tears of the Kingdom", Toast.LENGTH_SHORT).show()
        }
        findViewById<LinearLayout>(R.id.cardGame3).setOnClickListener {
            Toast.makeText(this, "Ficha: Halo Infinite", Toast.LENGTH_SHORT).show()
        }

        // 5. BARRA DE NAVEGACIÓN INFERIOR
        // Botones del menú de abajo para moverse entre pantallas
        findViewById<TextView>(R.id.navExplore).setOnClickListener {
            Toast.makeText(this, "Ya estás en Explorar", Toast.LENGTH_SHORT).show()
        }
        findViewById<TextView>(R.id.navPublish).setOnClickListener {
            Toast.makeText(this, "Ir a Publicar", Toast.LENGTH_SHORT).show()
        }
        findViewById<TextView>(R.id.navShipments).setOnClickListener {
            Toast.makeText(this, "Ir a Envíos", Toast.LENGTH_SHORT).show()
        }
        findViewById<TextView>(R.id.navProfile).setOnClickListener {
            Toast.makeText(this, "Ir a Perfil", Toast.LENGTH_SHORT).show()
        }
    }

    // Se ejecuta cada vez que la pantalla aparece o vuelves a ella desde otra pantalla (como el Registro)
    override fun onResume() {
        super.onResume()
        // Abre la memoria compartida 'RulaJuegoPrefs' donde el registro guarda el nombre
        val preferencias = getSharedPreferences("RulaJuegoPrefs", MODE_PRIVATE)
        // Lee el nombre guardado; si todavía no existe, devuelve vacío ("")
        val nombreUsuario = preferencias.getString("NOMBRE_USUARIO", "") ?: ""

        // Si hay un nombre guardado, coge su primera letra en mayúscula; si no, pone una "S"
        findViewById<TextView>(R.id.tvUserAvatar).text =
            if (nombreUsuario.isNotEmpty()) nombreUsuario.first().uppercase() else "S"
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
        // Tarjeta 1: God of War (es de tipo ALQUILER y de PLAYSTATION)
        val mostrarJuego1 = (categoriaActual == "TODOS" || categoriaActual == "ALQUILER") &&
                (consolaActual == "TODAS" || consolaActual == "PLAYSTATION") &&
                "god of war ragnarök".contains(textoBusqueda)
        // Si cumple las tres condiciones se muestra (VISIBLE), si no se oculta (GONE)
        findViewById<LinearLayout>(R.id.cardGame1).visibility = if (mostrarJuego1) View.VISIBLE else View.GONE

        // Tarjeta 2: Zelda (es de tipo INTERCAMBIO y de NINTENDO)
        val mostrarJuego2 = (categoriaActual == "TODOS" || categoriaActual == "INTERCAMBIO") &&
                (consolaActual == "TODAS" || consolaActual == "NINTENDO") &&
                "the legend of zelda: tears of the kingdom".contains(textoBusqueda)
        findViewById<LinearLayout>(R.id.cardGame2).visibility = if (mostrarJuego2) View.VISIBLE else View.GONE

        // Tarjeta 3: Halo Infinite (es de tipo PRESTAMO y de XBOX)
        val mostrarJuego3 = (categoriaActual == "TODOS" || categoriaActual == "PRESTAMO") &&
                (consolaActual == "TODAS" || consolaActual == "XBOX") &&
                "halo infinite".contains(textoBusqueda)
        findViewById<LinearLayout>(R.id.cardGame3).visibility = if (mostrarJuego3) View.VISIBLE else View.GONE
    }
}