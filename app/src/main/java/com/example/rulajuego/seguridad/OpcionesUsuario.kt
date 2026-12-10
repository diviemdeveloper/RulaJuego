package com.example.rulajuego.seguridad

import android.app.Activity
import android.text.InputFilter
import android.text.InputType
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog

// Menú de opciones sobre otro usuario (desde la ficha de un juego o desde el chat):
// bloquear o desbloquear, y reportar.
object OpcionesUsuario {

    // despues: se llama si se bloquea a la persona (por ejemplo, para cerrar el chat)
    fun mostrar(
        actividad: Activity, otroUid: String, otroNombre: String,
        origen: OrigenReporte = OrigenReporte(), despues: () -> Unit = {}
    ) {
        if (otroUid.isEmpty()) return
        val bloqueado = Bloqueos.estaBloqueado(otroUid)
        val opciones = arrayOf(
            if (bloqueado) "Desbloquear a $otroNombre" else "Bloquear a $otroNombre",
            "Reportar a $otroNombre"
        )
        AlertDialog.Builder(actividad)
            .setTitle(otroNombre)
            .setItems(opciones) { _, i ->
                when {
                    i == 1 -> reportar(actividad, otroUid, otroNombre, origen, despues)
                    bloqueado -> desbloquear(actividad, otroUid, otroNombre)
                    else -> confirmarBloqueo(actividad, otroUid, otroNombre, despues)
                }
            }
            .show()
    }

    fun confirmarBloqueo(actividad: Activity, otroUid: String, otroNombre: String, despues: () -> Unit = {}) {
        AlertDialog.Builder(actividad)
            .setTitle("¿Bloquear a $otroNombre?")
            .setMessage("Dejarás de ver sus juegos y sus chats, y no podrá escribirte ni pedirte juegos. " +
                    "No se le avisará. Puedes desbloquearlo en Ajustes.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Bloquear") { _, _ -> bloquear(actividad, otroUid, otroNombre, despues) }
            .show()
    }

    private fun bloquear(actividad: Activity, otroUid: String, otroNombre: String, despues: () -> Unit) {
        Bloqueos.bloquear(otroUid, otroNombre)
            .addOnSuccessListener {
                aviso(actividad, "Has bloqueado a $otroNombre")
                despues()
            }
            .addOnFailureListener { e -> aviso(actividad, "No se pudo bloquear: ${e.message}") }
    }

    fun desbloquear(actividad: Activity, otroUid: String, otroNombre: String) {
        Bloqueos.desbloquear(otroUid)
            .addOnSuccessListener { aviso(actividad, "Has desbloqueado a $otroNombre") }
            .addOnFailureListener { e -> aviso(actividad, "No se pudo desbloquear: ${e.message}") }
    }

    // Formulario de reporte: motivo, descripción y "Bloquear también" (desmarcado)
    fun reportar(
        actividad: Activity, otroUid: String, otroNombre: String,
        origen: OrigenReporte = OrigenReporte(), despues: () -> Unit = {}
    ) {
        val margen = (20 * actividad.resources.displayMetrics.density).toInt()
        val motivos = Reportes.MOTIVOS.toList()
        val grupo = RadioGroup(actividad)
        motivos.forEachIndexed { i, (_, texto) ->
            grupo.addView(RadioButton(actividad).apply { id = i + 1; text = texto })
        }
        val descripcion = EditText(actividad).apply {
            hint = "Cuéntanos qué ha pasado (opcional)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
            maxLines = 5
            filters = arrayOf(InputFilter.LengthFilter(500))
        }
        val yaBloqueado = Bloqueos.estaBloqueado(otroUid)
        val bloquearTambien = CheckBox(actividad).apply {
            text = "Bloquear también a $otroNombre"
            isChecked = false
            visibility = if (yaBloqueado) android.view.View.GONE else android.view.View.VISIBLE
        }
        val contenido = LinearLayout(actividad).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(margen, margen / 2, margen, 0)
            addView(grupo)
            addView(descripcion)
            addView(bloquearTambien)
        }
        val scroll = ScrollView(actividad).apply {
            addView(contenido, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        val dialogo = AlertDialog.Builder(actividad)
            .setTitle("Reportar a $otroNombre")
            .setView(scroll)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Enviar reporte", null) // se valida antes de cerrar
            .create()
        dialogo.setOnShowListener {
            val enviar = dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
            enviar.setOnClickListener {
                val elegido = grupo.checkedRadioButtonId
                if (elegido == -1) return@setOnClickListener aviso(actividad, "Elige un motivo")
                val motivo = motivos[elegido - 1].first
                val texto = descripcion.text.toString().trim()
                if (motivo == "otro" && texto.isEmpty()) {
                    descripcion.error = "Explica el motivo"
                    return@setOnClickListener
                }
                enviar.isEnabled = false
                Reportes.crear(otroUid, otroNombre, motivo, texto, origen,
                    alTerminar = {
                        dialogo.dismiss()
                        aviso(actividad, "Reporte enviado. Lo revisará un administrador.")
                        if (bloquearTambien.isChecked && !yaBloqueado) bloquear(actividad, otroUid, otroNombre, despues)
                    },
                    alFallar = { mensaje ->
                        enviar.isEnabled = true
                        aviso(actividad, mensaje)
                    })
            }
        }
        dialogo.show()
    }

    private fun aviso(actividad: Activity, texto: String) =
        Toast.makeText(actividad, texto, Toast.LENGTH_LONG).show()
}
