// ==========================================================================
// ARCHIVO: MainActivity.kt
// QUÉ ES: la PANTALLA DE INICIO y del CATÁLOGO. Es la primera que se abre al
// pulsar el icono de la app (así lo dice el AndroidManifest.xml).
// QUÉ SE VE: cabecera (logo, chats, ajustes, Invitado/avatar), buscador,
// filtro de consolas, pestañas (Todos, Intercambio, Alquiler, Préstamo),
// la lista de juegos y la barra inferior.
// SU DISEÑO ESTÁ EN: res/layout/activity_main.xml
// ==========================================================================
package com.example.rulajuego

// IMPORTS: herramientas de Android (Intent, colores, vistas, diálogos...)
// y nuestras propias pantallas/clases a las que saltamos desde aquí.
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

// "class MainActivity : AppCompatActivity()" = esta clase ES una pantalla de Android
// (hereda todo lo que sabe hacer una pantalla: abrirse, cerrarse, mostrar vistas...).
class MainActivity : AppCompatActivity() {
    // VARIABLES DE LA PANTALLA ("var" = pueden cambiar de valor):
    // consolaActual = qué consola se ha elegido en el filtro ("TODAS", "PLAYSTATION", "XBOX" o "NINTENDO").
    private var consolaActual = "TODAS"

    // textoBusqueda = lo que el usuario ha escrito en el buscador (en minúsculas).
    private var textoBusqueda = ""

    // listaJuegos = el objeto que se encarga de la lista de juegos (ver catalogo/ListaJuegos.kt).
    // "lateinit" = se rellenará más tarde (en onCreate), pero nunca estará vacía cuando se use.
    private lateinit var listaJuegos: ListaJuegos

    // onCreate = se ejecuta UNA vez, cuando se crea la pantalla.
    // Aquí conectamos el diseño y decimos qué hace cada botón.
    // "override" = reescribimos una función que ya existe en AppCompatActivity.
    override fun onCreate(savedInstanceState: Bundle?) {
        // Primero dejamos que Android haga su parte (obligatorio).
        super.onCreate(savedInstanceState)

        // Conectamos este código con su diseño: res/layout/activity_main.xml.
        setContentView(R.layout.activity_main)

        // LOGIN AL ABRIR LA APP:
        // - savedInstanceState == null -> es la primera vez que se crea la pantalla
        //   (no es un giro de pantalla ni una recreación).
        // - !Sesion.estaLogueado(this) -> NO hay sesión ("!" significa "no").
        // Si se cumplen las dos, abrimos el login encima. Al cerrarlo se vuelve aquí.
        if (savedInstanceState == null && !Sesion.estaLogueado(this)) {
            Sesion.abrirLogin(this)
        }

        // Creamos la lista de juegos:
        // - this = esta pantalla
        // - rvJuegos = la lista (RecyclerView) del diseño
        // - tvVacio = el texto que sale si no hay juegos
        // - null = sin filtro de modalidad (se ven TODOS los juegos)
        listaJuegos = ListaJuegos(this, findViewById(R.id.rvJuegos), findViewById(R.id.tvVacio), null)

        // PESTAÑAS:
        // findViewById busca una vista del diseño por su id; setOnClickListener dice qué hacer al pulsarla.
        // "Todos" solo se marca a sí misma (ya estamos viendo todos los juegos).
        findViewById<TextView>(R.id.tabAll).setOnClickListener { cambiarCategoria(R.id.tabAll) }

        // Al abrir la pantalla, marcamos "Todos" en turquesa.
        cambiarCategoria(R.id.tabAll)

        // "Intercambio" abre su propia pantalla (IntercambioActivity).
        findViewById<TextView>(R.id.tabSwap).setOnClickListener {
            startActivity(Intent(this, IntercambioActivity::class.java))
        }

        // "Alquiler" abre AlquilerActivity.
        findViewById<TextView>(R.id.tabRent).setOnClickListener {
            startActivity(Intent(this, AlquilerActivity::class.java))
        }

        // "Préstamo" abre PrestamoActivity.
        findViewById<TextView>(R.id.tabLoan).setOnClickListener {
            startActivity(Intent(this, PrestamoActivity::class.java))
        }

        // BUSCADOR EN TIEMPO REAL: este bloque se ejecuta CADA VEZ que cambia una letra.
        findViewById<EditText>(R.id.etSearch).addTextChangedListener { texto ->
            // Guardamos el texto sin espacios a los lados (trim) y en minúsculas (lowercase),
            // para que "HALO" y "halo" encuentren lo mismo.
            textoBusqueda = texto.toString().trim().lowercase()

            // Y volvemos a filtrar la lista.
            filtrarJuegos()
        }

        // BOTONES DE LA CABECERA:
        // Botón de mensajes -> abre la lista de chats.
        findViewById<ImageButton>(R.id.btnChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }

        // Botón de engranaje -> abre Ajustes.
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // Botón dorado "Invitado" -> abre el login.
        findViewById<TextView>(R.id.btnGuest).setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // Al tocar el avatar (cuando hay sesión) sale un diálogo para cerrar sesión.
        findViewById<TextView>(R.id.tvUserAvatar).setOnClickListener {
            // AlertDialog.Builder = el "constructor" de una ventanita de diálogo.
            // setTitle = título; setMessage = texto; setPositiveButton/NegativeButton = botones; show() = mostrarla.
            // "${...}" mete el valor de una variable dentro de un texto.
            AlertDialog.Builder(this)
                .setTitle("Sesión de ${Sesion.nombreUsuario(this)}")
                .setMessage("¿Quieres cerrar sesión?")

                // Si pulsa "Cerrar sesión": cerramos la sesión y repintamos la cabecera (vuelve "Invitado").
                // "_, _" = dos datos que nos da Android y que no necesitamos.
                .setPositiveButton("Cerrar sesión") { _, _ ->
                    Sesion.cerrarSesion(this)
                    actualizarCabecera()
                }

                // "Cancelar" con null = solo cierra el diálogo.
                .setNegativeButton("Cancelar", null)
                .show()
        }

        // DESPLEGABLE DE CONSOLAS ("Consolas ⌄"):
        // Primero guardamos el botón en una variable para usarlo varias veces.
        val btnConsoles = findViewById<TextView>(R.id.btnConsoles)

        // Al pulsarlo creamos y mostramos un menú flotante.
        btnConsoles.setOnClickListener { vista ->
            // Las opciones del menú, en orden.
            val opciones = listOf("Todas", "PlayStation", "Xbox", "Nintendo")

            // ListPopupWindow = una lista flotante que aparece pegada a un botón.
            // anchorView = a qué botón se pega; width = ancho; verticalOffset = separación hacia abajo.
            val popupConsolas = ListPopupWindow(this)
            popupConsolas.anchorView = vista
            popupConsolas.width = 420
            popupConsolas.verticalOffset = 12

            // Creamos por código un fondo oscuro con esquinas redondeadas para el menú.
            // "apply { }" = configurar el objeto recién creado.
            val fondoMenu = GradientDrawable().apply {
                setColor(ContextCompat.getColor(this@MainActivity, R.color.rula_superficie_oscuro))
                cornerRadius = 32f
            }

            // Ponemos ese fondo al menú.
            popupConsolas.setBackgroundDrawable(fondoMenu)

            // El "adaptador" dice cómo se pinta cada fila del menú.
            // ArrayAdapter ya sabe pintar textos; con "object :" creamos uno a medida
            // para cambiar el color y la negrita de la opción elegida.
            // android.R.layout.simple_list_item_1 = diseño de fila sencillo que trae Android.
            val adaptador = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, opciones) {
                // getView = se llama para pintar cada fila ("position" = número de fila, empezando en 0).
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    // Pedimos la fila normal y la tratamos como TextView ("as" = convertir de tipo).
                    val fila = super.getView(position, convertView, parent) as TextView
                    val textoOpcion = opciones[position]

                    // ¿Es esta la consola elegida ahora? (comparamos en mayúsculas).
                    val estaSeleccionada = consolaActual == textoOpcion.uppercase()

                    // Tamaño de letra 14 y márgenes interiores (izquierda, arriba, derecha, abajo).
                    fila.textSize = 14f
                    fila.setPadding(36, 24, 36, 24)

                    // Color: turquesa si es la elegida; claro si no.
                    fila.setTextColor(
                        ContextCompat.getColor(
                            this@MainActivity,
                            if (estaSeleccionada) R.color.rula_turquesa else R.color.rula_fondo_claro
                        )
                    )

                    // Negrita si es la elegida; normal si no.
                    fila.setTypeface(null, if (estaSeleccionada) Typeface.BOLD else Typeface.NORMAL)

                    // Devolvemos la fila ya pintada.
                    return fila
                }
            }

            // Le damos el adaptador al menú.
            popupConsolas.setAdapter(adaptador)

            // Qué pasa al tocar una opción ("position" = cuál se ha tocado).
            popupConsolas.setOnItemClickListener { _, _, position, _ ->
                // 1) Sacamos el texto de la opción tocada.
                val seleccion = opciones[position]

                // 2) La guardamos en mayúsculas.
                consolaActual = seleccion.uppercase()

                // 3) Cambiamos el texto del botón ("PlayStation ⌄"...).
                btnConsoles.text = if (seleccion == "Todas") "Consolas ⌄" else "$seleccion ⌄"

                // 4) Filtramos la lista y 5) cerramos el menú.
                filtrarJuegos()
                popupConsolas.dismiss()
            }

            // Mostramos el menú.
            popupConsolas.show()
        }

        // BARRA INFERIOR: todo lo hace Navegacion.kt.
        // Le decimos que estamos en la pestaña "Explorar".
        Navegacion.configurar(this, R.id.navExplore)
    }

    // onResume = se ejecuta CADA VEZ que esta pantalla vuelve a verse
    // (al abrirla y al volver de otra pantalla, por ejemplo del login).
    override fun onResume() {
        super.onResume()

        // Repintamos "Invitado" o el avatar, por si acabamos de iniciar o cerrar sesión.
        actualizarCabecera()

        // Comprobamos si la cuenta está suspendida/expulsada y si ha aceptado los términos.
        // (ver seguridad/EstadoCuenta.kt)
        com.example.rulajuego.seguridad.EstadoCuenta.comprobar(this)
    }

    // Muestra el botón "Invitado" o el avatar según haya sesión o no.
    private fun actualizarCabecera() {
        // Si hay sesión cogemos el nombre; si no, texto vacío.
        val nombreUsuario = if (Sesion.estaLogueado(this)) Sesion.nombreUsuario(this) else ""

        // Buscamos las dos vistas de la cabecera.
        val btnGuest = findViewById<TextView>(R.id.btnGuest)
        val tvUserAvatar = findViewById<TextView>(R.id.tvUserAvatar)

        // CON SESIÓN: ocultamos "Invitado" (GONE = oculto y sin ocupar sitio),
        // mostramos el avatar (VISIBLE) y lo pintamos con la foto o la inicial.
        if (nombreUsuario.isNotEmpty()) {
            btnGuest.visibility = View.GONE
            tvUserAvatar.visibility = View.VISIBLE
            Sesion.ponerAvatar(tvUserAvatar)

        // SIN SESIÓN: al revés.
        } else {
            btnGuest.visibility = View.VISIBLE
            tvUserAvatar.visibility = View.GONE
        }
    }

    // Pinta la pestaña pulsada en turquesa y las demás en oscuro.
    private fun cambiarCategoria(idPestanaPulsada: Int) {
        // Los ids de las 4 pestañas.
        val listaPestanas = listOf(R.id.tabAll, R.id.tabSwap, R.id.tabRent, R.id.tabLoan)

        // Recorremos las 4 pestañas una a una.
        for (id in listaPestanas) {
            findViewById<TextView>(id).apply {
                // La pulsada: fondo turquesa (res/drawable/borde_redondo_turquesa.xml) y texto claro.
                if (id == idPestanaPulsada) {
                    setBackgroundResource(R.drawable.borde_redondo_turquesa)
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.rula_fondo_claro))

                // Las demás: fondo oscuro y texto gris.
                } else {
                    setBackgroundResource(R.drawable.borde_redondo_oscuro)
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.rula_gris_mando))
                }
            }
        }

        // Al final, refrescamos la lista.
        filtrarJuegos()
    }

    // onStart = la pantalla empieza a verse: EMPEZAMOS a escuchar los juegos de Firestore
    // (se actualizan solos si alguien publica o borra un juego).
    override fun onStart() {
        super.onStart()
        listaJuegos.empezar()
    }

    // onStop = la pantalla deja de verse: DEJAMOS de escuchar, para no gastar datos ni batería.
    override fun onStop() {
        super.onStop()
        listaJuegos.parar()
    }

    // Pasa a la lista la consola elegida y el texto buscado para que se filtre.
    private fun filtrarJuegos() {
        listaJuegos.filtrar(consolaActual, textoBusqueda)
    }
}
