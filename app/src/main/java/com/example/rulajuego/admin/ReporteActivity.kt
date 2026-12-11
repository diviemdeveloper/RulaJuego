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

// Pantalla de detalle de un reporte que permite al administrador revisar el caso y aplicar sanciones
class ReporteActivity : AppCompatActivity() {
    // Almacena los datos del reporte actual, la suscripción activa de Firestore y su identificador
    private var reporte: ReporteAdmin? = null
    private var escucha: ListenerRegistration? = null
    private var id = ""

    // Inicializa la pantalla de detalle, valida el identificador y configura los botones de acción
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reporte)

        // Recupera el identificador del reporte recibido y cierra la pantalla si está vacío
        id = intent.getStringExtra(EXTRA_ID) ?: ""
        if (id.isEmpty()) return finish()

        // Configura la flecha superior para volver al listado de reportes
        findViewById<MaterialToolbar>(R.id.reporte_toolbar).setNavigationOnClickListener { finish() }

        // Abre el diálogo con el historial de mensajes del chat asociado al reporte
        findViewById<Button>(R.id.btnVerChat).setOnClickListener { verChat() }

        // Solicita confirmación para cerrar el reporte sin aplicar ninguna medida
        findViewById<Button>(R.id.btnDescartar).setOnClickListener {
            confirmar("descartado", "¿Descartar el reporte? No se tomará ninguna medida.")
        }

        // Abre el diálogo de edición de mensaje para enviar un aviso o retirar el juego denunciado
        findViewById<Button>(R.id.btnAvisar).setOnClickListener { pedirAviso("aviso") }
        findViewById<Button>(R.id.btnRetirarJuego).setOnClickListener { pedirAviso("juego_retirado") }

        // Solicita confirmación antes de aplicar suspensiones temporales o la expulsión definitiva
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

    // Inicia la escucha en tiempo real del reporte y actualiza su estado inicial al abrirlo
    override fun onStart() {
        super.onStart()
        escucha = Admin.escucharReporte(id) { r ->
            // Guarda el reporte recibido y actualiza todos los campos visuales en pantalla
            val primeraVez = reporte == null
            reporte = r
            mostrar(r)

            // Ejecuta tareas iniciales únicamente la primera vez que se carga el reporte
            if (primeraVez) {
                // Cambia el estado de pendiente a en revisión al abrir el detalle
                if (r.estado == "pendiente") Admin.marcarEnRevision(r.id)

                // Consulta y muestra el total de reportes acumulados por el usuario denunciado
                Admin.contarReportesDe(r.reportadoId) { total ->
                    findViewById<TextView>(R.id.tvDetalleTotal).text =
                        if (total <= 1) "Es su primer reporte" else "Tiene $total reportes de distintas personas"
                }
            }
        }
    }

    // Detiene la escucha activa de Firestore al ocultarse la pantalla
    override fun onStop() {
        super.onStop()
        escucha?.remove()
        escucha = null
    }

    // Rellena los campos informativos del reporte y ajusta la visibilidad de acciones según su estado
    private fun mostrar(r: ReporteAdmin) {
        // Muestra el motivo del reporte, su estado actual y la fecha de creación
        findViewById<TextView>(R.id.tvDetalleMotivo).text = r.textoMotivo
        findViewById<TextView>(R.id.tvDetalleEstado).text = "${Reportes.textoEstado(r.estado).let {
            if (r.abierto) it else if (r.estado == "descartado") "Descartado" else "Resuelto"
        }} · ${formatearHora(r.fecha)}"

        // Muestra los nombres del usuario reportado y de quien envió la denuncia
        findViewById<TextView>(R.id.tvDetalleReportado).text = "Reportado: ${r.reportadoNombre}"
        findViewById<TextView>(R.id.tvDetalleReportador).text = "Reporta: ${r.reportadorNombre.ifEmpty { "(sin nombre)" }}"

        // Muestra el título del juego implicado o lo oculta si el reporte no está vinculado a ninguno
        findViewById<TextView>(R.id.tvDetalleJuego).apply {
            text = "Juego: ${r.juegoTitulo}"
            visibility = if (r.juegoTitulo.isEmpty()) View.GONE else View.VISIBLE
        }

        // Muestra la descripción detallada del reporte o un texto por defecto si está vacía
        findViewById<TextView>(R.id.tvDetalleDescripcion).text =
            r.descripcion.ifEmpty { "Sin descripción" }

        // Habilita los botones de ver conversación y retirar juego solo si existen sus identificadores
        findViewById<View>(R.id.btnVerChat).visibility = if (r.chatId.isEmpty()) View.GONE else View.VISIBLE
        findViewById<View>(R.id.btnRetirarJuego).visibility = if (r.juegoId.isEmpty()) View.GONE else View.VISIBLE

        // Muestra los botones de resolución si sigue abierto o el resumen de la decisión si ya cerró
        findViewById<View>(R.id.layoutDecision).visibility = if (r.abierto) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvDecisionTomada).apply {
            visibility = if (r.abierto) View.GONE else View.VISIBLE
            text = "Decisión: ${Admin.DECISIONES[r.decision] ?: r.decision}" +
                    if (r.notaAdmin.isNotEmpty()) "\nNota: ${r.notaAdmin}" else ""
        }
    }

    // Recupera los mensajes del chat vinculado y los muestra dentro de un diálogo de lectura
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

    // Muestra un diálogo con texto editable para redactar el mensaje oficial que recibirá el usuario
    private fun pedirAviso(decision: String) {
        val r = reporte ?: return

        // Prepara el campo de texto precargado con una plantilla editable según la medida elegida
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

        // Muestra el diálogo modal y aplica la resolución junto con el texto redactado al confirmar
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

    // Muestra un diálogo de confirmación simple antes de ejecutar una sanción o descarte
    private fun confirmar(decision: String, mensaje: String) {
        AlertDialog.Builder(this)
            .setMessage(mensaje)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Confirmar") { _, _ -> aplicar(decision, "") }
            .show()
    }

    // Recoge la nota interna del administrador y ejecuta la resolución del reporte en Firestore
    private fun aplicar(decision: String, textoAviso: String) {
        val r = reporte ?: return
        val nota = findViewById<EditText>(R.id.etNotaAdmin).text.toString().trim()
        Admin.resolver(r, decision, nota, textoAviso,
            alTerminar = { aviso("Hecho: ${Admin.DECISIONES[decision]}") },
            alFallar = { e -> aviso("No se pudo aplicar: ${e.message}") })
    }

    // Muestra un mensaje flotante prolongado en pantalla
    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()

    // Define la clave del intent utilizada para recibir el identificador del reporte
    companion object {
        const val EXTRA_ID = "reporte_id"
    }
}