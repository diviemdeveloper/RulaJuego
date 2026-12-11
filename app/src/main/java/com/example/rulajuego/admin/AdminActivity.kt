// ==========================================================================
// ARCHIVO: admin/AdminActivity.kt
// QUÉ ES: el "Panel de administración": la lista de REPORTES con tres pestañas
// (Pendientes, En revisión y Cerrados), cada una con su número entre paréntesis.
// Al tocar un reporte se abre su detalle (ReporteActivity).
// Solo se puede abrir desde Ajustes si la cuenta es de administrador.
// SU DISEÑO ESTÁ EN: res/layout/activity_admin.xml (cada fila en item_reporte.xml)
// ==========================================================================
package com.example.rulajuego.admin

// IMPORTS: vistas, colores, listas, la barra de arriba, la hora de los chats y Firestore.
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.R
import com.example.rulajuego.chat.formatearHora
import com.google.android.material.appbar.MaterialToolbar
import com.google.firebase.firestore.ListenerRegistration

// Esta clase es una pantalla.
class AdminActivity : AppCompatActivity() {
    // todos = todos los reportes recibidos.
    private var todos: List<ReporteAdmin> = emptyList()

    // filtro = la pestaña elegida: "pendiente", "en_revision" o "cerrado". Empieza en Pendientes.
    private var filtro = "pendiente"

    // escucha = el mando de la escucha de Firestore.
    private var escucha: ListenerRegistration? = null

    // El adaptador: al tocar un reporte, abre su detalle pasándole el id.
    private val adaptador = ReportesAdapter { r ->
        startActivity(Intent(this, ReporteActivity::class.java).putExtra(ReporteActivity.EXTRA_ID, r.id))
    }

    // Relaciona cada filtro con su pestaña.
    // "by lazy" = se crea la primera vez que se usa (cuando las vistas ya existen).
    private val pestanas by lazy {
        mapOf(
            "pendiente" to findViewById<TextView>(R.id.tabPendientes),
            "en_revision" to findViewById<TextView>(R.id.tabRevision),
            "cerrado" to findViewById<TextView>(R.id.tabCerrados)
        )
    }

    // onCreate = una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conectamos con el diseño; la flecha de la barra de arriba cierra la pantalla.
        setContentView(R.layout.activity_admin)
        findViewById<MaterialToolbar>(R.id.admin_toolbar).setNavigationOnClickListener { finish() }

        // Preparamos la lista.
        findViewById<RecyclerView>(R.id.rvReportes).apply {
            layoutManager = LinearLayoutManager(this@AdminActivity)
            adapter = adaptador
        }

        // Al tocar una pestaña, cambiamos el filtro y repintamos. (";" separa dos órdenes en la misma línea.)
        pestanas.forEach { (clave, vista) -> vista.setOnClickListener { filtro = clave; mostrar() } }
    }

    // onStart: escuchamos TODOS los reportes; con cada cambio los guardamos y repintamos.
    override fun onStart() {
        super.onStart()
        escucha = Admin.escucharReportes({ lista ->
            todos = lista
            mostrar()
        }, { e ->
            Toast.makeText(this, "No se pudieron cargar los reportes: ${e.message}", Toast.LENGTH_LONG).show()
        })
    }

    // onStop: dejamos de escuchar.
    override fun onStop() {
        super.onStop()
        escucha?.remove()
        escucha = null
    }

    // PINTAR LA LISTA Y LAS PESTAÑAS.
    private fun mostrar() {
        // Nos quedamos con los de la pestaña elegida ("cerrado" = los que ya no están abiertos).
        val lista = todos.filter {
            if (filtro == "cerrado") !it.abierto else it.estado == filtro
        }

        // Los pintamos y mostramos "No hay reportes" si la lista está vacía.
        adaptador.lista = lista
        adaptador.notifyDataSetChanged()
        findViewById<View>(R.id.tvSinReportes).visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE

        // Para cada pestaña:
        pestanas.forEach { (clave, vista) ->
            val activa = clave == filtro

            // contamos sus reportes,
            val cuantos = todos.count { if (clave == "cerrado") !it.abierto else it.estado == clave }

            // ponemos el número entre paréntesis (substringBefore quita el número anterior),
            vista.text = "${vista.text.toString().substringBefore(" (")} ($cuantos)"

            // y la activa en turquesa con letra blanca; las demás en oscuro.
            vista.setBackgroundResource(if (activa) R.drawable.bg_pill_turquesa else R.drawable.bg_pill_oscuro)
            vista.setTextColor(
                if (activa) ContextCompat.getColor(this, android.R.color.white)
                else ContextCompat.getColor(this, R.color.rula_texto_sec_oscuro)
            )
        }
    }

    // ADAPTADOR DE LA LISTA DE REPORTES (clase dentro de la pantalla).
    private class ReportesAdapter(val alPulsar: (ReporteAdmin) -> Unit) :
        RecyclerView.Adapter<ReportesAdapter.Fila>() {
        var lista: List<ReporteAdmin> = emptyList()

        // Las tres vistas de una fila (item_reporte.xml).
        class Fila(v: View) : RecyclerView.ViewHolder(v) {
            val motivo: TextView = v.findViewById(R.id.tvItemMotivo)
            val personas: TextView = v.findViewById(R.id.tvItemPersonas)
            val estado: TextView = v.findViewById(R.id.tvItemEstado)
        }

        // Crear una fila inflando item_reporte.xml.
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Fila(LayoutInflater.from(parent.context).inflate(R.layout.item_reporte, parent, false))

        override fun getItemCount() = lista.size

        // Rellenar una fila: el motivo, "Quien reporta → Reportado" y la fecha
        // (o la decisión y la fecha si está cerrado). Al tocarla, abrimos el detalle.
        override fun onBindViewHolder(fila: Fila, posicion: Int) {
            val r = lista[posicion]
            fila.motivo.text = r.textoMotivo
            fila.personas.text = "${r.reportadorNombre.ifEmpty { "Alguien" }} → ${r.reportadoNombre}"
            fila.estado.text = if (r.abierto) formatearHora(r.fecha)
            else "${Admin.DECISIONES[r.decision] ?: r.decision} · ${formatearHora(r.fecha)}"
            fila.itemView.setOnClickListener { alPulsar(r) }
        }
    }
}
