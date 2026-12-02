package com.example.rulajuego

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // enlazar con el xml
        val btnClose = findViewById<ImageButton>(R.id.btnCloseLogin)
        val etUsername = findViewById<EditText>(R.id.etUsername)
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etCity = findViewById<EditText>(R.id.etCity)
        val etAddress = findViewById<EditText>(R.id.etAddress)
        val btnCreateAccount = findViewById<MaterialButton>(R.id.btnCreateAccount)
        val tvGuestMode = findViewById<TextView>(R.id.tvGuestMode)

        // crear cuenta y entrar
        btnCreateAccount.setOnClickListener {
            val username = etUsername.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val city = etCity.text.toString().trim()
            val address = etAddress.text.toString().trim()

            // validaciones obligatorias
            if (username.isEmpty()) {
                etUsername.error = "Introduce un nombre de usuario"
                etUsername.requestFocus()
                return@setOnClickListener
            }
            if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etEmail.error = "Introduce un correo válido"
                etEmail.requestFocus()
                return@setOnClickListener
            }
            if (city.isEmpty()) {
                etCity.error = "Indica tu ciudad"
                etCity.requestFocus()
                return@setOnClickListener
            }
            if (address.isEmpty()) {
                etAddress.error = "Indica una dirección para envíos"
                etAddress.requestFocus()
                return@setOnClickListener
            }

            // guardar datos en SharedPreferences
            val prefs = getSharedPreferences("RulaJuegoPrefs", Context.MODE_PRIVATE)
            prefs.edit().apply {
                putBoolean("isLoggedIn", true)
                putString("username", username)
                putString("email", email)
                putString("city", city)
                putString("address", address)
                apply()
            }

            Toast.makeText(this, "¡Bienvenido $username! Cuenta activada", Toast.LENGTH_SHORT).show()
            irAPantallaPrincipal()
        }

        // seguir explorando como invitado (X)
        val continuarComoInvitado = {
            val prefs = getSharedPreferences("RulaJuegoPrefs", Context.MODE_PRIVATE)
            prefs.edit().putBoolean("isLoggedIn", false).apply()
            irAPantallaPrincipal()
        }

        btnClose.setOnClickListener { continuarComoInvitado() }
        tvGuestMode.setOnClickListener { continuarComoInvitado() }
    }

    private fun irAPantallaPrincipal() {
        val intent = Intent(this, MainActivity::class.java)
        startActivity(intent)
        finish() // cierra para no volver atras
    }
}