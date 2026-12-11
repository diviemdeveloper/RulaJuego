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

    // db = la base de datos Firestore, para guardar el perfil.
    private lateinit var db: FirebaseFirestore

    // Los campos donde escribe el usuario:
    // nombre, correo, contraseña, ciudad y dirección.
    private lateinit var etUsername: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etCity: EditText
    private lateinit var etAddress: EditText

    private lateinit var btnCreateAccount: MaterialButton

    private lateinit var tvCambiarModo: TextView

    private lateinit var cbTerminos: CheckBox
    private lateinit var tvLeerTerminos: TextView

    private var modoRegistro = true

    // onCreate = se ejecuta una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conectamos con el diseño activity_login.xml.
        setContentView(R.layout.activity_login)

        // Obtenemos Firebase Authentication y Firestore (getInstance = "dame el que ya existe").
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Buscamos en el diseño cada vista por su id y la guardamos en su variable.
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

        // "Leer términos y privacidad" abre la pantalla de los textos legales.
        tvLeerTerminos.setOnClickListener { Legal.abrir(this) }

        // Botón principal: según el modo, crea la cuenta o inicia sesión.
        btnCreateAccount.setOnClickListener {
            if (modoRegistro) crearCuenta() else iniciarSesion()
        }

        // Texto de abajo: cambia de modo
        tvCambiarModo.setOnClickListener {
            modoRegistro = !modoRegistro
            actualizarModo()
        }

        // Guardamos en una variable un trozo de código para usarlo en dos botones:
        val continuarComoInvitado = {
            Sesion.cerrarSesion(this)
            irAPantallaPrincipal()
        }

        // La X de arriba y el texto seguir explorando como invitado hacen lo mismo.
        btnClose.setOnClickListener { continuarComoInvitado() }
        tvGuestMode.setOnClickListener { continuarComoInvitado() }
    }

    // Muestra u oculta campos según el modo.
    private fun actualizarModo() {
        // En registro se ven; en inicio de sesión se ocultan
        val visibilidad = if (modoRegistro) View.VISIBLE else View.GONE

        // Nombre, ciudad, dirección, casilla y enlace de términos solo hacen falta al registrarse.
        etUsername.visibility = visibilidad
        etCity.visibility = visibilidad
        etAddress.visibility = visibilidad
        cbTerminos.visibility = visibilidad
        tvLeerTerminos.visibility = visibilidad

        // Cambiamos los textos del botón y del enlace según el modo.
        btnCreateAccount.text = if (modoRegistro) "Crear cuenta gratis y entrar" else "Iniciar sesión"
        tvCambiarModo.text = if (modoRegistro) "¿Ya tienes cuenta? Inicia sesión" else "¿No tienes cuenta? Regístrate"
    }

    // Cuenta nueva
    private fun crearCuenta() {
        // PASO 1: leemos lo escrito en cada campo
        // La contraseña no se recorta.
        val username = etUsername.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()
        val city = etCity.text.toString().trim()
        val address = etAddress.text.toString().trim()

        // PASO 2: comprobamos los datos
        if (username.isEmpty()) return marcarError(etUsername, "Introduce un nombre de usuario")
        if (!emailValido(email)) return marcarError(etEmail, "Introduce un correo válido")

        // Firebase exige al menos 6 caracteres de contraseña.
        if (password.length < 6) return marcarError(etPassword, "La contraseña debe tener al menos 6 caracteres")
        if (city.isEmpty()) return marcarError(etCity, "Indica tu ciudad")
        if (address.isEmpty()) return marcarError(etAddress, "Indica una dirección para envíos")

        // Si no ha marcado la casilla de 18 años y términos, avisamos con un Toast
        if (!cbTerminos.isChecked) {
            Toast.makeText(this, "Para crear la cuenta tienes que tener 18 años o más y aceptar los términos", Toast.LENGTH_LONG).show()
            return
        }

        // PASO 3: desactivamos el botón mientras Firebase responde.
        cargando(true)

        // PASO 4: pedimos a Firebase que cree la cuenta con ese correo y contraseña.
        // La contraseña la guarda Firebase; nosotros nunca la vemos ni la guardamos.
        auth.createUserWithEmailAndPassword(email, password)

            // Si Firebase crea la cuenta bien, entra aquí.
            .addOnSuccessListener { resultado ->
                // Cogemos el uid de la cuenta nueva.
                val uid = resultado.user!!.uid

                // PASO 5: preparamos el PERFIL PÚBLICO (lo pueden ver otros usuarios):
                val perfilPublico = hashMapOf(
                    "username" to username,
                    "ciudad" to city,
                    "valoracion" to 0.0,
                    "numValoraciones" to 0,
                    "fechaRegistro" to FieldValue.serverTimestamp()
                )

                // PASO 6: preparamos el PERFIL PRIVADO (solo lo ve el propio usuario):
                val perfilPrivado = hashMapOf<String, Any>(
                    "email" to email,
                    "direccion" to address,
                    "notificaciones" to false
                )

                // Le añadimos la versión de los términos aceptados y la fecha
                perfilPrivado.putAll(Legal.datosAceptacion())

                // PASO 7: guardamos los dos documentos en Firestore:
                val usuarioRef = db.collection("usuarios").document(uid)
                db.batch()
                    .set(usuarioRef, perfilPublico)
                    .set(usuarioRef.collection("privado").document("perfil"), perfilPrivado)
                    .commit()

                    // Si se ha guardado bien: copia local, mensaje de bienvenida y cerramos el login.
                    .addOnSuccessListener {
                        guardarSesionLocal(username, address)
                        Toast.makeText(this, "¡Bienvenido $username! Cuenta activada", Toast.LENGTH_SHORT).show()
                        irAPantallaPrincipal()
                    }

                    // Si falla al guardar el perfil: reactivamos el botón y avisamos.
                    .addOnFailureListener { e ->
                        cargando(false)
                        Toast.makeText(this, "Cuenta creada, pero no se pudo guardar el perfil: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }

            // Si Firebase NO pudo crear la cuenta: reactivamos el botón y explicamos el error en español.
            .addOnFailureListener { e ->
                cargando(false)
                mostrarErrorAuth(e)
            }
    }

    // Iniciar sesion
    private fun iniciarSesion() {
        // PASO 1: leemos correo y contraseña.
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        // PASO 2: comprobamos que no estén vacíos y que el correo tenga buen formato.
        if (!emailValido(email)) return marcarError(etEmail, "Introduce un correo válido")
        if (password.isEmpty()) return marcarError(etPassword, "Introduce tu contraseña")

        // PASO 3: desactivamos el botón y pedimos a Firebase que inicie sesión.
        cargando(true)
        auth.signInWithEmailAndPassword(email, password)

            // Si el correo y la contraseña son correctos:
            .addOnSuccessListener { resultado ->
                // PASO 4: leemos su perfil público y luego el privado
                val usuarioRef = db.collection("usuarios").document(resultado.user!!.uid)

                usuarioRef.get().addOnSuccessListener { publico ->
                    usuarioRef.collection("privado").document("perfil").get()
                        .addOnSuccessListener { privado ->
                            // PASO 5: guardamos en el móvil el nombre y la dirección, saludamos y cerramos el login.
                            val username = publico.getString("username") ?: ""
                            guardarSesionLocal(username, privado.getString("direccion") ?: "")
                            Toast.makeText(this, "¡Hola de nuevo $username!", Toast.LENGTH_SHORT).show()
                            irAPantallaPrincipal()
                        }

                        // Si no se puede leer el perfil, avisamos.
                        .addOnFailureListener { e -> errorPerfil(e) }
                }.addOnFailureListener { e -> errorPerfil(e) }
            }

            // Si el correo o la contraseña están mal, lo explicamos.
            .addOnFailureListener { e ->
                cargando(false)
                mostrarErrorAuth(e)
            }
    }

    // Usa el patrón de correos que trae Android
    private fun emailValido(email: String) =
        email.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(email).matches()

    // Muestra el error en rojo sobre el campo y pone el cursor en él.
    private fun marcarError(campo: EditText, mensaje: String) {
        campo.error = mensaje
        campo.requestFocus()
    }

    // Activa o desactiva los botones mientras Firebase responde.
    private fun cargando(activo: Boolean) {
        btnCreateAccount.isEnabled = !activo
        tvCambiarModo.isEnabled = !activo
        if (activo) btnCreateAccount.text = "Conectando..." else actualizarModo()
    }

    // Traduce los errores de Firebase a mensajes en español.
    private fun mostrarErrorAuth(e: Exception) {
        val mensaje = when (e) {
            // Collision = ese correo ya está registrado.
            is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo"

            // WeakPassword = contraseña demasiado fácil.
            is FirebaseAuthWeakPasswordException -> "La contraseña es demasiado débil"

            // InvalidUser = no hay ninguna cuenta con ese correo.
            is FirebaseAuthInvalidUserException -> "No existe ninguna cuenta con ese correo"

            // InvalidCredentials = datos incorrectos.
            is FirebaseAuthInvalidCredentialsException -> "Correo o contraseña incorrectos"

            // Network = no hay internet.
            is FirebaseNetworkException -> "Sin conexión a internet"

            // Cualquier otro error: mostramos el mensaje original.
            else -> "Error: ${e.message}"
        }
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }

    // Error al leer el perfil después de iniciar sesión.
    private fun errorPerfil(e: Exception) {
        cargando(false)
        Toast.makeText(this, "No se pudo cargar tu perfil: ${e.message}", Toast.LENGTH_LONG).show()
    }

    private fun guardarSesionLocal(username: String, address: String) {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            putString("NOMBRE_USUARIO", username)
            putString("address", address)
            apply()
        }
    }

    // El login siempre se abre ENCIMA de otra pantalla (Inicio o Ficha).
    // Al cerrarlo (finish) volvemos a ella y su onResume ya muestra al usuario.
    private fun irAPantallaPrincipal() {
        finish()
    }

    companion object {
        private const val PREFS = Sesion.PREFS
    }
}
