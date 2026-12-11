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

// Gestiona el proceso completo de eliminación de cuenta y anonimización de datos del usuario
object EliminarCuenta {
    // Define el nombre genérico que sustituye al del usuario tras eliminar su cuenta
    const val NOMBRE_ELIMINADO = "Usuario eliminado"

    // Muestra el diálogo de confirmación solicitando la contraseña actual antes de borrar la cuenta
    fun pedir(actividad: Activity, alTerminar: () -> Unit) {
        // Crea el campo de texto oculto para introducir la contraseña
        val clave = EditText(actividad).apply {
            hint = "Tu contraseña"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        // Envuelve el campo de contraseña en un contenedor con márgenes interiores
        val contenido = LinearLayout(actividad).apply {
            val margen = (20 * actividad.resources.displayMetrics.density).toInt()
            setPadding(margen, margen / 2, margen, 0)
            addView(clave)
        }

        // Construye y muestra el diálogo de advertencia con las acciones de cancelar o confirmar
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

    // Reautentica al usuario, elimina sus datos en Firestore y borra su cuenta de Firebase
    private fun eliminar(actividad: Activity, clave: String, alTerminar: () -> Unit) {
        // Obtiene el usuario autenticado y valida que haya introducido su contraseña
        val usuario = FirebaseAuth.getInstance().currentUser ?: return
        val correo = usuario.email ?: return
        if (clave.isEmpty()) return aviso(actividad, "Escribe tu contraseña")
        aviso(actividad, "Eliminando la cuenta...")

        // Reautentica al usuario con sus credenciales actuales como requisito de seguridad
        usuario.reauthenticate(EmailAuthProvider.getCredential(correo, clave))

            // Borra los datos personales y juegos del usuario en Firestore si la clave coincide
            .continueWithTask { t ->
                if (!t.isSuccessful) throw t.exception!!
                borrarDatos(usuario.uid)
            }

            // Elimina definitivamente la cuenta del servicio de autenticación de Firebase
            .continueWithTask { t ->
                if (!t.isSuccessful) throw t.exception!!
                usuario.delete()
            }

            // Cierra la sesión local, notifica al usuario y ejecuta la acción final
            .addOnSuccessListener {
                Sesion.cerrarSesion(actividad)
                aviso(actividad, "Tu cuenta se ha eliminado")
                alTerminar()
            }

            // Muestra un aviso indicando si la contraseña falló o si ocurrió otro error
            .addOnFailureListener { e ->
                aviso(actividad, if (e is FirebaseAuthInvalidCredentialsException) "La contraseña no es correcta"
                else "No se pudo eliminar la cuenta: ${e.message}")
            }
    }

    // Elimina los juegos, bloqueos y datos privados del usuario y anonimiza su perfil y chats
    private fun borrarDatos(uid: String): Task<Void> {
        val db = FirebaseFirestore.getInstance()
        val perfil = db.collection("usuarios").document(uid)

        // Ejecuta en paralelo el borrado de juegos, bloqueos y la anonimización de chats
        val pasos = listOf(
            // Elimina todos los juegos publicados por el usuario
            db.collection("juegos").whereEqualTo("duenoId", uid).get().continueWithTask { borrarTodos(it) },

            // Elimina la subcolección completa de usuarios bloqueados
            perfil.collection("bloqueados").get().continueWithTask { borrarTodos(it) },

            // Sustituye el nombre del usuario por el genérico en todas sus conversaciones activas
            db.collection("chats").whereArrayContains("participantes", uid).get().continueWithTask { t ->
                val chats = if (t.isSuccessful) t.result.documents else emptyList()
                Tasks.whenAllComplete(chats.map { chat ->
                    val campo = if (chat.getString("duenoId") == uid) "duenoNombre" else "interesadoNombre"
                    chat.reference.update(campo, NOMBRE_ELIMINADO)
                })
            }
        )

        // Anonimiza el perfil público y elimina el documento privado en una operación por lotes
        return Tasks.whenAllComplete(pasos).continueWithTask {
            db.batch()

                // Borra la foto y ciudad del perfil público dejando el nombre genérico
                .update(perfil, mapOf(
                    "username" to NOMBRE_ELIMINADO,
                    "ciudad" to "",
                    "foto" to FieldValue.delete(),
                    "eliminado" to true
                ))

                // Elimina el documento privado que contiene el correo y la dirección
                .delete(perfil.collection("privado").document("perfil"))
                .commit()
        }
    }

    // Elimina en un único lote todos los documentos devueltos por una consulta de Firestore
    private fun borrarTodos(consulta: Task<QuerySnapshot>): Task<Void> {
        if (!consulta.isSuccessful || consulta.result.isEmpty) return Tasks.forResult<Void>(null)
        val lote = FirebaseFirestore.getInstance().batch()
        consulta.result.documents.forEach { lote.delete(it.reference) }
        return lote.commit()
    }

    // Muestra un mensaje flotante prolongado en pantalla
    private fun aviso(actividad: Activity, texto: String) =
        Toast.makeText(actividad, texto, Toast.LENGTH_LONG).show()
}