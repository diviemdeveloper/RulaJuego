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
import android.widget.ListPopupWindow
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.ajustes.AjustesActivity
import com.example.rulajuego.chat.ChatsListActivity
import androidx.core.widget.addTextChangedListener
import com.example.rulajuego.catalogo.ListaJuegos

class MainActivity : AppCompatActivity() {
    // esto lo que hace es que consola se elige sale en todas siempre
    private var consolaActual = "TODAS"

    // textoBusqueda lo que el usuario ha escrito en el buscador
    private var textoBusqueda = ""

    // listaJuegos el objeto que se encarga de la lista de juegos
    // lateinit se rellenará más tarde pero nunca estará vacía cuando se use
    private lateinit var listaJuegos: ListaJuegos

    // onCreate se ejecuta una sola vez cuando se crea la pantalla.
    // Aquí conectamos el diseño y decimos qué hace cada botón
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Si es la primera carga y no hay sesión iniciada abre la pantalla de login
        if (savedInstanceState == null && !Sesion.estaLogueado(this)) {
            Sesion.abrirLogin(this)
        }
        // Inicializa el listado de juegos conectando el RecyclerView y el texto de lista vacía sin filtros
        listaJuegos = ListaJuegos(this, findViewById(R.id.rvJuegos), findViewById(R.id.tvVacio), null)

        // Cambia la categoría activa a Todos al pulsar su pestaña
        findViewById<TextView>(R.id.tabAll).setOnClickListener { cambiarCategoria(R.id.tabAll) }

        // Selecciona por defecto la pestaña Todos al abrir la pantalla
        cambiarCategoria(R.id.tabAll)

        // Abre la pantalla de Intercambio al pulsar su pestaña
        findViewById<TextView>(R.id.tabSwap).setOnClickListener {
            startActivity(Intent(this, IntercambioActivity::class.java))
        }

        // Abre la pantalla de Alquiler al pulsar su pestaña
        findViewById<TextView>(R.id.tabRent).setOnClickListener {
            startActivity(Intent(this, AlquilerActivity::class.java))
        }

        // Abre la pantalla de Préstamo al pulsar su pestaña
        findViewById<TextView>(R.id.tabLoan).setOnClickListener {
            startActivity(Intent(this, PrestamoActivity::class.java))
        }

        // Filtra la lista de juegos en tiempo real según el texto escrito en el buscador
        findViewById<EditText>(R.id.etSearch).addTextChangedListener { texto ->
            textoBusqueda = texto.toString().trim().lowercase()
            filtrarJuegos()
        }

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

        // Muestra un diálogo de confirmación para cerrar sesión al pulsar el avatar del usuario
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

        // Obtiene la referencia del botón desplegable de consolas
        val btnConsoles = findViewById<TextView>(R.id.btnConsoles)

        // Muestra un menú desplegable para filtrar los juegos por consola al pulsar el botón
        btnConsoles.setOnClickListener { vista ->
            // Define las opciones de consolas disponibles en el menú
            val opciones = listOf("Todas", "PlayStation", "Xbox", "Nintendo")

            // Configura la ventana flotante del menú anclada al botón
            val popupConsolas = ListPopupWindow(this)
            popupConsolas.anchorView = vista
            popupConsolas.width = 420
            popupConsolas.verticalOffset = 12

            // Crea un fondo oscuro con esquinas redondeadas para el menú
            val fondoMenu = GradientDrawable().apply {
                setColor(ContextCompat.getColor(this@MainActivity, R.color.rula_superficie_oscuro))
                cornerRadius = 32f
            }

            // Asigna el fondo personalizado al menú flotante
            popupConsolas.setBackgroundDrawable(fondoMenu)

            // Configura el adaptador que personaliza el estilo de cada opción de la lista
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

            // Asocia el adaptador al menú desplegable
            popupConsolas.setAdapter(adaptador)

            // Actualiza la consola seleccionada, filtra la lista y cierra el menú al elegir una opción
            popupConsolas.setOnItemClickListener { _, _, position, _ ->
                val seleccion = opciones[position]
                consolaActual = seleccion.uppercase()
                btnConsoles.text = if (seleccion == "Todas") "Consolas ⌄" else "$seleccion ⌄"
                filtrarJuegos()
                popupConsolas.dismiss()
            }

            // Muestra el menú flotante en pantalla
            popupConsolas.show()
        }

        // Configura la barra de navegación inferior marcando la pestaña Explorar como activa
        Navegacion.configurar(this, R.id.navExplore)
    }

    // Ejecuta las comprobaciones necesarias cada vez que la pantalla vuelve a primer plano
    override fun onResume() {
        super.onResume()

        // Actualiza la cabecera segun el estado actual de la sesión del usuario
        actualizarCabecera()

        // Verifica si la cuenta está activa y si el usuario ha aceptado los términos legales
        com.example.rulajuego.seguridad.EstadoCuenta.comprobar(this)
    }

    // Muestra el botón Invitado o el avatar del usuario según si hay sesión iniciada
    private fun actualizarCabecera() {
        // Obtiene el nombre del usuario si tiene sesión iniciada o cadena vacía si no
        val nombreUsuario = if (Sesion.estaLogueado(this)) Sesion.nombreUsuario(this) else ""

        // Obtiene las referencias del botón Invitado y del avatar en la cabecera
        val btnGuest = findViewById<TextView>(R.id.btnGuest)
        val tvUserAvatar = findViewById<TextView>(R.id.tvUserAvatar)

        // Si hay sesión activa oculta el botón Invitado y muestra el avatar del usuario
        if (nombreUsuario.isNotEmpty()) {
            btnGuest.visibility = View.GONE
            tvUserAvatar.visibility = View.VISIBLE
            Sesion.ponerAvatar(tvUserAvatar)

            // Si no hay sesión activa muestra el botón Invitado y oculta el avatar
        } else {
            btnGuest.visibility = View.VISIBLE
            tvUserAvatar.visibility = View.GONE
        }
    }

    // Pinta la pestaña pulsada en turquesa y las demás en oscuro.

    // Actualiza el estilo visual de las pestañas de categoría y filtra la lista de juegos
    private fun cambiarCategoria(idPestanaPulsada: Int) {
        // Define la lista con los identificadores de las cuatro pestañas de categoría
        val listaPestanas = listOf(R.id.tabAll, R.id.tabSwap, R.id.tabRent, R.id.tabLoan)

        // Recorre cada pestaña para aplicarle el estilo seleccionado o inactivo
        for (id in listaPestanas) {
            findViewById<TextView>(id).apply {
                // Si es la pestaña pulsada le aplica fondo turquesa y texto claro
                if (id == idPestanaPulsada) {
                    setBackgroundResource(R.drawable.borde_redondo_turquesa)
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.rula_fondo_claro))

                    // Si no es la pestaña pulsada le aplica fondo oscuro y texto gris
                } else {
                    setBackgroundResource(R.drawable.borde_redondo_oscuro)
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.rula_gris_mando))
                }
            }
        }

        // Actualiza el listado de juegos según la nueva categoría activa
        filtrarJuegos()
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
