package com.example.rulajuego.catalogo

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R

// Adaptador que pinta las tarjetas de videojuegos en el catálogo y en el perfil del usuario
class JuegosAdapter(
    private val alPulsar: (Juego) -> Unit
) : RecyclerView.Adapter<JuegosAdapter.Tarjeta>() {
    // Almacena el listado de videojuegos que se muestra actualmente en la lista
    private var juegos: List<Juego> = emptyList()

    // Reemplaza el listado actual de juegos y refresca toda la vista de la lista
    fun actualizar(nuevos: List<Juego>) {
        juegos = nuevos
        notifyDataSetChanged()
    }

    // Contiene las referencias a las vistas internas de cada tarjeta de videojuego
    class Tarjeta(vista: View) : RecyclerView.ViewHolder(vista) {
        val imgCaratula: ImageView = vista.findViewById(R.id.imgCaratula)
        val tvConsola: TextView = vista.findViewById(R.id.tvConsola)
        val tvTipo: TextView = vista.findViewById(R.id.tvTipo)
        val tvPrecio: TextView = vista.findViewById(R.id.tvPrecio)
        val tvTitulo: TextView = vista.findViewById(R.id.tvTitulo)
        val tvEstadoDueno: TextView = vista.findViewById(R.id.tvEstadoDueno)
        val tvValoracion: TextView = vista.findViewById(R.id.tvValoracion)
    }

    // Crea una nueva tarjeta inflando su diseño XML correspondiente
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Tarjeta {
        val vista = LayoutInflater.from(parent.context).inflate(R.layout.item_juego, parent, false)
        return Tarjeta(vista)
    }

    // Devuelve el número total de videojuegos en la lista
    override fun getItemCount() = juegos.size

    // Rellena los datos visuales, colores según modalidad y evento de clic de una tarjeta concreta
    override fun onBindViewHolder(t: Tarjeta, position: Int) {
        // Obtiene el juego de la posición actual y el contexto para acceder a los colores
        val juego = juegos[position]
        val contexto = t.itemView.context

        // Obtiene un recurso de color utilizando el contexto de la tarjeta
        fun color(id: Int) = ContextCompat.getColor(contexto, id)

        // Carga la fotografía personalizada o la carátula predefinida del juego
        Juego.ponerImagen(t.imgCaratula, juego.foto, juego.caratula)

        // Asigna los textos principales de consola, tipo, título, estado, propietario y valoración
        t.tvConsola.text = juego.consolaCorta
        t.tvTipo.text = juego.tipo
        t.tvTitulo.text = juego.titulo
        t.tvEstadoDueno.text = "${juego.estado} • Dueño: ${juego.duenoNombre}"
        t.tvValoracion.text = juego.valoracionTexto

        // Aplica el estilo visual de la etiqueta y del precio según la modalidad del anuncio
        when (juego.modalidad) {
            // Configura etiqueta turquesa oscuro con texto claro y muestra el precio diario
            "alquiler" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
                t.tvPrecio.visibility = View.VISIBLE
                t.tvPrecio.text = juego.precioTexto
                t.tvPrecio.setTextColor(color(R.color.rula_turquesa))
            }

            // Configura etiqueta turquesa oscuro con texto dorado y oculta el precio por ser gratuito
            "prestamo" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_dorado))
                t.tvPrecio.visibility = View.GONE
            }

            // Configura etiqueta naranja con texto claro e indica modalidad de intercambio
            else -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_naranja)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
                t.tvPrecio.visibility = View.VISIBLE
                t.tvPrecio.text = "Cambio"
                t.tvPrecio.setTextColor(color(R.color.rula_naranja))
            }
        }

        // Ejecuta la acción configurada al pulsar sobre la tarjeta del juego
        t.itemView.setOnClickListener { alPulsar(juego) }
    }
}