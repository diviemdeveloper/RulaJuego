package com.example.rulajuego.catalogo

import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.FichaTecnicaActivity
import com.google.firebase.firestore.ListenerRegistration

// Controlador reutilizable que gestiona el listado de juegos, su escucha en tiempo real y los filtros
class ListaJuegos(
    private val actividad: AppCompatActivity,
    lista: RecyclerView,
    private val tvVacio: TextView,
    private val modalidad: String?
) {
    // Inicializa el adaptador abriendo la ficha técnica al pulsar sobre cualquier tarjeta
    private val adaptador = JuegosAdapter { juego -> abrirFicha(actividad, juego) }

    // Almacena todos los juegos recibidos desde Firestore antes de aplicar los filtros locales
    private var todos: List<Juego> = emptyList()

    // Mantiene la referencia de la suscripción activa de Firestore para poder cancelarla
    private var registro: ListenerRegistration? = null

    // Guarda el estado actual de los filtros seleccionados por plataforma y texto de búsqueda
    private var consola = "Todas"
    private var texto = ""

    // Configura la disposición vertical y vincula el adaptador al listado al instanciar la clase
    init {
        lista.layoutManager = LinearLayoutManager(actividad)
        lista.adapter = adaptador
    }

    // Inicia la escucha en tiempo real de los juegos correspondientes a la modalidad indicada
    fun empezar() {
        // Evita abrir suscripciones duplicadas si ya existe una escucha activa
        if (registro != null) return

        // Solicita al repositorio la lista actualizada de juegos y aplica los filtros vigentes
        registro = JuegosRepository.escuchar(
            modalidad,

            // Actualiza la lista completa y refresca los resultados visibles ante cada cambio
            alCambiar = { juegos ->
                todos = juegos
                aplicarFiltros()
            },

            // Muestra un mensaje de error de conexión en pantalla si falla la lectura
            alFallar = {
                tvVacio.visibility = View.VISIBLE
                tvVacio.text = "No se pudieron cargar los juegos. Revisa la conexión."
            }
        )
    }

    // Cancela la suscripción activa a Firestore cuando la pantalla deja de estar visible
    fun parar() {
        registro?.remove()
        registro = null
    }

    // Actualiza los criterios de filtrado por plataforma y búsqueda textual y refresca la lista
    fun filtrar(consola: String, texto: String) {
        this.consola = consola
        this.texto = texto.trim().lowercase()
        aplicarFiltros()
    }

    // Filtra la lista completa según la consola y el texto introducido y actualiza la interfaz
    private fun aplicarFiltros() {
        // Comprueba si está seleccionado el filtro general de todas las plataformas
        val todasLasConsolas = consola.equals("Todas", ignoreCase = true)

        // Filtra los juegos que coinciden tanto con la plataforma como con el texto buscado
        val visibles = todos.filter { juego ->
            (todasLasConsolas || juego.plataforma.equals(consola, ignoreCase = true)) &&
                    juego.titulo.lowercase().contains(texto)
        }

        // Actualiza el adaptador con los juegos filtrados
        adaptador.actualizar(visibles)

        // Muestra el mensaje vacío adecuado según si no hay juegos o no existen coincidencias
        tvVacio.visibility = if (visibles.isEmpty()) View.VISIBLE else View.GONE
        tvVacio.text = if (todos.isEmpty()) "Todavía no hay juegos publicados"
        else "Ningún juego coincide con la búsqueda"
    }

    companion object {
        // Abre la pantalla de detalle técnico pasando todos los datos del juego seleccionado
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

            // Inicia la actividad de ficha técnica con la información adjunta
            actividad.startActivity(intent)
        }
    }
}