// ==========================================================================
// ARCHIVO: admin/ReporteActivity.kt
// QUÉ ES: el DETALLE DE UN REPORTE para el administrador:
//   - datos: motivo, estado, quién reporta y a quién, cuántos reportes acumula,
//     el juego y la descripción
//   - "Ver la conversación" (si se reportó desde un chat)
//   - los botones de decisión: Descartar, Enviar un aviso, Retirar el juego,
//     Suspender 7 días, Suspender 30 días y Expulsar
// SU DISEÑO ESTÁ EN: res/layout/activity_reporte.xml
// ==========================================================================
package com.example.rulajuego.admin

// IMPORTS: vistas, diálogos, la hora de los chats, los textos de Reportes y Firestore.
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

// Esta clase es una pantalla.
class ReporteActivity : AppCompatActivity() {
    // reporte = los datos del reporte (null hasta que llegan); escucha = su mando; id = su identificador.
    private var reporte: ReporteAdmin? = null
    private var escucha: ListenerRegistration? = null
    private var id = ""

    // onCreate = una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reporte)

        // Leemos el id del reporte; si no hay, cerramos.
        id = intent.getStringExtra(EXTRA_ID) ?: ""
        if (id.isEmpty()) return finish()

        // Flecha de volver.
        findViewById<MaterialToolbar>(R.id.reporte_toolbar).setNavigationOnClickListener { finish() }

        // BOTONES:
        // "Ver la conversación".
        findViewById<Button>(R.id.btnVerChat).setOnClickListener { verChat() }

        // "Descartar": confirmación y se cierra sin consecuencias.
        findViewById<Button>(R.id.btnDescartar).setOnClickListener {
            confirmar("descartado", "¿Descartar el reporte? No se tomará ninguna medida.")
        }

        // "Enviar un aviso" y "Retirar el juego": el admin escribe el mensaje que recibirá el usuario.
        findViewById<Button>(R.id.btnAvisar).setOnClickListener { pedirAviso("aviso") }
        findViewById<Button>(R.id.btnRetirarJuego).setOnClickListener { pedirAviso("juego_retirado") }

        // "Suspender 7 días", "Suspender 30 días" y "Expulsar": con confirmación.
        // "reporte?.reportadoNombre" = el nombre, si el reporte ya ha llegado.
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

    // onStart: escuchamos el reporte.
    override fun onStart() {
        super.onStart()
        escucha = Admin.escucharReporte(id) { r ->
            // Cada vez que cambia, lo guardamos y lo pintamos.
            val primeraVez = reporte == null
            reporte = r
            mostrar(r)

            // Solo la primera vez:
            if (primeraVez) {
                // - si estaba pendiente, pasa a "en revisión" (ya lo está mirando un admin);
                if (r.estado == "pendiente") Admin.marcarEnRevision(r.id)

                // - contamos cuántos reportes tiene esa persona en total.
                Admin.contarReportesDe(r.reportadoId) { total ->
                    findViewById<TextView>(R.id.tvDetalleTotal).text =
                        if (total <= 1) "Es su primer reporte" else "Tiene $total reportes de distintas personas"
                }
            }
        }
    }

    // onStop: dejamos de escuchar.
    override fun onStop() {
        super.onStop()
        escucha?.remove()
        escucha = null
    }

    // PINTAR LOS DATOS DEL REPORTE:
    private fun mostrar(r: ReporteAdmin) {
        // motivo; estado ("Pendiente de revisar", "En revisión", "Descartado" o "Resuelto") y fecha;
        findViewById<TextView>(R.id.tvDetalleMotivo).text = r.textoMotivo
        findViewById<TextView>(R.id.tvDetalleEstado).text = "${Reportes.textoEstado(r.estado).let {
            if (r.abierto) it else if (r.estado == "descartado") "Descartado" else "Resuelto"
        }} · ${formatearHora(r.fecha)}"

        // a quién y quién;
        findViewById<TextView>(R.id.tvDetalleReportado).text = "Reportado: ${r.reportadoNombre}"
        findViewById<TextView>(R.id.tvDetalleReportador).text = "Reporta: ${r.reportadorNombre.ifEmpty { "(sin nombre)" }}"

        // el juego (oculto si no hay);
        findViewById<TextView>(R.id.tvDetalleJuego).apply {
            text = "Juego: ${r.juegoTitulo}"
            visibility = if (r.juegoTitulo.isEmpty()) View.GONE else View.VISIBLE
        }

        // la descripción (o "Sin descripción").
        findViewById<TextView>(R.id.tvDetalleDescripcion).text =
            r.descripcion.ifEmpty { "Sin descripción" }

        // "Ver la conversación" solo si hay chat; "Retirar el juego" solo si hay juego.
        findViewById<View>(R.id.btnVerChat).visibility = if (r.chatId.isEmpty()) View.GONE else View.VISIBLE
        findViewById<View>(R.id.btnRetirarJuego).visibility = if (r.juegoId.isEmpty()) View.GONE else View.VISIBLE

        // Si el reporte está ABIERTO se ven los botones de decisión;
        // si está CERRADO se ve la decisión tomada y la nota interna.
        findViewById<View>(R.id.layoutDecision).visibility = if (r.abierto) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvDecisionTomada).apply {
            visibility = if (r.abierto) View.GONE else View.VISIBLE
            text = "Decisión: ${Admin.DECISIONES[r.decision] ?: r.decision}" +
                    if (r.notaAdmin.isNotEmpty()) "\nNota: ${r.notaAdmin}" else ""
        }
    }

    // VER LA CONVERSACIÓN: la leemos (Admin.leerChat) y la mostramos en un diálogo,
    // con una línea en blanco entre mensajes ("\n\n").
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

    // ESCRIBIR EL AVISO (para "aviso" y "juego_retirado"):
    private fun pedirAviso(decision: String) {
        val r = reporte ?: return

        // Un campo de texto ya rellenado con un mensaje de ejemplo que el admin puede cambiar.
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

        // Diálogo con el campo. Al confirmar, aplicamos la decisión con ese texto.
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

    // CONFIRMAR una decisión (descartar, suspender, expulsar) con "Cancelar / Confirmar".
    private fun confirmar(decision: String, mensaje: String) {
        AlertDialog.Builder(this)
            .setMessage(mensaje)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Confirmar") { _, _ -> aplicar(decision, "") }
            .show()
    }

    // APLICAR LA DECISIÓN: cogemos la nota interna y llamamos a Admin.resolver.
    // Al terminar avisamos ("Hecho: ...") o mostramos el error.
    private fun aplicar(decision: String, textoAviso: String) {
        val r = reporte ?: return
        val nota = findViewById<EditText>(R.id.etNotaAdmin).text.toString().trim()
        Admin.resolver(r, decision, nota, textoAviso,
            alTerminar = { aviso("Hecho: ${Admin.DECISIONES[decision]}") },
            alFallar = { e -> aviso("No se pudo aplicar: ${e.message}") })
    }

    // Mensaje flotante (Toast).
    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()

    // EXTRA_ID = la clave para pasar el id del reporte al abrir esta pantalla.
    companion object {
        const val EXTRA_ID = "reporte_id"
    }
}
