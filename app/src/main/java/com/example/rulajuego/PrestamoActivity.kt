package com.example.rulajuego

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class PrestamoActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_prestamo)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        val btnConsolas = findViewById<LinearLayout>(R.id.btnConsolas)
        val tvConsolasSeleccionada = findViewById<TextView>(R.id.tvConsolasSeleccionada)
        var consolaActual = "Todas"

        btnConsolas.setOnClickListener { view ->
            val popupView = layoutInflater.inflate(R.layout.popup_consolas, null)
            val popupWindow = android.widget.PopupWindow(
                popupView,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                true
            )
            popupWindow.elevation = 12f

            val opciones = listOf(
                popupView.findViewById<TextView>(R.id.optTodas) to "Todas",
                popupView.findViewById<TextView>(R.id.optXbox) to "XBox",
                popupView.findViewById<TextView>(R.id.optPlayStation) to "PlayStation",
                popupView.findViewById<TextView>(R.id.optNintendo) to "Nintendo"
            )

            opciones.forEach { (textView, nombre) ->
                if (nombre == consolaActual) {
                    textView.setBackgroundResource(R.drawable.bg_pill_turquesa)
                    textView.setTextColor(android.graphics.Color.WHITE)
                } else {
                    textView.background = null
                    textView.setTextColor(android.graphics.Color.parseColor("#ABA09C"))
                }

                textView.setOnClickListener {
                    consolaActual = nombre
                    tvConsolasSeleccionada.text = if (nombre == "Todas") {
                        "Consolas ⌄"
                    } else {
                        "$nombre ⌄"
                    }
                    popupWindow.dismiss()
                }
            }

            popupWindow.showAsDropDown(view, -40, 12)
        }
    }
}