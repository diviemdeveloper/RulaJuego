package com.example.rulajuego.ajustes

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.rulajuego.R

// Gestiona la creación de canales y el envío de notificaciones locales en el dispositivo
object Notificaciones {
    // Define el identificador del canal y el código numérico de la notificación
    private const val ID_CANAL = "avisos_paqueteria"
    private const val ID_NOTIFICACION = 1

    // Registra el canal de notificaciones en el sistema operativo en Android 8 o superior
    private fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Configura el canal con su nombre visible y nivel de importancia predeterminado
            val nombre = context.getString(R.string.ajustes_canal_nombre)
            val canal = NotificationChannel(ID_CANAL, nombre, NotificationManager.IMPORTANCE_DEFAULT)
            val manager = context.getSystemService(NotificationManager::class.java)

            // Crea el canal en el gestor de notificaciones del sistema
            manager.createNotificationChannel(canal)
        }
    }

    // Construye y muestra la notificación local de prueba verificando previamente el canal
    @SuppressLint("MissingPermission")
    fun enviarAvisoPrueba(context: Context) {
        // Asegura que el canal esté registrado antes de emitir el aviso
        crearCanal(context)

        // Configura el icono, título, contenido y cierre automático al pulsar la notificación
        val aviso = NotificationCompat.Builder(context, ID_CANAL)
        aviso.setSmallIcon(R.drawable.ic_launcher_foreground)
        aviso.setContentTitle(context.getString(R.string.ajustes_notif_titulo))
        aviso.setContentText(context.getString(R.string.ajustes_notif_texto))
        aviso.setAutoCancel(true)

        // Publica la notificación en la barra de estado del dispositivo
        NotificationManagerCompat.from(context).notify(ID_NOTIFICACION, aviso.build())
    }
}