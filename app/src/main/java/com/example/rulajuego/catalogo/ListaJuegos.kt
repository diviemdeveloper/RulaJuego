// ==========================================================================
// ARCHIVO: catalogo/ListaJuegos.kt
// QUÉ ES: una clase de ayuda que junta TODO lo de la lista de juegos:
// la lista (RecyclerView), el adaptador, la escucha de Firestore y los filtros.
// Así el inicio, Alquiler, Intercambio y Préstamo no repiten código.
// CÓMO SE USA en una pantalla:
//   - en onCreate:  ListaJuegos(this, lista, textoVacio, modalidad)
//   - en onStart:   empezar()   -> empieza a escuchar Firestore
//   - en onStop:    parar()     -> deja de escuchar
//   - en el buscador o el filtro de consolas: filtrar(consola, texto)
// ==========================================================================
package com.example.rulajuego.catalogo

// IMPORTS: Intent, vistas, listas, la ficha técnica y el "mando" de una escucha de Firestore.
import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.FichaTecnicaActivity
import com.google.firebase.firestore.ListenerRegistration

// Lo que recibe al crearse:
// - actividad: la pantalla que la usa
// - lista: el RecyclerView donde se pintan los juegos
// - tvVacio: el texto que se muestra si no hay juegos
// - modalidad: "alquiler", "prestamo", "intercambio" o null (todos)
class ListaJuegos(
    private val actividad: AppCompatActivity,
    lista: RecyclerView,
    private val tvVacio: TextView,
    private val modalidad: String?
) {
    // El adaptador: al tocar un juego, abre su ficha.
    private val adaptador = JuegosAdapter { juego -> abrirFicha(actividad, juego) }

    // todos = todos los juegos recibidos de Firestore (antes de filtrar).
    private var todos: List<Juego> = emptyList()

    // registro = el "mando" de la escucha de Firestore (null si no estamos escuchando).
    private var registro: ListenerRegistration? = null

    // Filtros actuales: consola y texto del buscador.
    private var consola = "Todas"
    private var texto = ""

    // "init" = se ejecuta al crear el objeto: preparamos la lista.
    // LinearLayoutManager = coloca las tarjetas una debajo de otra.
    init {
        lista.layoutManager = LinearLayoutManager(actividad)
        lista.adapter = adaptador
    }

    // EMPEZAR A ESCUCHAR los juegos.
    fun empezar() {
        // Si ya estábamos escuchando, no abrimos otra escucha.
        if (registro != null) return

        // Le pedimos al repositorio los juegos de nuestra modalidad.
        registro = JuegosRepository.escuchar(
            modalidad,

            // Cada vez que llegan juegos: los guardamos y aplicamos los filtros.
            alCambiar = { juegos ->
                todos = juegos
                aplicarFiltros()
            },

            // Si falla: mostramos un aviso de conexión.
            alFallar = {
                tvVacio.visibility = View.VISIBLE
                tvVacio.text = "No se pudieron cargar los juegos. Revisa la conexión."
            }
        )
    }

    // DEJAR DE ESCUCHAR (se llama en onStop).
    fun parar() {
        registro?.remove()
        registro = null
    }

    // CAMBIAR LOS FILTROS: guardamos la consola y el texto (en minúsculas) y filtramos.
    // "this.consola" = la variable de la clase (para no confundirla con el parámetro "consola").
    fun filtrar(consola: String, texto: String) {
        this.consola = consola
        this.texto = texto.trim().lowercase()
        aplicarFiltros()
    }

    // APLICAR LOS FILTROS a "todos" y pintar el resultado.
    private fun aplicarFiltros() {
        // ¿Se han pedido todas las consolas? (sin importar mayúsculas)
        val todasLasConsolas = consola.equals("Todas", ignoreCase = true)

        // Nos quedamos con los juegos que cumplen LAS DOS condiciones (&&):
        // 1) su plataforma es la elegida (o se pidieron todas)
        // 2) su título contiene el texto buscado
        val visibles = todos.filter { juego ->
            (todasLasConsolas || juego.plataforma.equals(consola, ignoreCase = true)) &&
                    juego.titulo.lowercase().contains(texto)
        }

        // Pintamos los que quedan.
        adaptador.actualizar(visibles)

        // Si no queda ninguno, enseñamos un aviso:
        // - si no hay ningún juego en total: "Todavía no hay juegos publicados"
        // - si los hay pero no coinciden: "Ningún juego coincide con la búsqueda"
        tvVacio.visibility = if (visibles.isEmpty()) View.VISIBLE else View.GONE
        tvVacio.text = if (todos.isEmpty()) "Todavía no hay juegos publicados"
        else "Ningún juego coincide con la búsqueda"
    }

    // companion object = se usa como ListaJuegos.abrirFicha(...) desde cualquier pantalla.
    companion object {
        // ABRIR LA FICHA TÉCNICA de un juego.
        // Pegamos al intent todos los datos del juego ("extras") para que la ficha
        // pueda mostrarlos sin volver a pedirlos. También lo usa el Perfil.
        fun abrirFicha(actividad: AppCompatActivity, juego: Juego) {
            val intent = Intent(actividad, FichaTecnicaActivity::class.java).apply {
                putExtra("JUEGO_ID", juego.id)
                putExtra("DUENO_ID", juego.duenoId)
                putExtra("TITULO", juego.titulo)
                putExtra("PLATAFORMA", juego.consola)
                putExtra("TIPO", juego.tipo)
                putExtra("ESTADO", juego.estado)
                putExtra("DUENO", juego.duenoNombre)
                putExtra("VALORACION", juego.valoracionTexto)
                putExtra("DESCRIPCION", juego.descripcion)
                putExtra("PRECIO_DIA", juego.precioDia)
                putExtra("CARATULA", juego.caratula)
            }

            // Abrimos la ficha.
            actividad.startActivity(intent)
        }
    }
}
