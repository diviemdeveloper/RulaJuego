package com.example.rulajuego

import android.app.Activity
import android.content.Intent
import android.view.View
import com.example.rulajuego.envios.EnviosActivity
import com.example.rulajuego.perfil.PerfilActivity

// "object" = solo existe una Navegacion en toda la app.
object Navegacion {
    // actual = el id del botón de la pantalla en la que estamos (para no reabrirla).
    // "= 0" = si no se indica
    fun configurar(actividad: Activity, actual: Int = 0) {
        // PASO 1: un "mapa" que relaciona cada botón con la pantalla que abre.
        // A to B significa A apunta a B.
        val destinos = mapOf(
            // Explorar -> null.
            R.id.navExplore to null,
            R.id.navPublish to PublicarActivity::class.java,
            R.id.navShipments to EnviosActivity::class.java,
            R.id.navProfile to PerfilActivity::class.java
        )

        // PASO 2: recorremos los 4 botones uno a uno.
        // id = el botón, destino = la pantalla que abre.
        destinos.forEach { (id, destino) ->
            // Buscamos el botón en la pantalla y le decimos qué hacer al pulsarlo.
            // ?. = si la pantalla no tuviera ese botón, no hace nada.
            actividad.findViewById<View>(id)?.setOnClickListener {
                // Si pulsas el botón de la pantalla en la que ya estás, no hacemos nada.
                if (id == actual) return@setOnClickListener

                // PASO 3: preparamos la orden de volver al Inicio (MainActivity) con dos flags:
                val inicio = Intent(actividad, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

                // PASO 4A: si el destino es Explorar, solo volvemos al Inicio.
                if (destino == null) actividad.startActivity(inicio)

                // PASO 4B: si es otra pestaña, abrimos DOS pantallas de golpe:
                // primero el Inicio y encima la pestaña elegida.
                else actividad.startActivities(arrayOf(inicio, Intent(actividad, destino)))

                // PASO 5: cerramos la pantalla actual.
                if (actividad !is MainActivity) actividad.finish()
            }
        }
    }
}
