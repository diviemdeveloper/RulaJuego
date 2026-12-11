// ==========================================================================
// ARCHIVO: seguridad/OpcionesUsuario.kt
// QUÉ ES: los DIÁLOGOS para actuar sobre otro usuario: bloquear, desbloquear
// y reportar. Se abren desde el botón ⋮ de la ficha técnica y del chat.
// Todos los diálogos se construyen por código (no tienen XML).
// ==========================================================================
package com.example.rulajuego.seguridad

// IMPORTS: vistas para construir el formulario (grupo de opciones, casilla, campo de texto...) y diálogos.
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

// "object" = solo hay uno en toda la app.
object OpcionesUsuario {
    // MENÚ PRINCIPAL sobre otro usuario.
    // Parámetros:
    // - actividad: la pantalla desde la que se abre
    // - otroUid / otroNombre: la persona sobre la que actuamos
    // - origen: desde dónde se reporta (juego o chat); por defecto, vacío
    // - despues: qué hacer si se le bloquea (el chat lo usa para cerrarse); por defecto, nada
    fun mostrar(
        actividad: Activity, otroUid: String, otroNombre: String,
        origen: OrigenReporte = OrigenReporte(), despues: () -> Unit = {}
    ) {
        // Si no sabemos quién es, no hacemos nada.
        if (otroUid.isEmpty()) return

        // ¿Ya está bloqueado? Según eso, la primera opción dice "Bloquear" o "Desbloquear".
        val bloqueado = Bloqueos.estaBloqueado(otroUid)
        val opciones = arrayOf(
            if (bloqueado) "Desbloquear a $otroNombre" else "Bloquear a $otroNombre",
            "Reportar a $otroNombre"
        )

        // Diálogo con las dos opciones. setItems muestra una lista; "i" es la posición tocada.
        AlertDialog.Builder(actividad)
            .setTitle(otroNombre)
            .setItems(opciones) { _, i ->
                when {
                    // Opción 2 (posición 1): reportar.
                    i == 1 -> reportar(actividad, otroUid, otroNombre, origen, despues)

                    // Opción 1 si ya está bloqueado: desbloquear.
                    bloqueado -> desbloquear(actividad, otroUid, otroNombre)

                    // Opción 1 si no: pedir confirmación para bloquear.
                    else -> confirmarBloqueo(actividad, otroUid, otroNombre, despues)
                }
            }
            .show()
    }

    // CONFIRMAR EL BLOQUEO: explica qué pasa al bloquear y pregunta "Cancelar / Bloquear".
    fun confirmarBloqueo(actividad: Activity, otroUid: String, otroNombre: String, despues: () -> Unit = {}) {
        AlertDialog.Builder(actividad)
            .setTitle("¿Bloquear a $otroNombre?")
            .setMessage("Dejarás de ver sus juegos y sus chats, y no podrá escribirte ni pedirte juegos. " +
                    "No se le avisará. Puedes desbloquearlo en Ajustes.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Bloquear") { _, _ -> bloquear(actividad, otroUid, otroNombre, despues) }
            .show()
    }

    // BLOQUEAR: lo guarda (Bloqueos.kt); si sale bien, avisa y ejecuta "despues".
    private fun bloquear(actividad: Activity, otroUid: String, otroNombre: String, despues: () -> Unit) {
        Bloqueos.bloquear(otroUid, otroNombre)
            .addOnSuccessListener {
                aviso(actividad, "Has bloqueado a $otroNombre")
                despues()
            }
            .addOnFailureListener { e -> aviso(actividad, "No se pudo bloquear: ${e.message}") }
    }

    // DESBLOQUEAR: lo quita y avisa. También lo usa Ajustes.
    fun desbloquear(actividad: Activity, otroUid: String, otroNombre: String) {
        Bloqueos.desbloquear(otroUid)
            .addOnSuccessListener { aviso(actividad, "Has desbloqueado a $otroNombre") }
            .addOnFailureListener { e -> aviso(actividad, "No se pudo desbloquear: ${e.message}") }
    }

    // FORMULARIO DE REPORTE.
    fun reportar(
        actividad: Activity, otroUid: String, otroNombre: String,
        origen: OrigenReporte = OrigenReporte(), despues: () -> Unit = {}
    ) {
        // Margen de 20 dp convertido a píxeles (density = cuántos píxeles tiene un dp en este móvil).
        val margen = (20 * actividad.resources.displayMetrics.density).toInt()

        // 1) LOS MOTIVOS: la lista de pares (clave, texto) de Reportes.kt.
        val motivos = Reportes.MOTIVOS.toList()

        // Un RadioGroup = grupo de opciones donde solo se puede marcar UNA.
        val grupo = RadioGroup(actividad)

        // Un RadioButton por motivo. Le damos id 1, 2, 3... para saber luego cuál se eligió.
        motivos.forEachIndexed { i, (_, texto) ->
            grupo.addView(RadioButton(actividad).apply { id = i + 1; text = texto })
        }

        // 2) LA DESCRIPCIÓN: campo de varias líneas, empieza con mayúscula y como mucho 500 caracteres.
        val descripcion = EditText(actividad).apply {
            hint = "Cuéntanos qué ha pasado (opcional)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
            maxLines = 5
            filters = arrayOf(InputFilter.LengthFilter(500))
        }

        // 3) LA CASILLA "Bloquear también": desmarcada por defecto y oculta si ya está bloqueado.
        val yaBloqueado = Bloqueos.estaBloqueado(otroUid)
        val bloquearTambien = CheckBox(actividad).apply {
            text = "Bloquear también a $otroNombre"
            isChecked = false
            visibility = if (yaBloqueado) android.view.View.GONE else android.view.View.VISIBLE
        }

        // 4) Juntamos todo en una columna con margen...
        val contenido = LinearLayout(actividad).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(margen, margen / 2, margen, 0)
            addView(grupo)
            addView(descripcion)
            addView(bloquearTambien)
        }

        // ...dentro de un ScrollView, por si no cabe en la pantalla.
        val scroll = ScrollView(actividad).apply {
            addView(contenido, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        // 5) EL DIÁLOGO. El botón "Enviar reporte" se crea sin acción (null) a propósito:
        // así podemos comprobar los datos SIN que el diálogo se cierre solo.
        // create() lo construye pero todavía no lo muestra.
        val dialogo = AlertDialog.Builder(actividad)
            .setTitle("Reportar a $otroNombre")
            .setView(scroll)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Enviar reporte", null)
            .create()

        // Cuando el diálogo ya se ve, cogemos su botón "Enviar reporte" y le damos la acción:
        dialogo.setOnShowListener {
            val enviar = dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
            enviar.setOnClickListener {
                // a) ¿Qué motivo se ha marcado? -1 = ninguno -> avisamos y no cerramos.
                val elegido = grupo.checkedRadioButtonId
                if (elegido == -1) return@setOnClickListener aviso(actividad, "Elige un motivo")

                // b) La clave del motivo elegido (los ids empezaban en 1, la lista en 0).
                val motivo = motivos[elegido - 1].first
                val texto = descripcion.text.toString().trim()

                // c) Si el motivo es "Otro", la descripción es obligatoria.
                if (motivo == "otro" && texto.isEmpty()) {
                    descripcion.error = "Explica el motivo"
                    return@setOnClickListener
                }

                // d) Desactivamos el botón y enviamos el reporte (Reportes.kt).
                enviar.isEnabled = false
                Reportes.crear(otroUid, otroNombre, motivo, texto, origen,

                    // Si va bien: cerramos el diálogo, avisamos y, si se marcó la casilla, bloqueamos.
                    alTerminar = {
                        dialogo.dismiss()
                        aviso(actividad, "Reporte enviado. Lo revisará un administrador.")
                        if (bloquearTambien.isChecked && !yaBloqueado) bloquear(actividad, otroUid, otroNombre, despues)
                    },

                    // Si falla (o ya había un reporte abierto): reactivamos el botón y mostramos el motivo.
                    alFallar = { mensaje ->
                        enviar.isEnabled = true
                        aviso(actividad, mensaje)
                    })
            }
        }

        // Mostramos el diálogo.
        dialogo.show()
    }

    // Mensaje flotante (Toast).
    private fun aviso(actividad: Activity, texto: String) =
        Toast.makeText(actividad, texto, Toast.LENGTH_LONG).show()
}
