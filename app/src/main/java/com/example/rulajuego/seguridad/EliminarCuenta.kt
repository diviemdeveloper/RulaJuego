// ==========================================================================
// ARCHIVO: seguridad/EliminarCuenta.kt
// QUÉ ES: el proceso de "Eliminar mi cuenta" (botón rojo de Ajustes).
// QUÉ SE BORRA: el acceso (la cuenta de Firebase), el perfil privado (correo y
// dirección), los juegos publicados y la lista de bloqueados.
// QUÉ SE CONSERVA SIN DATOS PERSONALES: el perfil público queda como
// "Usuario eliminado" (sin foto ni ciudad); los chats, las solicitudes y los
// reportes se quedan porque también son de la otra persona y del registro de seguridad.
// Así lo explica la Política de privacidad (legal/Legal.kt).
// ==========================================================================
package com.example.rulajuego.seguridad

// IMPORTS: vistas para el diálogo, Sesion, tareas (Task/Tasks), Firebase Authentication y Firestore.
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

// "object" = solo hay uno en toda la app.
object EliminarCuenta {
    // El nombre que queda en lugar del real.
    const val NOMBRE_ELIMINADO = "Usuario eliminado"

    // DIÁLOGO DE CONFIRMACIÓN: explica qué se borra y pide la contraseña.
    fun pedir(actividad: Activity, alTerminar: () -> Unit) {
        // Campo de contraseña (oculta los caracteres).
        val clave = EditText(actividad).apply {
            hint = "Tu contraseña"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        // Lo metemos en una columna con margen de 20 dp.
        val contenido = LinearLayout(actividad).apply {
            val margen = (20 * actividad.resources.displayMetrics.density).toInt()
            setPadding(margen, margen / 2, margen, 0)
            addView(clave)
        }

        // El diálogo: título, explicación, el campo y los botones "Cancelar" / "Eliminar cuenta".
        // "\"" = comillas dentro de un texto; "\n" = salto de línea.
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

    // ELIMINAR LA CUENTA, en 3 pasos encadenados.
    private fun eliminar(actividad: Activity, clave: String, alTerminar: () -> Unit) {
        // Necesitamos el usuario, su correo y la contraseña escrita.
        val usuario = FirebaseAuth.getInstance().currentUser ?: return
        val correo = usuario.email ?: return
        if (clave.isEmpty()) return aviso(actividad, "Escribe tu contraseña")
        aviso(actividad, "Eliminando la cuenta...")

        // PASO 1: comprobar la contraseña. Firebase exige que el usuario se acabe de identificar
        // para poder borrar su cuenta.
        usuario.reauthenticate(EmailAuthProvider.getCredential(correo, clave))

            // PASO 2: si la contraseña es correcta, borramos sus datos de Firestore.
            // "continueWithTask" = cuando termine la tarea anterior, haz esta.
            // Si la anterior falló, "throw" lanza su error y se salta directamente al final (addOnFailureListener).
            .continueWithTask { t ->
                if (!t.isSuccessful) throw t.exception!!
                borrarDatos(usuario.uid)
            }

            // PASO 3: si se borraron los datos, borramos la cuenta de Firebase Authentication.
            .continueWithTask { t ->
                if (!t.isSuccessful) throw t.exception!!
                usuario.delete()
            }

            // TODO BIEN: cerramos la sesión en el móvil, avisamos y avisamos a Ajustes (alTerminar).
            .addOnSuccessListener {
                Sesion.cerrarSesion(actividad)
                aviso(actividad, "Tu cuenta se ha eliminado")
                alTerminar()
            }

            // ALGO FALLÓ: si es la contraseña, lo decimos claro; si no, el error.
            .addOnFailureListener { e ->
                aviso(actividad, if (e is FirebaseAuthInvalidCredentialsException) "La contraseña no es correcta"
                else "No se pudo eliminar la cuenta: ${e.message}")
            }
    }

    // BORRAR LOS DATOS DE FIRESTORE.
    private fun borrarDatos(uid: String): Task<Void> {
        val db = FirebaseFirestore.getInstance()
        val perfil = db.collection("usuarios").document(uid)

        // Primero, tres pasos que pueden fallar SIN parar el proceso:
        val pasos = listOf(
            // 1) borrar todos mis juegos,
            db.collection("juegos").whereEqualTo("duenoId", uid).get().continueWithTask { borrarTodos(it) },

            // 2) borrar mi lista de bloqueados,
            perfil.collection("bloqueados").get().continueWithTask { borrarTodos(it) },

            // 3) en cada chat en el que participo, cambiar mi nombre por "Usuario eliminado"
            // (si soy el dueño, el campo duenoNombre; si no, interesadoNombre).
            // whenAllComplete = esperar a que terminen todas, salgan bien o mal.
            db.collection("chats").whereArrayContains("participantes", uid).get().continueWithTask { t ->
                val chats = if (t.isSuccessful) t.result.documents else emptyList()
                Tasks.whenAllComplete(chats.map { chat ->
                    val campo = if (chat.getString("duenoId") == uid) "duenoNombre" else "interesadoNombre"
                    chat.reference.update(campo, NOMBRE_ELIMINADO)
                })
            }
        )

        // Cuando terminan los tres, en un batch:
        return Tasks.whenAllComplete(pasos).continueWithTask {
            db.batch()

                // - el perfil público queda anónimo: nombre "Usuario eliminado", sin ciudad,
                //   sin foto (FieldValue.delete() borra el campo) y marcado como eliminado;
                .update(perfil, mapOf(
                    "username" to NOMBRE_ELIMINADO,
                    "ciudad" to "",
                    "foto" to FieldValue.delete(),
                    "eliminado" to true
                ))

                // - y se borra el perfil privado (correo y dirección).
                .delete(perfil.collection("privado").document("perfil"))
                .commit()
        }
    }

    // Borra en un batch todos los documentos que devolvió una consulta.
    // Si la consulta falló o no hay nada, devuelve una tarea ya terminada sin hacer nada.
    private fun borrarTodos(consulta: Task<QuerySnapshot>): Task<Void> {
        if (!consulta.isSuccessful || consulta.result.isEmpty) return Tasks.forResult<Void>(null)
        val lote = FirebaseFirestore.getInstance().batch()
        consulta.result.documents.forEach { lote.delete(it.reference) }
        return lote.commit()
    }

    // Mensaje flotante (Toast).
    private fun aviso(actividad: Activity, texto: String) =
        Toast.makeText(actividad, texto, Toast.LENGTH_LONG).show()
}
