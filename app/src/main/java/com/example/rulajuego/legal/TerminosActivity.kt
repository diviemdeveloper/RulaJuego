// ==========================================================================
// ARCHIVO: legal/TerminosActivity.kt
// QUÉ ES: la pantalla de solo lectura "Términos y privacidad", con dos pestañas:
// "Términos de uso" y "Privacidad". Los textos están en legal/Legal.kt.
// SU DISEÑO ESTÁ EN: res/layout/activity_terminos.xml
// ==========================================================================
package com.example.rulajuego.legal

// IMPORTS: vistas, colores y la barra de arriba.
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.R
import com.google.android.material.appbar.MaterialToolbar

// Esta clase es una pantalla.
class TerminosActivity : AppCompatActivity() {
    // onCreate = una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conectamos con el diseño y la flecha de volver cierra la pantalla.
        setContentView(R.layout.activity_terminos)
        findViewById<MaterialToolbar>(R.id.terminos_toolbar).setNavigationOnClickListener { finish() }

        // Buscamos las dos pestañas, el texto y el contenedor con scroll.
        val tabTerminos = findViewById<TextView>(R.id.tabTerminos)
        val tabPrivacidad = findViewById<TextView>(R.id.tabPrivacidad)
        val texto = findViewById<TextView>(R.id.tvTextoLegal)
        val scroll = findViewById<ScrollView>(R.id.scrollLegal)

        // MOSTRAR UN TEXTO (función dentro de onCreate):
        fun mostrar(privacidad: Boolean) {
            // 1) ponemos el texto que toca,
            texto.text = if (privacidad) Legal.PRIVACIDAD else Legal.TERMINOS

            // 2) volvemos arriba del todo,
            scroll.scrollTo(0, 0)

            // 3) y pintamos la pestaña activa en turquesa (letra blanca) y la otra en oscuro.
            listOf(tabTerminos to !privacidad, tabPrivacidad to privacidad).forEach { (tab, activa) ->
                tab.setBackgroundResource(if (activa) R.drawable.bg_pill_turquesa else R.drawable.bg_pill_oscuro)
                tab.setTextColor(ContextCompat.getColor(this,
                    if (activa) android.R.color.white else R.color.rula_texto_sec_oscuro))
            }
        }

        // Al tocar cada pestaña, mostramos su texto.
        tabTerminos.setOnClickListener { mostrar(false) }
        tabPrivacidad.setOnClickListener { mostrar(true) }

        // Al abrir, mostramos la pestaña que nos pidan (por defecto, Términos).
        mostrar(intent.getBooleanExtra(EXTRA_PRIVACIDAD, false))
    }

    // EXTRA_PRIVACIDAD = la clave para abrir directamente la pestaña de privacidad.
    companion object {
        const val EXTRA_PRIVACIDAD = "privacidad"
    }
}
