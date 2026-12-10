package com.example.rulajuego.seguridad

import android.app.Activity
import androidx.appcompat.app.AlertDialog
import com.example.rulajuego.Sesion
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Al entrar en la app se comprueba si la cuenta tiene una sanción o un aviso del administrador.
// Expulsión o suspensión: se explica el motivo y se cierra la sesión (las reglas ya le impiden escribir).
// Los avisos ahora llegan al chat "Equipo de RulaJuego"; el campo aviso solo queda por compatibilidad.
object EstadoCuenta {

    private var mostrando = false

    fun comprobar(actividad: Activity) {
        val uid = Sesion.uid() ?: return
        if (mostrando) return
        FirebaseFirestore.getInstance().collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                if (actividad.isFinishing || mostrando) return@addOnSuccessListener
                val motivo = doc.getString("motivoSancion")?.let { " por: $it" } ?: ""
                val hasta = doc.getTimestamp("suspendidoHasta")?.toDate()
                val aviso = doc.getString("aviso") ?: ""
                when {
                    doc.getBoolean("baneado") == true -> sancion(actividad,
                        "Cuenta expulsada",
                        "Tu cuenta ha sido expulsada de RulaJuego$motivo.\n\nSi crees que es un error, escríbenos.")
                    hasta != null && hasta.after(Date()) -> sancion(actividad,
                        "Cuenta suspendida",
                        "Tu cuenta está suspendida hasta el " +
                                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(hasta) +
                                "$motivo.\n\nHasta entonces no podrás publicar, chatear ni pedir juegos.")
                    aviso.isEmpty() -> com.example.rulajuego.legal.Legal.comprobar(actividad)
                    else -> {
                        mostrando = true
                        AlertDialog.Builder(actividad)
                            .setTitle("Aviso de RulaJuego")
                            .setMessage(aviso)
                            .setCancelable(false)
                            .setPositiveButton("Entendido") { _, _ ->
                                mostrando = false
                                doc.reference.update("aviso", FieldValue.delete())
                            }
                            .show()
                    }
                }
            }
    }

    private fun sancion(actividad: Activity, titulo: String, mensaje: String) {
        mostrando = true
        AlertDialog.Builder(actividad)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setCancelable(false)
            .setPositiveButton("Aceptar") { _, _ ->
                mostrando = false
                Sesion.cerrarSesion(actividad)
                actividad.recreate() // vuelve a pintar la pantalla como invitado
            }
            .show()
    }
}
