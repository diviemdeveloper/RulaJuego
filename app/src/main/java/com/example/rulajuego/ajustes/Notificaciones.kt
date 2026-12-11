// ==========================================================================
// ARCHIVO: ajustes/Notificaciones.kt
// QUÉ ES: muestra NOTIFICACIONES en la barra del móvil. Ahora mismo se usa
// para la notificación de prueba al activar los "Avisos de paquetería".
// OJO: son notificaciones LOCALES (las lanza el propio móvil). Avisar con la
// app cerrada cuando llega un mensaje necesitaría Firebase Cloud Messaging y
// Cloud Functions, que requieren el plan de pago de Firebase.
// ==========================================================================
package com.example.rulajuego.ajustes

// IMPORTS: canales y gestor de notificaciones, versión de Android y herramientas de notificaciones.
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.rulajuego.R

// "object" = solo hay uno en toda la app.
object Notificaciones {
    // ID_CANAL = el nombre interno del canal; ID_NOTIFICACION = el número de la notificación
    // (si se lanza otra con el mismo número, sustituye a la anterior).
    private const val ID_CANAL = "avisos_paqueteria"
    private const val ID_NOTIFICACION = 1

    // CREAR EL CANAL: desde Android 8 (versión "O") cada notificación pertenece a un
    // canal, y el usuario puede silenciar cada canal desde los ajustes del móvil.
    private fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // El nombre que verá el usuario: "Avisos de paquetería". Importancia normal.
            val nombre = context.getString(R.string.ajustes_canal_nombre)
            val canal = NotificationChannel(ID_CANAL, nombre, NotificationManager.IMPORTANCE_DEFAULT)
            val manager = context.getSystemService(NotificationManager::class.java)

            // Le pedimos al sistema que lo cree (si ya existe, no pasa nada).
            manager.createNotificationChannel(canal)
        }
    }

    // @SuppressLint quita un aviso de Android Studio: el permiso ya se comprueba ANTES
    // de llamar a esta función (en AjustesActivity).
    @SuppressLint("MissingPermission")

    // LANZAR LA NOTIFICACIÓN DE PRUEBA:
    fun enviarAvisoPrueba(context: Context) {
        // 1) Nos aseguramos de que el canal existe.
        crearCanal(context)

        // 2) Construimos la notificación: icono pequeño, título, texto, y que
        // desaparezca al tocarla (setAutoCancel).
        val aviso = NotificationCompat.Builder(context, ID_CANAL)
        aviso.setSmallIcon(R.drawable.ic_launcher_foreground)
        aviso.setContentTitle(context.getString(R.string.ajustes_notif_titulo))
        aviso.setContentText(context.getString(R.string.ajustes_notif_texto))
        aviso.setAutoCancel(true)

        // 3) La mostramos.
        NotificationManagerCompat.from(context).notify(ID_NOTIFICACION, aviso.build())
    }
}
