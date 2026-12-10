package com.example.rulajuego

import android.content.Context
import android.os.Bundle
import android.widget.CheckBox
import com.example.rulajuego.legal.Legal
import android.util.Patterns
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var etUsername: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etCity: EditText
    private lateinit var etAddress: EditText
    private lateinit var btnCreateAccount: MaterialButton
    private lateinit var tvCambiarModo: TextView
    private lateinit var cbTerminos: CheckBox
    private lateinit var tvLeerTerminos: TextView

    // true = crear cuenta, false = iniciar sesion
    private var modoRegistro = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // enlazar con el xml
        val btnClose = findViewById<ImageButton>(R.id.btnCloseLogin)
        val tvGuestMode = findViewById<TextView>(R.id.tvGuestMode)
        etUsername = findViewById(R.id.etUsername)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        etCity = findViewById(R.id.etCity)
        etAddress = findViewById(R.id.etAddress)
        btnCreateAccount = findViewById(R.id.btnCreateAccount)
        tvCambiarModo = findViewById(R.id.tvCambiarModo)
        cbTerminos = findViewById(R.id.cbTerminos)
        tvLeerTerminos = findViewById(R.id.tvLeerTerminos)
        tvLeerTerminos.setOnClickListener { Legal.abrir(this) }

        btnCreateAccount.setOnClickListener {
            if (modoRegistro) crearCuenta() else iniciarSesion()
        }

        tvCambiarModo.setOnClickListener {
            modoRegistro = !modoRegistro
            actualizarModo()
        }

        // seguir explorando como invitado (X)
        val continuarComoInvitado = {
            Sesion.cerrarSesion(this)
            irAPantallaPrincipal()
        }
        btnClose.setOnClickListener { continuarComoInvitado() }
        tvGuestMode.setOnClickListener { continuarComoInvitado() }
    }

    // muestra u oculta los campos segun el modo
    private fun actualizarModo() {
        val visibilidad = if (modoRegistro) View.VISIBLE else View.GONE
        etUsername.visibility = visibilidad
        etCity.visibility = visibilidad
        etAddress.visibility = visibilidad
        cbTerminos.visibility = visibilidad
        tvLeerTerminos.visibility = visibilidad
        btnCreateAccount.text = if (modoRegistro) "Crear cuenta gratis y entrar" else "Iniciar sesión"
        tvCambiarModo.text = if (modoRegistro) "¿Ya tienes cuenta? Inicia sesión" else "¿No tienes cuenta? Regístrate"
    }

    // ---------- registro ----------
    private fun crearCuenta() {
        val username = etUsername.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()
        val city = etCity.text.toString().trim()
        val address = etAddress.text.toString().trim()

        // validaciones obligatorias
        if (username.isEmpty()) return marcarError(etUsername, "Introduce un nombre de usuario")
        if (!emailValido(email)) return marcarError(etEmail, "Introduce un correo válido")
        if (password.length < 6) return marcarError(etPassword, "La contraseña debe tener al menos 6 caracteres")
        if (city.isEmpty()) return marcarError(etCity, "Indica tu ciudad")
        if (address.isEmpty()) return marcarError(etAddress, "Indica una dirección para envíos")
        if (!cbTerminos.isChecked) {
            Toast.makeText(this, "Para crear la cuenta tienes que tener 18 años o más y aceptar los términos", Toast.LENGTH_LONG).show()
            return
        }

        cargando(true)
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { resultado ->
                val uid = resultado.user!!.uid

                // perfil publico: lo ven otros usuarios
                val perfilPublico = hashMapOf(
                    "username" to username,
                    "ciudad" to city,
                    "valoracion" to 0.0,
                    "numValoraciones" to 0,
                    "fechaRegistro" to FieldValue.serverTimestamp()
                )
                // perfil privado: solo lo ve el propio usuario
                val perfilPrivado = hashMapOf<String, Any>(
                    "email" to email,
                    "direccion" to address,
                    "notificaciones" to false
                )
                perfilPrivado.putAll(Legal.datosAceptacion()) // versión y fecha de los términos aceptados

                val usuarioRef = db.collection("usuarios").document(uid)
                db.batch()
                    .set(usuarioRef, perfilPublico)
                    .set(usuarioRef.collection("privado").document("perfil"), perfilPrivado)
                    .commit()
                    .addOnSuccessListener {
                        guardarSesionLocal(username, email, city, address)
                        Toast.makeText(this, "¡Bienvenido $username! Cuenta activada", Toast.LENGTH_SHORT).show()
                        irAPantallaPrincipal()
                    }
                    .addOnFailureListener { e ->
                        cargando(false)
                        Toast.makeText(this, "Cuenta creada, pero no se pudo guardar el perfil: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                cargando(false)
                mostrarErrorAuth(e)
            }
    }

    // ---------- inicio de sesion ----------
    private fun iniciarSesion() {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        if (!emailValido(email)) return marcarError(etEmail, "Introduce un correo válido")
        if (password.isEmpty()) return marcarError(etPassword, "Introduce tu contraseña")

        cargando(true)
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { resultado ->
                val usuarioRef = db.collection("usuarios").document(resultado.user!!.uid)
                // recuperar el perfil para guardarlo en local
                usuarioRef.get().addOnSuccessListener { publico ->
                    usuarioRef.collection("privado").document("perfil").get()
                        .addOnSuccessListener { privado ->
                            val username = publico.getString("username") ?: ""
                            guardarSesionLocal(
                                username,
                                email,
                                publico.getString("ciudad") ?: "",
                                privado.getString("direccion") ?: ""
                            )
                            Toast.makeText(this, "¡Hola de nuevo $username!", Toast.LENGTH_SHORT).show()
                            irAPantallaPrincipal()
                        }
                        .addOnFailureListener { e -> errorPerfil(e) }
                }.addOnFailureListener { e -> errorPerfil(e) }
            }
            .addOnFailureListener { e ->
                cargando(false)
                mostrarErrorAuth(e)
            }
    }

    // ---------- ayudas ----------
    private fun emailValido(email: String) =
        email.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(email).matches()

    private fun marcarError(campo: EditText, mensaje: String) {
        campo.error = mensaje
        campo.requestFocus()
    }

    // desactiva el boton mientras Firebase responde, para evitar dobles pulsaciones
    private fun cargando(activo: Boolean) {
        btnCreateAccount.isEnabled = !activo
        tvCambiarModo.isEnabled = !activo
        if (activo) btnCreateAccount.text = "Conectando..." else actualizarModo()
    }

    private fun mostrarErrorAuth(e: Exception) {
        val mensaje = when (e) {
            is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo"
            is FirebaseAuthWeakPasswordException -> "La contraseña es demasiado débil"
            is FirebaseAuthInvalidUserException -> "No existe ninguna cuenta con ese correo"
            is FirebaseAuthInvalidCredentialsException -> "Correo o contraseña incorrectos"
            is FirebaseNetworkException -> "Sin conexión a internet"
            else -> "Error: ${e.message}"
        }
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    private fun errorPerfil(e: Exception) {
        cargando(false)
        Toast.makeText(this, "No se pudo cargar tu perfil: ${e.message}", Toast.LENGTH_LONG).show()
    }

    // copia local en SharedPreferences para que las pantallas la lean rapido
    private fun guardarSesionLocal(username: String, email: String, city: String, address: String) {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            putBoolean("isLoggedIn", true)
            putString("NOMBRE_USUARIO", username) // la lee la pantalla de inicio
            putString("username", username)
            putString("email", email)
            putString("city", city)
            putString("address", address)
            apply()
        }
    }

    // el login se abre desde Inicio o desde la Ficha: al cerrarlo se vuelve a esa pantalla,
    // que en su onResume() ya muestra el usuario
    private fun irAPantallaPrincipal() {
        finish()
    }

    companion object {
        private const val PREFS = Sesion.PREFS
    }
}