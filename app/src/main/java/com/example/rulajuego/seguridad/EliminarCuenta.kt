package com.example.rulajuego.seguridad

import android.app.Activity
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.example.rulajuego.Sesion
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot

// Eliminar mi cuenta (Ajustes). Se borran el acceso, el perfil privado, los juegos y los bloqueos;
// el perfil público queda como "Usuario eliminado" sin foto ni ciudad. Los chats, solicitudes
// y reportes se conservan sin datos de perfil (son también de la otra persona y del registro de seguridad).
object EliminarCuenta {

    const val NOMBRE_ELIMINADO = "Usuario eliminado"

    fun pedir(actividad: Activity, alTerminar: () -> Unit) {
        val clave = EditText(actividad).apply {
            hint = "Tu contraseña"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val contenido = LinearLayout(actividad).apply {
            val margen = (20 * actividad.resources.displayMetrics.density).toInt()
            setPadding(margen, margen / 2, margen, 0)
            addView(clave)
        }
        AlertDialog.Builder(actividad)
            .setTitle("Eliminar mi cuenta")
            .setMessage("Se borrarán tu acceso, tu dirección, tus juegos publicados y tus bloqueos. " +
                    "Tus mensajes en chats y tus solicitudes se conservan como \"$NOMBRE_ELIMINADO\".\n\n" +
                    "No se puede deshacer. Escribe tu contraseña para confirmarlo.")
            .setView(contenido)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar cuenta") { _, _ -> eliminar(actividad, clave.text.toString(), alTerminar) }
            .show()
    }

    private fun eliminar(actividad: Activity, clave: String, alTerminar: () -> Unit) {
        val usuario = FirebaseAuth.getInstance().currentUser ?: return
        val correo = usuario.email ?: return
        if (clave.isEmpty()) return aviso(actividad, "Escribe tu contraseña")
        aviso(actividad, "Eliminando la cuenta...")
        // Firebase solo deja borrar la cuenta si se acaba de confirmar la contraseña
        usuario.reauthenticate(EmailAuthProvider.getCredential(correo, clave))
            .continueWithTask { t ->
                if (!t.isSuccessful) throw t.exception!!
                borrarDatos(usuario.uid)
            }
            .continueWithTask { t ->
                if (!t.isSuccessful) throw t.exception!!
                usuario.delete()
            }
            .addOnSuccessListener {
                Sesion.cerrarSesion(actividad)
                aviso(actividad, "Tu cuenta se ha eliminado")
                alTerminar()
            }
            .addOnFailureListener { e ->
                aviso(actividad, if (e is FirebaseAuthInvalidCredentialsException) "La contraseña no es correcta"
                else "No se pudo eliminar la cuenta: ${e.message}")
            }
    }

    private fun borrarDatos(uid: String): Task<Void> {
        val db = FirebaseFirestore.getInstance()
        val perfil = db.collection("usuarios").document(uid)
        // pasos que pueden fallar sin impedir el borrado (por ejemplo, un chat con alguien que me bloqueó)
        val pasos = listOf(
            db.collection("juegos").whereEqualTo("duenoId", uid).get().continueWithTask { borrarTodos(it) },
            perfil.collection("bloqueados").get().continueWithTask { borrarTodos(it) },
            db.collection("chats").whereArrayContains("participantes", uid).get().continueWithTask { t ->
                val chats = if (t.isSuccessful) t.result.documents else emptyList()
                Tasks.whenAllComplete(chats.map { chat ->
                    val campo = if (chat.getString("duenoId") == uid) "duenoNombre" else "interesadoNombre"
                    chat.reference.update(campo, NOMBRE_ELIMINADO)
                })
            }
        )
        return Tasks.whenAllComplete(pasos).continueWithTask {
            db.batch()
                .update(perfil, mapOf(
                    "username" to NOMBRE_ELIMINADO,
                    "ciudad" to "",
                    "foto" to FieldValue.delete(),
                    "eliminado" to true
                ))
                .delete(perfil.collection("privado").document("perfil"))
                .commit()
        }
    }

    private fun borrarTodos(consulta: Task<QuerySnapshot>): Task<Void> {
        if (!consulta.isSuccessful || consulta.result.isEmpty) return Tasks.forResult<Void>(null)
        val lote = FirebaseFirestore.getInstance().batch()
        consulta.result.documents.forEach { lote.delete(it.reference) }
        return lote.commit()
    }

    private fun aviso(actividad: Activity, texto: String) =
        Toast.makeText(actividad, texto, Toast.LENGTH_LONG).show()
}
