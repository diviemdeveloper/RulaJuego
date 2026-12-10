package com.example.rulajuego.catalogo

import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.FichaTecnicaActivity
import com.google.firebase.firestore.ListenerRegistration

// Lista de juegos que comparten Inicio, Alquiler, Préstamo e Intercambio.
// modalidad = null muestra todos; "alquiler", "prestamo" o "intercambio" solo esa.
// Uso: crearla en onCreate, empezar() en onStart, parar() en onStop y filtrar() con el buscador.
class ListaJuegos(
    private val actividad: AppCompatActivity,
    lista: RecyclerView,
    private val tvVacio: TextView,
    private val modalidad: String?
) {
    private val adaptador = JuegosAdapter { juego -> abrirFicha(actividad, juego) }
    private var todos: List<Juego> = emptyList()
    private var registro: ListenerRegistration? = null
    private var consola = "Todas"
    private var texto = ""

    init {
        lista.layoutManager = LinearLayoutManager(actividad)
        lista.adapter = adaptador
    }

    fun empezar() {
        if (registro != null) return
        registro = JuegosRepository.escuchar(
            modalidad,
            alCambiar = { juegos ->
                todos = juegos
                aplicarFiltros()
            },
            alFallar = {
                tvVacio.visibility = View.VISIBLE
                tvVacio.text = "No se pudieron cargar los juegos. Revisa la conexión."
            }
        )
    }

    fun parar() {
        registro?.remove()
        registro = null
    }

    // consola: "Todas", "PlayStation", "Xbox" o "Nintendo" (sin importar mayúsculas)
    fun filtrar(consola: String, texto: String) {
        this.consola = consola
        this.texto = texto.trim().lowercase()
        aplicarFiltros()
    }

    private fun aplicarFiltros() {
        val todasLasConsolas = consola.equals("Todas", ignoreCase = true)
        val visibles = todos.filter { juego ->
            (todasLasConsolas || juego.plataforma.equals(consola, ignoreCase = true)) &&
                    juego.titulo.lowercase().contains(texto)
        }
        adaptador.actualizar(visibles)
        tvVacio.visibility = if (visibles.isEmpty()) View.VISIBLE else View.GONE
        tvVacio.text = if (todos.isEmpty()) "Todavía no hay juegos publicados"
        else "Ningún juego coincide con la búsqueda"
    }

    companion object {
        // Abre la ficha técnica con los datos del juego (también se usa desde Perfil)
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
            actividad.startActivity(intent)
        }
    }
}
