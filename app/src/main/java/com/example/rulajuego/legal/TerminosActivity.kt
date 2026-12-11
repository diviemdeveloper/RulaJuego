package com.example.rulajuego.legal

import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.R
import com.google.android.material.appbar.MaterialToolbar

// Pantalla de lectura que muestra los términos de uso y la política de privacidad mediante pestañas
class TerminosActivity : AppCompatActivity() {
    // Inicializa la pantalla legal, configura las pestañas y carga el texto correspondiente
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Carga el diseño visual y configura la flecha superior para cerrar la pantalla
        setContentView(R.layout.activity_terminos)
        findViewById<MaterialToolbar>(R.id.terminos_toolbar).setNavigationOnClickListener { finish() }

        // Obtiene las referencias de las pestañas, el área de texto y el contenedor desplazable
        val tabTerminos = findViewById<TextView>(R.id.tabTerminos)
        val tabPrivacidad = findViewById<TextView>(R.id.tabPrivacidad)
        val texto = findViewById<TextView>(R.id.tvTextoLegal)
        val scroll = findViewById<ScrollView>(R.id.scrollLegal)

        // Actualiza el contenido legal, reinicia el desplazamiento y estiliza la pestaña seleccionada
        fun mostrar(privacidad: Boolean) {
            // Asigna el texto de privacidad o términos según la pestaña activa
            texto.text = if (privacidad) Legal.PRIVACIDAD else Legal.TERMINOS

            // Desplaza el contenedor hasta la parte superior del documento
            scroll.scrollTo(0, 0)

            // Aplica el estilo visual activo o inactivo a cada pestaña
            listOf(tabTerminos to !privacidad, tabPrivacidad to privacidad).forEach { (tab, activa) ->
                tab.setBackgroundResource(if (activa) R.drawable.bg_pill_turquesa else R.drawable.bg_pill_oscuro)
                tab.setTextColor(ContextCompat.getColor(this,
                    if (activa) android.R.color.white else R.color.rula_texto_sec_oscuro))
            }
        }

        // Muestra los términos de uso al pulsar su pestaña
        tabTerminos.setOnClickListener { mostrar(false) }

        // Muestra la política de privacidad al pulsar su pestaña
        tabPrivacidad.setOnClickListener { mostrar(true) }

        // Carga inicialmente la pestaña solicitada en el intent o términos por defecto
        mostrar(intent.getBooleanExtra(EXTRA_PRIVACIDAD, false))
    }

    // Define la clave del intent para abrir directamente la pestaña de privacidad
    companion object {
        const val EXTRA_PRIVACIDAD = "privacidad"
    }
}