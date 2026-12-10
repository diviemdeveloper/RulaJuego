package com.example.rulajuego

import android.app.Activity
import android.content.Intent
import android.view.View
import com.example.rulajuego.envios.EnviosActivity
import com.example.rulajuego.perfil.PerfilActivity

// Barra de navegación inferior, igual en todas las pantallas.
// Inicio siempre queda debajo y como mucho hay una pestaña encima (Publicar, Envíos o Perfil),
// así las pantallas no se van apilando y "Atrás" o Explorar siempre vuelven al inicio.
// Uso: Navegacion.configurar(this, R.id.navProfile)  (la pestaña de la pantalla actual, o 0)
object Navegacion {

    fun configurar(actividad: Activity, actual: Int = 0) {
        val destinos = mapOf(
            R.id.navExplore to null,
            R.id.navPublish to PublicarActivity::class.java,
            R.id.navShipments to EnviosActivity::class.java,
            R.id.navProfile to PerfilActivity::class.java
        )
        destinos.forEach { (id, destino) ->
            actividad.findViewById<View>(id)?.setOnClickListener {
                if (id == actual) return@setOnClickListener // ya estamos en esa pestaña
                // vuelve al inicio que ya existe y cierra todo lo que había encima
                val inicio = Intent(actividad, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                if (destino == null) actividad.startActivity(inicio)
                else actividad.startActivities(arrayOf(inicio, Intent(actividad, destino)))
                if (actividad !is MainActivity) actividad.finish()
            }
        }
    }
}
