package com.example.rulajuego.legal

import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.R
import com.google.android.material.appbar.MaterialToolbar

// Pantalla de solo lectura con los Términos de uso y la Política de privacidad
class TerminosActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_terminos)
        findViewById<MaterialToolbar>(R.id.terminos_toolbar).setNavigationOnClickListener { finish() }

        val tabTerminos = findViewById<TextView>(R.id.tabTerminos)
        val tabPrivacidad = findViewById<TextView>(R.id.tabPrivacidad)
        val texto = findViewById<TextView>(R.id.tvTextoLegal)
        val scroll = findViewById<ScrollView>(R.id.scrollLegal)

        fun mostrar(privacidad: Boolean) {
            texto.text = if (privacidad) Legal.PRIVACIDAD else Legal.TERMINOS
            scroll.scrollTo(0, 0)
            listOf(tabTerminos to !privacidad, tabPrivacidad to privacidad).forEach { (tab, activa) ->
                tab.setBackgroundResource(if (activa) R.drawable.bg_pill_turquesa else R.drawable.bg_pill_oscuro)
                tab.setTextColor(ContextCompat.getColor(this,
                    if (activa) android.R.color.white else R.color.rula_texto_sec_oscuro))
            }
        }
        tabTerminos.setOnClickListener { mostrar(false) }
        tabPrivacidad.setOnClickListener { mostrar(true) }
        mostrar(intent.getBooleanExtra(EXTRA_PRIVACIDAD, false))
    }

    companion object {
        const val EXTRA_PRIVACIDAD = "privacidad"
    }
}
