package com.example.rulajuego.legal

import android.app.Activity
import android.content.Intent
import androidx.appcompat.app.AlertDialog
import com.example.rulajuego.Sesion
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

// Gestiona los textos legales de RulaJuego y verifica que el usuario haya aceptado la versión vigente
object Legal {
    // Define la versión actual de los textos legales, su fecha de actualización y el correo de contacto
    const val VERSION = 1
    const val FECHA = "10 de diciembre de 2026"
    const val CONTACTO = "rulajuego@gmail.com"

    // Contiene el texto completo de los términos de uso de la aplicación
    val TERMINOS = """
Última actualización: $FECHA

1. QUÉ ES RULAJUEGO
RulaJuego es una aplicación para alquilar, prestar e intercambiar videojuegos entre particulares. RulaJuego pone en contacto a las personas; los acuerdos, envíos y entregas son entre los usuarios.

2. QUIÉN PUEDE USARLA
- Debes tener 18 años o más para crear una cuenta.
- Los datos de tu cuenta (nombre, ciudad, dirección y correo) tienen que ser reales.
- Tu cuenta es personal: no la compartas ni dejes que otra persona la use.
- Se puede explorar el catálogo sin cuenta, pero para chatear, publicar o pedir juegos hay que registrarse.

3. NORMAS DE CONVIVENCIA
Está prohibido:
- Estafar o intentar estafar, por ejemplo pidiendo pagos fuera de la app.
- No devolver un juego prestado o alquilado en el plazo acordado.
- Publicar juegos que no tienes o describirlos peor de lo que están.
- Acosar, insultar o amenazar a otras personas.
- Publicar fotos o textos inapropiados.
- Hacerse pasar por otra persona o crear perfiles falsos.
- Enviar spam o publicidad.

4. BLOQUEOS, REPORTES Y MODERACIÓN
- Puedes bloquear a cualquier usuario: dejarás de ver sus juegos y no podrá escribirte ni pedirte juegos.
- Puedes reportar a un usuario que incumpla estas normas. Los reportes los revisa un administrador de RulaJuego.
- Según la gravedad, el administrador puede descartar el reporte, enviar un aviso, retirar un anuncio, suspender la cuenta (7 o 30 días) o expulsarla para siempre.
- Los avisos y sanciones llegan al chat "Equipo de RulaJuego", en el que no se puede responder.

5. ANUNCIOS, ENVÍOS Y PAGOS
- Quien publica un juego es responsable de que exista y de que su estado sea el que indica.
- Quien recibe un juego debe cuidarlo y devolverlo en el estado y plazo acordados.
- Los precios, el seguro anti-rotura y la empresa de envío se muestran antes de confirmar una solicitud.
- RulaJuego no garantiza el estado de los juegos ni el cumplimiento de los acuerdos entre usuarios, aunque actuará frente a quien incumpla estas normas.

6. TU CUENTA
- Puedes cerrar sesión o eliminar tu cuenta cuando quieras desde Ajustes.
- Si incumples estas normas, tu cuenta puede ser suspendida o expulsada.

7. CAMBIOS
Si cambiamos estos términos, te pediremos que los aceptes de nuevo al abrir la app.

8. CONTACTO
Para cualquier duda: $CONTACTO
""".trim()

    // Contiene el texto completo de la política de privacidad de la aplicación
    val PRIVACIDAD = """
Última actualización: $FECHA

1. RESPONSABLE
Equipo RulaJuego. Contacto: $CONTACTO

2. QUÉ DATOS GUARDAMOS
- Datos de la cuenta: correo electrónico y contraseña (la contraseña la gestiona Firebase y nunca la vemos).
- Perfil público: nombre de usuario, ciudad, foto de perfil y valoración.
- Perfil privado: dirección de envío y tus preferencias de notificaciones.
- Juegos que publicas, con sus fotos y descripciones.
- Chats y mensajes con otros usuarios.
- Solicitudes de alquiler, préstamo e intercambio, con la dirección de entrega y la fecha de recogida.
- Usuarios que has bloqueado y reportes que envías o que recibes.

3. PARA QUÉ LOS USAMOS
- Para que puedas usar la app: publicar, chatear, pedir juegos y gestionar envíos.
- Para la seguridad de todos: atender reportes, prevenir estafas y aplicar sanciones.
No usamos tus datos para publicidad y no los vendemos ni los cedemos a terceros.

4. QUIÉN PUEDE VER TUS DATOS
- Cualquier usuario con sesión ve tu perfil público y tus juegos publicados.
- Tu dirección y tu correo solo los ves tú. La dirección de entrega de una solicitud la ve también la otra persona de esa solicitud, para poder hacer el envío.
- Un chat solo lo ven las dos personas que participan en él.
- IMPORTANTE: si una de las dos personas de un chat reporta a la otra, un administrador de RulaJuego puede leer esa conversación para decidir qué hacer. Solo puede leer chats entre personas con un reporte de por medio.
- Los reportes los ven quien los envía (solo su estado) y los administradores. La persona reportada no ve quién la ha reportado.
- Nadie sabe que lo has bloqueado.

5. DÓNDE SE GUARDAN
Los datos se guardan en Firebase (Google), en servidores de la Unión Europea (Madrid). Google actúa como proveedor técnico y no usa estos datos para sus propios fines.

6. CUÁNTO TIEMPO
- Mientras tengas la cuenta.
- Si eliminas tu cuenta, se borran tu acceso, tu perfil privado, tus juegos y tus bloqueos, y tu perfil público queda como "Usuario eliminado", sin foto ni ciudad.
- Los mensajes de chats, las solicitudes y los reportes se conservan sin tus datos de perfil, porque forman parte de la conversación de otra persona y del registro de seguridad.

7. TUS DERECHOS
Puedes ver y corregir tus datos desde tu Perfil, y eliminar tu cuenta desde Ajustes. También puedes pedirnos acceso, rectificación, supresión, limitación, portabilidad u oposición escribiendo a $CONTACTO. Si crees que no hemos atendido bien tu petición, puedes reclamar ante la Agencia Española de Protección de Datos (www.aepd.es).

8. MENORES
RulaJuego es solo para mayores de 18 años. Si detectamos una cuenta de un menor, la eliminaremos.

9. CAMBIOS
Si cambiamos esta política, te pediremos que la aceptes de nuevo al abrir la app.
""".trim()

    // Devuelve la referencia al documento privado donde se registra la aceptación legal del usuario
    private fun perfilPrivado(uid: String) = FirebaseFirestore.getInstance()
        .collection("usuarios").document(uid).collection("privado").document("perfil")

    // Genera el mapa con la versión aceptada y la marca de tiempo del servidor para guardar en Firestore
    fun datosAceptacion() = hashMapOf<String, Any>(
        "terminosVersion" to VERSION,
        "terminosFecha" to FieldValue.serverTimestamp()
    )

    // Abre la pantalla de lectura de textos legales seleccionando la pestaña indicada
    fun abrir(actividad: Activity, privacidad: Boolean = false) {
        actividad.startActivity(
            Intent(actividad, TerminosActivity::class.java).putExtra(TerminosActivity.EXTRA_PRIVACIDAD, privacidad)
        )
    }

    // Evita mostrar múltiples diálogos de aceptación legal al mismo tiempo
    private var mostrando = false

    // Comprueba si el usuario ha aceptado la versión actual de los términos y muestra el diálogo si falta
    fun comprobar(actividad: Activity) {
        // Omite la comprobación si no hay sesión iniciada o si ya hay un diálogo abierto
        val uid = Sesion.uid() ?: return
        if (mostrando) return

        // Consulta en Firestore la última versión aceptada por el usuario
        perfilPrivado(uid).get().addOnSuccessListener { doc ->
            val aceptada = (doc.getLong("terminosVersion") ?: 0L).toInt()

            // Finaliza si la versión aceptada está al día o si la pantalla está cerrándose
            if (aceptada >= VERSION || mostrando || actividad.isFinishing) return@addOnSuccessListener

            // Muestra un diálogo modal obligatorio para leer, rechazar o aceptar las condiciones
            mostrando = true
            AlertDialog.Builder(actividad)
                .setTitle(if (aceptada == 0) "Términos y privacidad" else "Hemos actualizado los términos")
                .setMessage("Para seguir usando RulaJuego tienes que aceptar los Términos de uso y la " +
                        "Política de privacidad. Confirmas también que tienes 18 años o más.")
                .setCancelable(false)

                // Abre la pantalla de lectura completa de los textos legales
                .setNeutralButton("Leer") { _, _ ->
                    mostrando = false
                    abrir(actividad)
                }

                // Cierra la sesión actual y reinicia la pantalla si el usuario rechaza los términos
                .setNegativeButton("No acepto") { _, _ ->
                    mostrando = false
                    Sesion.cerrarSesion(actividad)
                    actividad.recreate()
                }

                // Guarda la aceptación de la versión vigente en el perfil privado del usuario
                .setPositiveButton("Acepto") { _, _ ->
                    mostrando = false
                    perfilPrivado(uid).set(datosAceptacion(), SetOptions.merge())
                }
                .show()
        }
    }
}