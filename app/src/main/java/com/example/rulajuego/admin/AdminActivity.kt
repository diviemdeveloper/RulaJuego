package com.example.rulajuego.admin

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

// Pantalla del panel de administración que lista y filtra los reportes de usuarios por estado
class AdminActivity : AppCompatActivity() {
    // Almacena el listado completo de reportes recibidos desde Firestore
    private var todos: List<ReporteAdmin> = emptyList()

    // Guarda la clave de la pestaña activa inicializada en pendientes
    private var filtro = "pendiente"

    // Mantiene la referencia de la suscripción en tiempo real a Firestore
    private var escucha: ListenerRegistration? = null

    // Gestiona las filas de reportes y abre la vista de detalle al pulsar una
    private val adaptador = ReportesAdapter { r ->
        startActivity(Intent(this, ReporteActivity::class.java).putExtra(ReporteActivity.EXTRA_ID, r.id))
    }

    // Asocia cada estado de filtro con su vista de pestaña correspondiente
    private val pestanas by lazy {
        mapOf(
            "pendiente" to findViewById<TextView>(R.id.tabPendientes),
            "en_revision" to findViewById<TextView>(R.id.tabRevision),
            "cerrado" to findViewById<TextView>(R.id.tabCerrados)
        )
    }

    // Inicializa la pantalla de administración y configura la lista y las pestañas
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Carga el diseño visual y configura la flecha superior para cerrar la pantalla
        setContentView(R.layout.activity_admin)
        findViewById<MaterialToolbar>(R.id.admin_toolbar).setNavigationOnClickListener { finish() }

        // Configura el listado desplazable con el adaptador de reportes
        findViewById<RecyclerView>(R.id.rvReportes).apply {
            layoutManager = LinearLayoutManager(this@AdminActivity)
            adapter = adaptador
        }

        // Actualiza el filtro seleccionado y refresca la vista al pulsar cualquier pestaña
        pestanas.forEach { (clave, vista) -> vista.setOnClickListener { filtro = clave; mostrar() } }
    }

    // Inicia la escucha en tiempo real de todos los reportes al hacerse visible la pantalla
    override fun onStart() {
        super.onStart()
        escucha = Admin.escucharReportes({ lista ->
            todos = lista
            mostrar()
        }, { e ->
            Toast.makeText(this, "No se pudieron cargar los reportes: ${e.message}", Toast.LENGTH_LONG).show()
        })
    }

    // Detiene la escucha activa de Firestore al ocultarse la pantalla
    override fun onStop() {
        super.onStop()
        escucha?.remove()
        escucha = null
    }

    // Filtra los reportes según la pestaña elegida y actualiza los contadores y estilos visuales
    private fun mostrar() {
        // Filtra la lista completa dejando los reportes abiertos o cerrados según la pestaña activa
        val lista = todos.filter {
            if (filtro == "cerrado") !it.abierto else it.estado == filtro
        }

        // Refresca el adaptador y muestra el aviso de lista vacía si no hay coincidencias
        adaptador.lista = lista
        adaptador.notifyDataSetChanged()
        findViewById<View>(R.id.tvSinReportes).visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE

        // Recorre las pestañas para actualizar sus contadores y destacar la seleccionada
        pestanas.forEach { (clave, vista) ->
            val activa = clave == filtro

            // Cuenta cuántos reportes pertenecen a la categoría de cada pestaña
            val cuantos = todos.count { if (clave == "cerrado") !it.abierto else it.estado == clave }

            // Actualiza el texto de la pestaña añadiendo el total contabilizado
            vista.text = "${vista.text.toString().substringBefore(" (")} ($cuantos)"

            // Aplica el estilo visual activo o inactivo a cada pestaña
            vista.setBackgroundResource(if (activa) R.drawable.bg_pill_turquesa else R.drawable.bg_pill_oscuro)
            vista.setTextColor(
                if (activa) ContextCompat.getColor(this, android.R.color.white)
                else ContextCompat.getColor(this, R.color.rula_texto_sec_oscuro)
            )
        }
    }

    // Adaptador interno que pinta cada fila de reporte en el listado de administración
    private class ReportesAdapter(val alPulsar: (ReporteAdmin) -> Unit) :
        RecyclerView.Adapter<ReportesAdapter.Fila>() {
        var lista: List<ReporteAdmin> = emptyList()

        // Contiene las referencias a los textos de una fila de reporte
        class Fila(v: View) : RecyclerView.ViewHolder(v) {
            val motivo: TextView = v.findViewById(R.id.tvItemMotivo)
            val personas: TextView = v.findViewById(R.id.tvItemPersonas)
            val estado: TextView = v.findViewById(R.id.tvItemEstado)
        }

        // Crea una nueva fila inflando su diseño XML correspondiente
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Fila(LayoutInflater.from(parent.context).inflate(R.layout.item_reporte, parent, false))

        // Devuelve el número total de reportes filtrados
        override fun getItemCount() = lista.size

        // Rellena los datos del reporte en la fila y configura su evento de apertura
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