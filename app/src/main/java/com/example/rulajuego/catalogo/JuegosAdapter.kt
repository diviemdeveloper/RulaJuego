// ==========================================================================
// ARCHIVO: catalogo/JuegosAdapter.kt
// QUÉ ES: el ADAPTADOR de la lista de juegos. Un RecyclerView (lista) no sabe
// pintar juegos por sí solo: el adaptador le dice
//   - cuántos elementos hay (getItemCount)
//   - cómo crear una tarjeta (onCreateViewHolder)
//   - cómo rellenar cada tarjeta con su juego (onBindViewHolder)
// Cada tarjeta usa el diseño res/layout/item_juego.xml.
// Lo usan el catálogo (inicio, Alquiler, Intercambio, Préstamo) y "Mis juegos" del Perfil.
// ==========================================================================
package com.example.rulajuego.catalogo

// IMPORTS: herramientas de vistas, colores y listas (RecyclerView).
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R

// Recibe "alPulsar": la función que se ejecuta al tocar una tarjeta
// (en el catálogo abre la ficha; en el Perfil abre un menú de opciones).
// ": RecyclerView.Adapter<...>" = es un adaptador de RecyclerView.
class JuegosAdapter(
    private val alPulsar: (Juego) -> Unit
) : RecyclerView.Adapter<JuegosAdapter.Tarjeta>() {
    // La lista de juegos que se está mostrando (empieza vacía).
    private var juegos: List<Juego> = emptyList()

    // Cambia la lista por una nueva y avisa a la lista para que se repinte entera.
    fun actualizar(nuevos: List<Juego>) {
        juegos = nuevos
        notifyDataSetChanged()
    }

    // "ViewHolder" = guarda las vistas de UNA tarjeta ya buscadas, para no tener que
    // buscarlas cada vez que se reutiliza la tarjeta al hacer scroll.
    class Tarjeta(vista: View) : RecyclerView.ViewHolder(vista) {
        val imgCaratula: ImageView = vista.findViewById(R.id.imgCaratula)
        val tvConsola: TextView = vista.findViewById(R.id.tvConsola)
        val tvTipo: TextView = vista.findViewById(R.id.tvTipo)
        val tvPrecio: TextView = vista.findViewById(R.id.tvPrecio)
        val tvTitulo: TextView = vista.findViewById(R.id.tvTitulo)
        val tvEstadoDueno: TextView = vista.findViewById(R.id.tvEstadoDueno)
        val tvValoracion: TextView = vista.findViewById(R.id.tvValoracion)
    }

    // CREAR UNA TARJETA NUEVA: "inflamos" item_juego.xml (convertimos el XML en vistas).
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Tarjeta {
        val vista = LayoutInflater.from(parent.context).inflate(R.layout.item_juego, parent, false)
        return Tarjeta(vista)
    }

    // CUÁNTOS ELEMENTOS HAY: el tamaño de la lista.
    override fun getItemCount() = juegos.size

    // RELLENAR UNA TARJETA con el juego que está en la posición "position".
    override fun onBindViewHolder(t: Tarjeta, position: Int) {
        // El juego que toca y el contexto (para poder leer colores).
        val juego = juegos[position]
        val contexto = t.itemView.context

        // Pequeña función de ayuda para leer un color de res/values/colors.xml.
        fun color(id: Int) = ContextCompat.getColor(contexto, id)

        // Imagen: foto, carátula de ejemplo o logo.
        Juego.ponerImagen(t.imgCaratula, juego.foto, juego.caratula)

        // Textos: consola corta, tipo, título, "estado • Dueño: nombre" y valoración.
        t.tvConsola.text = juego.consolaCorta
        t.tvTipo.text = juego.tipo
        t.tvTitulo.text = juego.titulo
        t.tvEstadoDueno.text = "${juego.estado} • Dueño: ${juego.duenoNombre}"
        t.tvValoracion.text = juego.valoracionTexto

        // Colores según la modalidad (igual que en el diseño del inicio):
        when (juego.modalidad) {
            // ALQUILER: etiqueta turquesa oscuro, letra clara y precio en turquesa.
            "alquiler" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
                t.tvPrecio.visibility = View.VISIBLE
                t.tvPrecio.text = juego.precioTexto
                t.tvPrecio.setTextColor(color(R.color.rula_turquesa))
            }

            // PRÉSTAMO: etiqueta turquesa oscuro con letra dorada y SIN precio (es gratis).
            "prestamo" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_dorado))
                t.tvPrecio.visibility = View.GONE
            }

            // INTERCAMBIO: etiqueta naranja y "Cambio" en naranja.
            else -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_naranja)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
                t.tvPrecio.visibility = View.VISIBLE
                t.tvPrecio.text = "Cambio"
                t.tvPrecio.setTextColor(color(R.color.rula_naranja))
            }
        }

        // Al tocar la tarjeta entera, llamamos a alPulsar con este juego.
        t.itemView.setOnClickListener { alPulsar(juego) }
    }
}
