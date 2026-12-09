package com.example.rulajuego.ajustes

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.rulajuego.R

object Notificaciones {

    private const val ID_CANAL = "avisos_paqueteria"
    private const val ID_NOTIFICACION = 1

    private fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nombre = context.getString(R.string.ajustes_canal_nombre)
            val canal = NotificationChannel(ID_CANAL, nombre, NotificationManager.IMPORTANCE_DEFAULT)
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(canal)
        }
    }

    @SuppressLint("MissingPermission")
    fun enviarAvisoPrueba(context: Context) {
        crearCanal(context)

        val aviso = NotificationCompat.Builder(context, ID_CANAL)
        aviso.setSmallIcon(R.drawable.ic_launcher_foreground)
        aviso.setContentTitle(context.getString(R.string.ajustes_notif_titulo))
        aviso.setContentText(context.getString(R.string.ajustes_notif_texto))
        aviso.setAutoCancel(true)

        NotificationManagerCompat.from(context).notify(ID_NOTIFICACION, aviso.build())
    }
}