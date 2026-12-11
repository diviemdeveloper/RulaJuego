// ==========================================================================
// ARCHIVO: Navegacion.kt
// QUÉ ES: la lógica de la BARRA INFERIOR (Explorar, Publicar, Envíos, Perfil).
// Todas las pantallas que tienen barra llaman a UNA sola línea:
//     Navegacion.configurar(this, R.id.navProfile)
// y así todas se comportan exactamente igual.
// PROBLEMA QUE RESUELVE: antes cada botón abría una pantalla nueva ENCIMA
// de las anteriores y se iban apilando (Perfil -> Envíos -> Perfil -> ...).
// Ahora la "pila" de pantallas siempre es: Inicio, o Inicio + UNA pestaña.
// Así "Atrás" desde cualquier pestaña vuelve siempre al Inicio.
// ==========================================================================
package com.example.rulajuego

// IMPORTS:
// - Activity: una pantalla cualquiera.
// - Intent: la orden para abrir otra pantalla.
// - View: cualquier elemento visual (aquí, los botones de la barra).
// - EnviosActivity y PerfilActivity: dos de las pantallas a las que se puede ir.
import android.app.Activity
import android.content.Intent
import android.view.View
import com.example.rulajuego.envios.EnviosActivity
import com.example.rulajuego.perfil.PerfilActivity

// "object" = solo existe una Navegacion en toda la app.
object Navegacion {
    // Da comportamiento a los 4 botones de la barra de la pantalla "actividad".
    // "actual" = el id del botón de la pantalla en la que estamos (para no reabrirla).
    // "= 0" = si no se indica, vale 0 (ningún botón), como en la ficha o en Alquiler.
    fun configurar(actividad: Activity, actual: Int = 0) {
        // PASO 1: un "mapa" que relaciona cada botón con la pantalla que abre.
        // "A to B" significa "A apunta a B".
        val destinos = mapOf(
            // Explorar -> null (null aquí significa "el Inicio").
            R.id.navExplore to null,
            R.id.navPublish to PublicarActivity::class.java,
            R.id.navShipments to EnviosActivity::class.java,
            R.id.navProfile to PerfilActivity::class.java
        )

        // PASO 2: recorremos los 4 botones uno a uno.
        // "id" = el botón, "destino" = la pantalla que abre.
        destinos.forEach { (id, destino) ->
            // Buscamos el botón en la pantalla y le decimos qué hacer al pulsarlo.
            // "?." = si la pantalla no tuviera ese botón, no hace nada (no se rompe).
            actividad.findViewById<View>(id)?.setOnClickListener {
                // Si pulsas el botón de la pantalla en la que ya estás, no hacemos nada.
                // "return@setOnClickListener" = salir solo de este bloque de código.
                if (id == actual) return@setOnClickListener

                // PASO 3: preparamos la orden de volver al Inicio (MainActivity) con dos "flags":
                // - FLAG_ACTIVITY_CLEAR_TOP: si el Inicio ya está abierto debajo,
                //   cierra todas las pantallas que hay encima de él.
                // - FLAG_ACTIVITY_SINGLE_TOP: reutiliza ese Inicio en vez de crear otro nuevo.
                // "or" junta las dos opciones.
                val inicio = Intent(actividad, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

                // PASO 4A: si el destino es Explorar, solo volvemos al Inicio.
                if (destino == null) actividad.startActivity(inicio)

                // PASO 4B: si es otra pestaña, abrimos DOS pantallas de golpe:
                // primero el Inicio (que limpia la pila) y encima la pestaña elegida.
                else actividad.startActivities(arrayOf(inicio, Intent(actividad, destino)))

                // PASO 5: cerramos la pantalla actual (salvo que sea el propio Inicio).
                // "!is" = "no es del tipo".
                if (actividad !is MainActivity) actividad.finish()
            }
        }
    }
}
