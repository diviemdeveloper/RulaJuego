package com.example.rulajuego.seguridad

import android.app.Activity
import androidx.appcompat.app.AlertDialog
import com.example.rulajuego.Sesion
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Verifica si la cuenta del usuario está expulsada, suspendida o pendiente de aceptar términos legales
object EstadoCuenta {
    // Evita mostrar múltiples ventanas de sanción simultáneamente
    private var mostrando = false

    // Consulta en Firestore el estado de la cuenta activa y aplica las restricciones correspondientes
    fun comprobar(actividad: Activity) {
        // Omite la comprobación si no hay sesión iniciada o si ya hay un diálogo abierto
        val uid = Sesion.uid() ?: return
        if (mostrando) return

        // Obtiene el documento del usuario desde Firestore para revisar posibles sanciones
        FirebaseFirestore.getInstance().collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                // Cancela la operación si la pantalla está cerrándose o ya se muestra un aviso
                if (actividad.isFinishing || mostrando) return@addOnSuccessListener

                // Formatea el motivo de la sanción si existe en el documento
                val motivo = doc.getString("motivoSancion")?.let { " por: $it" } ?: ""

                // Obtiene la fecha límite de suspensión si está definida
                val hasta = doc.getTimestamp("suspendidoHasta")?.toDate()
                when {
                    // Muestra el diálogo de expulsión permanente si la cuenta está baneada
                    doc.getBoolean("baneado") == true -> sancion(actividad,
                        "Cuenta expulsada",
                        "Tu cuenta ha sido expulsada de RulaJuego$motivo.\n\nSi crees que es un error, escríbenos.")

                    // Muestra el diálogo de suspensión temporal si la fecha límite aún no ha vencido
                    hasta != null && hasta.after(Date()) -> sancion(actividad,
                        "Cuenta suspendida",
                        "Tu cuenta está suspendida hasta el " +
                                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(hasta) +
                                "$motivo.\n\nHasta entonces no podrás publicar, chatear ni pedir juegos.")

                    // Verifica la aceptación de los términos legales si la cuenta no tiene sanciones
                    else -> com.example.rulajuego.legal.Legal.comprobar(actividad)
                }
            }
    }

    // Muestra un diálogo informativo bloqueante que cierra la sesión y recarga la pantalla
    private fun sancion(actividad: Activity, titulo: String, mensaje: String) {
        mostrando = true
        AlertDialog.Builder(actividad)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setCancelable(false)

            // Cierra la sesión actual y reinicia la actividad para volver al modo invitado al aceptar
            .setPositiveButton("Aceptar") { _, _ ->
                mostrando = false
                Sesion.cerrarSesion(actividad)
                actividad.recreate()
            }
            .show()
    }
}