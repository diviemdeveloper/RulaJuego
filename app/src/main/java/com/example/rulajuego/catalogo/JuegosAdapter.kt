package com.example.rulajuego.catalogo

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R

// Pinta cada juego con la tarjeta item_juego.xml (mismos colores que en inicio)
class JuegosAdapter(
    private val alPulsar: (Juego) -> Unit
) : RecyclerView.Adapter<JuegosAdapter.Tarjeta>() {

    private var juegos: List<Juego> = emptyList()

    fun actualizar(nuevos: List<Juego>) {
        juegos = nuevos
        notifyDataSetChanged()
    }

    class Tarjeta(vista: View) : RecyclerView.ViewHolder(vista) {
        val imgCaratula: ImageView = vista.findViewById(R.id.imgCaratula)
        val tvConsola: TextView = vista.findViewById(R.id.tvConsola)
        val tvTipo: TextView = vista.findViewById(R.id.tvTipo)
        val tvPrecio: TextView = vista.findViewById(R.id.tvPrecio)
        val tvTitulo: TextView = vista.findViewById(R.id.tvTitulo)
        val tvEstadoDueno: TextView = vista.findViewById(R.id.tvEstadoDueno)
        val tvValoracion: TextView = vista.findViewById(R.id.tvValoracion)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Tarjeta {
        val vista = LayoutInflater.from(parent.context).inflate(R.layout.item_juego, parent, false)
        return Tarjeta(vista)
    }

    override fun getItemCount() = juegos.size

    override fun onBindViewHolder(t: Tarjeta, position: Int) {
        val juego = juegos[position]
        val contexto = t.itemView.context
        fun color(id: Int) = ContextCompat.getColor(contexto, id)

        Juego.ponerImagen(t.imgCaratula, juego.foto, juego.caratula)
        t.tvConsola.text = juego.consolaCorta
        t.tvTipo.text = juego.tipo
        t.tvTitulo.text = juego.titulo
        t.tvEstadoDueno.text = "${juego.estado} • Dueño: ${juego.duenoNombre}"
        t.tvValoracion.text = juego.valoracionTexto

        // Etiqueta y precio según la modalidad, como en activity_main.xml
        when (juego.modalidad) {
            "alquiler" -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
                t.tvPrecio.visibility = View.VISIBLE
                t.tvPrecio.text = juego.precioTexto
                t.tvPrecio.setTextColor(color(R.color.rula_turquesa))
            }
            "prestamo" -> {
                // el préstamo es gratis: no se muestra precio
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_turquesa_oscura)
                t.tvTipo.setTextColor(color(R.color.rula_dorado))
                t.tvPrecio.visibility = View.GONE
            }
            else -> {
                t.tvTipo.setBackgroundResource(R.drawable.etiqueta_naranja)
                t.tvTipo.setTextColor(color(R.color.rula_fondo_claro))
                t.tvPrecio.visibility = View.VISIBLE
                t.tvPrecio.text = "Cambio"
                t.tvPrecio.setTextColor(color(R.color.rula_naranja))
            }
        }

        t.itemView.setOnClickListener { alPulsar(juego) }
    }
}
