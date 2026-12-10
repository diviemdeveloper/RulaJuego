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

// Panel de administración: reportes pendientes, en revisión y cerrados.
// Solo se abre desde Ajustes si el usuario tiene documento en admins/{uid}.
class AdminActivity : AppCompatActivity() {

    private var todos: List<ReporteAdmin> = emptyList()
    private var filtro = "pendiente"
    private var escucha: ListenerRegistration? = null
    private val adaptador = ReportesAdapter { r ->
        startActivity(Intent(this, ReporteActivity::class.java).putExtra(ReporteActivity.EXTRA_ID, r.id))
    }
    private val pestanas by lazy {
        mapOf(
            "pendiente" to findViewById<TextView>(R.id.tabPendientes),
            "en_revision" to findViewById<TextView>(R.id.tabRevision),
            "cerrado" to findViewById<TextView>(R.id.tabCerrados)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin)
        findViewById<MaterialToolbar>(R.id.admin_toolbar).setNavigationOnClickListener { finish() }
        findViewById<RecyclerView>(R.id.rvReportes).apply {
            layoutManager = LinearLayoutManager(this@AdminActivity)
            adapter = adaptador
        }
        pestanas.forEach { (clave, vista) -> vista.setOnClickListener { filtro = clave; mostrar() } }
    }

    override fun onStart() {
        super.onStart()
        escucha = Admin.escucharReportes({ lista ->
            todos = lista
            mostrar()
        }, { e ->
            Toast.makeText(this, "No se pudieron cargar los reportes: ${e.message}", Toast.LENGTH_LONG).show()
        })
    }

    override fun onStop() {
        super.onStop()
        escucha?.remove()
        escucha = null
    }

    private fun mostrar() {
        val lista = todos.filter {
            if (filtro == "cerrado") !it.abierto else it.estado == filtro
        }
        adaptador.lista = lista
        adaptador.notifyDataSetChanged()
        findViewById<View>(R.id.tvSinReportes).visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
        pestanas.forEach { (clave, vista) ->
            val activa = clave == filtro
            val cuantos = todos.count { if (clave == "cerrado") !it.abierto else it.estado == clave }
            vista.text = "${vista.text.toString().substringBefore(" (")} ($cuantos)"
            vista.setBackgroundResource(if (activa) R.drawable.bg_pill_turquesa else R.drawable.bg_pill_oscuro)
            vista.setTextColor(
                if (activa) ContextCompat.getColor(this, android.R.color.white)
                else ContextCompat.getColor(this, R.color.rula_texto_sec_oscuro)
            )
        }
    }

    private class ReportesAdapter(val alPulsar: (ReporteAdmin) -> Unit) :
        RecyclerView.Adapter<ReportesAdapter.Fila>() {

        var lista: List<ReporteAdmin> = emptyList()

        class Fila(v: View) : RecyclerView.ViewHolder(v) {
            val motivo: TextView = v.findViewById(R.id.tvItemMotivo)
            val personas: TextView = v.findViewById(R.id.tvItemPersonas)
            val estado: TextView = v.findViewById(R.id.tvItemEstado)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Fila(LayoutInflater.from(parent.context).inflate(R.layout.item_reporte, parent, false))

        override fun getItemCount() = lista.size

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
