package com.example.rulajuego.admin

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.rulajuego.R
import com.example.rulajuego.chat.formatearHora
import com.example.rulajuego.seguridad.Reportes
import com.google.android.material.appbar.MaterialToolbar
import com.google.firebase.firestore.ListenerRegistration

// Detalle de un reporte: datos, conversación reportada y decisión del administrador
class ReporteActivity : AppCompatActivity() {

    private var reporte: ReporteAdmin? = null
    private var escucha: ListenerRegistration? = null
    private var id = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reporte)
        id = intent.getStringExtra(EXTRA_ID) ?: ""
        if (id.isEmpty()) return finish()
        findViewById<MaterialToolbar>(R.id.reporte_toolbar).setNavigationOnClickListener { finish() }

        findViewById<Button>(R.id.btnVerChat).setOnClickListener { verChat() }
        findViewById<Button>(R.id.btnDescartar).setOnClickListener {
            confirmar("descartado", "¿Descartar el reporte? No se tomará ninguna medida.")
        }
        findViewById<Button>(R.id.btnAvisar).setOnClickListener { pedirAviso("aviso") }
        findViewById<Button>(R.id.btnRetirarJuego).setOnClickListener { pedirAviso("juego_retirado") }
        findViewById<Button>(R.id.btnSuspender7).setOnClickListener {
            confirmar("suspension_7", "¿Suspender a ${reporte?.reportadoNombre} 7 días? No podrá publicar, chatear ni pedir juegos.")
        }
        findViewById<Button>(R.id.btnSuspender30).setOnClickListener {
            confirmar("suspension_30", "¿Suspender a ${reporte?.reportadoNombre} 30 días? No podrá publicar, chatear ni pedir juegos.")
        }
        findViewById<Button>(R.id.btnExpulsar).setOnClickListener {
            confirmar("expulsion", "¿Expulsar a ${reporte?.reportadoNombre} para siempre? Sus juegos dejarán de verse en el catálogo.")
        }
    }

    override fun onStart() {
        super.onStart()
        escucha = Admin.escucharReporte(id) { r ->
            val primeraVez = reporte == null
            reporte = r
            mostrar(r)
            if (primeraVez) {
                if (r.estado == "pendiente") Admin.marcarEnRevision(r.id)
                Admin.contarReportesDe(r.reportadoId) { total ->
                    findViewById<TextView>(R.id.tvDetalleTotal).text =
                        if (total <= 1) "Es su primer reporte" else "Tiene $total reportes de distintas personas"
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        escucha?.remove()
        escucha = null
    }

    private fun mostrar(r: ReporteAdmin) {
        findViewById<TextView>(R.id.tvDetalleMotivo).text = r.textoMotivo
        findViewById<TextView>(R.id.tvDetalleEstado).text = "${Reportes.textoEstado(r.estado).let {
            if (r.abierto) it else if (r.estado == "descartado") "Descartado" else "Resuelto"
        }} · ${formatearHora(r.fecha)}"
        findViewById<TextView>(R.id.tvDetalleReportado).text = "Reportado: ${r.reportadoNombre}"
        findViewById<TextView>(R.id.tvDetalleReportador).text = "Reporta: ${r.reportadorNombre.ifEmpty { "(sin nombre)" }}"
        findViewById<TextView>(R.id.tvDetalleJuego).apply {
            text = "Juego: ${r.juegoTitulo}"
            visibility = if (r.juegoTitulo.isEmpty()) View.GONE else View.VISIBLE
        }
        findViewById<TextView>(R.id.tvDetalleDescripcion).text =
            r.descripcion.ifEmpty { "Sin descripción" }
        findViewById<View>(R.id.btnVerChat).visibility = if (r.chatId.isEmpty()) View.GONE else View.VISIBLE
        findViewById<View>(R.id.btnRetirarJuego).visibility = if (r.juegoId.isEmpty()) View.GONE else View.VISIBLE

        // abierto: se puede decidir; cerrado: se muestra lo que se decidió
        findViewById<View>(R.id.layoutDecision).visibility = if (r.abierto) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvDecisionTomada).apply {
            visibility = if (r.abierto) View.GONE else View.VISIBLE
            text = "Decisión: ${Admin.DECISIONES[r.decision] ?: r.decision}" +
                    if (r.notaAdmin.isNotEmpty()) "\nNota: ${r.notaAdmin}" else ""
        }
    }

    // Mensajes del chat desde el que se reportó
    private fun verChat() {
        val r = reporte ?: return
        Admin.leerChat(r.chatId, { mensajes ->
            AlertDialog.Builder(this)
                .setTitle("Conversación")
                .setMessage(if (mensajes.isEmpty()) "No hay mensajes" else mensajes.joinToString("\n\n"))
                .setPositiveButton("Cerrar", null)
                .show()
        }, { e -> aviso("No se pudo leer el chat: ${e.message}") })
    }

    // Aviso o retirar juego: el administrador escribe el mensaje que verá el usuario
    private fun pedirAviso(decision: String) {
        val r = reporte ?: return
        val campo = EditText(this).apply {
            setText(
                if (decision == "aviso")
                    "Hemos recibido un reporte sobre tu cuenta por: ${r.textoMotivo}. Revisa las normas de RulaJuego; si se repite, tu cuenta podrá ser suspendida."
                else
                    "Hemos retirado tu juego \"${r.juegoTitulo}\" por: ${r.textoMotivo}."
            )
            val margen = (20 * resources.displayMetrics.density).toInt()
            setPadding(margen, margen / 2, margen, margen / 2)
        }
        AlertDialog.Builder(this)
            .setTitle(if (decision == "aviso") "Aviso para ${r.reportadoNombre}" else "Retirar ${r.juegoTitulo}")
            .setMessage("Le llegará al usuario como un mensaje del equipo de RulaJuego en sus chats.")
            .setView(campo)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton(if (decision == "aviso") "Enviar aviso" else "Retirar y avisar") { _, _ ->
                aplicar(decision, campo.text.toString().trim())
            }
            .show()
    }

    private fun confirmar(decision: String, mensaje: String) {
        AlertDialog.Builder(this)
            .setMessage(mensaje)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Confirmar") { _, _ -> aplicar(decision, "") }
            .show()
    }

    private fun aplicar(decision: String, textoAviso: String) {
        val r = reporte ?: return
        val nota = findViewById<EditText>(R.id.etNotaAdmin).text.toString().trim()
        Admin.resolver(r, decision, nota, textoAviso,
            alTerminar = { aviso("Hecho: ${Admin.DECISIONES[decision]}") },
            alFallar = { e -> aviso("No se pudo aplicar: ${e.message}") })
    }

    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()

    companion object {
        const val EXTRA_ID = "reporte_id"
    }
}
