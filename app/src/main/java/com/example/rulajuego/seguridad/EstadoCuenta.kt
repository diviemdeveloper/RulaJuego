// ==========================================================================
// ARCHIVO: seguridad/EstadoCuenta.kt
// QUÉ ES: la comprobación que se hace cada vez que se vuelve a la pantalla de
// inicio (MainActivity.onResume):
//   1) ¿la cuenta está EXPULSADA?   -> ventana con el motivo y se cierra la sesión
//   2) ¿la cuenta está SUSPENDIDA?  -> ventana con la fecha de fin y se cierra la sesión
//   3) si no hay sanción            -> se comprueba que ha aceptado los términos (Legal.kt)
// Aunque alguien se saltara esta ventana, las reglas de Firestore ya impiden
// escribir nada a una cuenta sancionada.
// ==========================================================================
package com.example.rulajuego.seguridad

// IMPORTS: diálogos, Sesion, Firestore y fechas.
import android.app.Activity
import androidx.appcompat.app.AlertDialog
import com.example.rulajuego.Sesion
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// "object" = solo hay uno en toda la app.
object EstadoCuenta {
    // mostrando = si ya hay una ventana abierta (para no abrir dos a la vez).
    private var mostrando = false

    // COMPROBAR EL ESTADO DE LA CUENTA.
    fun comprobar(actividad: Activity) {
        // Si es invitado o ya hay una ventana abierta, no hacemos nada.
        val uid = Sesion.uid() ?: return
        if (mostrando) return

        // Leemos el perfil del usuario.
        FirebaseFirestore.getInstance().collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                // Si la pantalla se está cerrando mientras tanto, no mostramos nada.
                if (actividad.isFinishing || mostrando) return@addOnSuccessListener

                // El motivo de la sanción como " por: Spam" (o vacío si no hay).
                val motivo = doc.getString("motivoSancion")?.let { " por: $it" } ?: ""

                // Hasta cuándo está suspendido (null si no lo está).
                val hasta = doc.getTimestamp("suspendidoHasta")?.toDate()
                when {
                    // EXPULSADO (baneado = true).
                    doc.getBoolean("baneado") == true -> sancion(actividad,
                        "Cuenta expulsada",
                        "Tu cuenta ha sido expulsada de RulaJuego$motivo.\n\nSi crees que es un error, escríbenos.")

                    // SUSPENDIDO: la fecha de fin es posterior a ahora (after(Date()) = después de hoy).
                    hasta != null && hasta.after(Date()) -> sancion(actividad,
                        "Cuenta suspendida",
                        "Tu cuenta está suspendida hasta el " +
                                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(hasta) +
                                "$motivo.\n\nHasta entonces no podrás publicar, chatear ni pedir juegos.")

                    // Sin sanción: comprobamos los términos.
                    else -> com.example.rulajuego.legal.Legal.comprobar(actividad)
                }
            }
    }

    // VENTANA DE SANCIÓN:
    // setCancelable(false) = no se puede cerrar tocando fuera; hay que pulsar "Aceptar".
    private fun sancion(actividad: Activity, titulo: String, mensaje: String) {
        mostrando = true
        AlertDialog.Builder(actividad)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setCancelable(false)

            // Al aceptar: cerramos la sesión y recargamos la pantalla (recreate) para que se vea como invitado.
            .setPositiveButton("Aceptar") { _, _ ->
                mostrando = false
                Sesion.cerrarSesion(actividad)
                actividad.recreate()
            }
            .show()
    }
}
