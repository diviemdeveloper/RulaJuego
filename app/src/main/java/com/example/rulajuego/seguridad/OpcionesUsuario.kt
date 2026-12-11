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

// Gestiona los diálogos para bloquear, desbloquear o reportar a otro usuario
object OpcionesUsuario {
    // Muestra el menú de acciones disponibles sobre otro usuario
    fun mostrar(
        actividad: Activity, otroUid: String, otroNombre: String,
        origen: OrigenReporte = OrigenReporte(), despues: () -> Unit = {}
    ) {
        // Detiene la ejecución si el identificador del usuario está vacío
        if (otroUid.isEmpty()) return

        // Define las opciones del menú según si el usuario ya está bloqueado o no
        val bloqueado = Bloqueos.estaBloqueado(otroUid)
        val opciones = arrayOf(
            if (bloqueado) "Desbloquear a $otroNombre" else "Bloquear a $otroNombre",
            "Reportar a $otroNombre"
        )

        // Muestra el diálogo con la lista de opciones y ejecuta la acción seleccionada
        AlertDialog.Builder(actividad)
            .setTitle(otroNombre)
            .setItems(opciones) { _, i ->
                when {
                    // Abre el formulario de reporte si se pulsa la segunda opción
                    i == 1 -> reportar(actividad, otroUid, otroNombre, origen, despues)

                    // Desbloquea al usuario si ya estaba bloqueado previamente
                    bloqueado -> desbloquear(actividad, otroUid, otroNombre)

                    // Solicita confirmación antes de bloquear al usuario
                    else -> confirmarBloqueo(actividad, otroUid, otroNombre, despues)
                }
            }
            .show()
    }

    // Muestra un diálogo de confirmación explicando las consecuencias de bloquear a un usuario
    fun confirmarBloqueo(actividad: Activity, otroUid: String, otroNombre: String, despues: () -> Unit = {}) {
        AlertDialog.Builder(actividad)
            .setTitle("¿Bloquear a $otroNombre?")
            .setMessage("Dejarás de ver sus juegos y sus chats, y no podrá escribirte ni pedirte juegos. " +
                    "No se le avisará. Puedes desbloquearlo en Ajustes.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Bloquear") { _, _ -> bloquear(actividad, otroUid, otroNombre, despues) }
            .show()
    }

    // Ejecuta el bloqueo en Firestore, muestra un aviso y lanza la acción posterior
    private fun bloquear(actividad: Activity, otroUid: String, otroNombre: String, despues: () -> Unit) {
        Bloqueos.bloquear(otroUid, otroNombre)
            .addOnSuccessListener {
                aviso(actividad, "Has bloqueado a $otroNombre")
                despues()
            }
            .addOnFailureListener { e -> aviso(actividad, "No se pudo bloquear: ${e.message}") }
    }

    // Elimina el bloqueo de un usuario y notifica el resultado en pantalla
    fun desbloquear(actividad: Activity, otroUid: String, otroNombre: String) {
        Bloqueos.desbloquear(otroUid)
            .addOnSuccessListener { aviso(actividad, "Has desbloqueado a $otroNombre") }
            .addOnFailureListener { e -> aviso(actividad, "No se pudo desbloquear: ${e.message}") }
    }

    // Construye y muestra el formulario modal para reportar a un usuario
    fun reportar(
        actividad: Activity, otroUid: String, otroNombre: String,
        origen: OrigenReporte = OrigenReporte(), despues: () -> Unit = {}
    ) {
        // Calcula el margen interior en píxeles a partir de la densidad de pantalla
        val margen = (20 * actividad.resources.displayMetrics.density).toInt()

        // Obtiene la lista de motivos predefinidos para el reporte
        val motivos = Reportes.MOTIVOS.toList()

        // Crea el grupo de selección única para los motivos del reporte
        val grupo = RadioGroup(actividad)

        // Añade un botón de opción por cada motivo asignándole un identificador correlativo
        motivos.forEachIndexed { i, (_, texto) ->
            grupo.addView(RadioButton(actividad).apply { id = i + 1; text = texto })
        }

        // Crea el campo de texto multilínea opcional para detallar lo ocurrido
        val descripcion = EditText(actividad).apply {
            hint = "Cuéntanos qué ha pasado (opcional)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
            maxLines = 5
            filters = arrayOf(InputFilter.LengthFilter(500))
        }

        // Crea la casilla opcional para bloquear también al usuario si aún no lo está
        val yaBloqueado = Bloqueos.estaBloqueado(otroUid)
        val bloquearTambien = CheckBox(actividad).apply {
            text = "Bloquear también a $otroNombre"
            isChecked = false
            visibility = if (yaBloqueado) android.view.View.GONE else android.view.View.VISIBLE
        }

        // Agrupa los elementos del formulario dentro de una columna con márgenes
        val contenido = LinearLayout(actividad).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(margen, margen / 2, margen, 0)
            addView(grupo)
            addView(descripcion)
            addView(bloquearTambien)
        }

        // Envuelve el formulario en un contenedor desplazable para pantallas pequeñas
        val scroll = ScrollView(actividad).apply {
            addView(contenido, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        // Construye el diálogo sin acción automática en el botón de envío para validar antes de cerrar
        val dialogo = AlertDialog.Builder(actividad)
            .setTitle("Reportar a $otroNombre")
            .setView(scroll)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Enviar reporte", null)
            .create()

        // Configura la validación y el envío del reporte una vez mostrado el diálogo
        dialogo.setOnShowListener {
            val enviar = dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
            enviar.setOnClickListener {
                // Verifica que el usuario haya seleccionado al menos un motivo
                val elegido = grupo.checkedRadioButtonId
                if (elegido == -1) return@setOnClickListener aviso(actividad, "Elige un motivo")

                // Extrae la clave del motivo seleccionado y el texto descriptivo
                val motivo = motivos[elegido - 1].first
                val texto = descripcion.text.toString().trim()

                // Exige rellenar la descripción si el motivo elegido es otro
                if (motivo == "otro" && texto.isEmpty()) {
                    descripcion.error = "Explica el motivo"
                    return@setOnClickListener
                }

                // Desactiva el botón de envío y registra el reporte en Firestore
                enviar.isEnabled = false
                Reportes.crear(otroUid, otroNombre, motivo, texto, origen,

                    // Cierra el diálogo, avisa al usuario y ejecuta el bloqueo si se marcó la casilla
                    alTerminar = {
                        dialogo.dismiss()
                        aviso(actividad, "Reporte enviado. Lo revisará un administrador.")
                        if (bloquearTambien.isChecked && !yaBloqueado) bloquear(actividad, otroUid, otroNombre, despues)
                    },

                    // Reactiva el botón y muestra el motivo del error si falla el envío
                    alFallar = { mensaje ->
                        enviar.isEnabled = true
                        aviso(actividad, mensaje)
                    })
            }
        }

        // Muestra el diálogo de reporte en pantalla
        dialogo.show()
    }

    // Muestra un mensaje flotante prolongado en pantalla
    private fun aviso(actividad: Activity, texto: String) =
        Toast.makeText(actividad, texto, Toast.LENGTH_LONG).show()
}