// ==========================================================================
// ARCHIVO: LoginActivity.kt
// QUÉ ES: la pantalla para CREAR UNA CUENTA, INICIAR SESIÓN o seguir como INVITADO.
// Es una sola pantalla con DOS MODOS que se cambian con el texto de abajo
// ("¿Ya tienes cuenta? Inicia sesión" / "¿No tienes cuenta? Regístrate").
// - Modo registro: pide nombre, correo, contraseña, ciudad, dirección y aceptar los términos.
// - Modo inicio de sesión: solo pide correo y contraseña.
// SU DISEÑO ESTÁ EN: res/layout/activity_login.xml
// ==========================================================================
package com.example.rulajuego

// IMPORTS: herramientas de Android (vistas, Toast, Patterns para validar correos),
// de Firebase (cuentas, errores de cuentas y base de datos) y nuestra clase Legal.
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

// Esta clase es una pantalla (hereda de AppCompatActivity).
class LoginActivity : AppCompatActivity() {
    // VARIABLES ("lateinit var" = se rellenan en onCreate):
    // auth = la parte de Firebase que crea cuentas e inicia sesión.
    private lateinit var auth: FirebaseAuth

    // db = la base de datos Firestore, para guardar el perfil.
    private lateinit var db: FirebaseFirestore

    // Los campos donde escribe el usuario (EditText = caja de texto editable):
    // nombre, correo, contraseña, ciudad y dirección.
    private lateinit var etUsername: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etCity: EditText
    private lateinit var etAddress: EditText

    // El botón principal ("Crear cuenta gratis y entrar" o "Iniciar sesión").
    private lateinit var btnCreateAccount: MaterialButton

    // El texto para cambiar de modo.
    private lateinit var tvCambiarModo: TextView

    // La casilla "Tengo 18 años o más y acepto los términos" y el enlace para leerlos.
    private lateinit var cbTerminos: CheckBox
    private lateinit var tvLeerTerminos: TextView

    // En qué modo estamos: true = crear cuenta; false = iniciar sesión. Empieza en registro.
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

        // Texto de abajo: cambia de modo ("!" invierte: true pasa a false y al revés)
        // y actualiza qué campos se ven.
        tvCambiarModo.setOnClickListener {
            modoRegistro = !modoRegistro
            actualizarModo()
        }

        // Guardamos en una variable un trozo de código (una "lambda") para usarlo en dos botones:
        // cierra cualquier sesión a medias y vuelve a la pantalla anterior como invitado.
        val continuarComoInvitado = {
            Sesion.cerrarSesion(this)
            irAPantallaPrincipal()
        }

        // La X de arriba y el texto "Seguir explorando como invitado" hacen lo mismo.
        btnClose.setOnClickListener { continuarComoInvitado() }
        tvGuestMode.setOnClickListener { continuarComoInvitado() }
    }

    // Muestra u oculta campos según el modo.
    private fun actualizarModo() {
        // En registro se ven; en inicio de sesión se ocultan (GONE = oculto y sin ocupar sitio).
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

    // === CREAR UNA CUENTA NUEVA ===
    private fun crearCuenta() {
        // PASO 1: leemos lo escrito en cada campo. trim() quita espacios al principio y al final.
        // La contraseña no se recorta (un espacio podría ser parte de ella).
        val username = etUsername.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()
        val city = etCity.text.toString().trim()
        val address = etAddress.text.toString().trim()

        // PASO 2: comprobamos los datos UNO A UNO. Al primer fallo, marcamos el error
        // en el campo y salimos ("return") sin seguir.
        if (username.isEmpty()) return marcarError(etUsername, "Introduce un nombre de usuario")
        if (!emailValido(email)) return marcarError(etEmail, "Introduce un correo válido")

        // Firebase exige al menos 6 caracteres de contraseña.
        if (password.length < 6) return marcarError(etPassword, "La contraseña debe tener al menos 6 caracteres")
        if (city.isEmpty()) return marcarError(etCity, "Indica tu ciudad")
        if (address.isEmpty()) return marcarError(etAddress, "Indica una dirección para envíos")

        // Si no ha marcado la casilla de 18 años y términos, avisamos con un Toast
        // (mensaje flotante que desaparece solo) y salimos.
        if (!cbTerminos.isChecked) {
            Toast.makeText(this, "Para crear la cuenta tienes que tener 18 años o más y aceptar los términos", Toast.LENGTH_LONG).show()
            return
        }

        // PASO 3: desactivamos el botón mientras Firebase responde (evita pulsar dos veces).
        cargando(true)

        // PASO 4: pedimos a Firebase que cree la cuenta con ese correo y contraseña.
        // La contraseña la guarda Firebase; nosotros nunca la vemos ni la guardamos.
        auth.createUserWithEmailAndPassword(email, password)

            // Si Firebase crea la cuenta bien, entra aquí.
            .addOnSuccessListener { resultado ->
                // Cogemos el uid (identificador único) de la cuenta nueva.
                // "!!" = estamos seguros de que user no es null en este momento.
                val uid = resultado.user!!.uid

                // PASO 5: preparamos el PERFIL PÚBLICO (lo pueden ver otros usuarios):
                // nombre, ciudad, valoración 0, número de valoraciones 0 y fecha de registro.
                // hashMapOf("campo" to valor) = un conjunto de pares campo-valor.
                // FieldValue.serverTimestamp() = la fecha y hora del servidor de Google (más fiable que la del móvil).
                val perfilPublico = hashMapOf(
                    "username" to username,
                    "ciudad" to city,
                    "valoracion" to 0.0,
                    "numValoraciones" to 0,
                    "fechaRegistro" to FieldValue.serverTimestamp()
                )

                // PASO 6: preparamos el PERFIL PRIVADO (solo lo ve el propio usuario):
                // correo, dirección y notificaciones desactivadas.
                // <String, Any> = las claves son textos y los valores pueden ser de cualquier tipo
                // (texto, verdadero/falso, número, fecha...).
                val perfilPrivado = hashMapOf<String, Any>(
                    "email" to email,
                    "direccion" to address,
                    "notificaciones" to false
                )

                // Le añadimos la versión de los términos aceptados y la fecha (ver legal/Legal.kt).
                perfilPrivado.putAll(Legal.datosAceptacion())

                // PASO 7: guardamos los dos documentos en Firestore:
                // - usuarios/{uid}                -> perfil público
                // - usuarios/{uid}/privado/perfil -> perfil privado
                // Con un "batch" (lote): se guardan los dos a la vez o ninguno.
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
                    // "e" es el error; e.message es su descripción.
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

    // === INICIAR SESIÓN CON UNA CUENTA QUE YA EXISTE ===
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
                // PASO 4: leemos su perfil público y luego el privado...
                val usuarioRef = db.collection("usuarios").document(resultado.user!!.uid)

                usuarioRef.get().addOnSuccessListener { publico ->
                    usuarioRef.collection("privado").document("perfil").get()
                        .addOnSuccessListener { privado ->
                            // PASO 5: ...guardamos en el móvil el nombre y la dirección, saludamos y cerramos el login.
                            val username = publico.getString("username") ?: ""
                            guardarSesionLocal(username, privado.getString("direccion") ?: "")
                            Toast.makeText(this, "¡Hola de nuevo $username!", Toast.LENGTH_SHORT).show()
                            irAPantallaPrincipal()
                        }

                        // Si no se puede leer el perfil, avisamos.
                        .addOnFailureListener { e -> errorPerfil(e) }
                }.addOnFailureListener { e -> errorPerfil(e) }
            }

            // Si el correo o la contraseña están mal (o no hay internet), lo explicamos.
            .addOnFailureListener { e ->
                cargando(false)
                mostrarErrorAuth(e)
            }
    }

    // ¿El correo tiene formato válido? Usa el patrón de correos que trae Android
    // (algo@algo.algo). Devuelve true o false.
    private fun emailValido(email: String) =
        email.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(email).matches()

    // Muestra el error en rojo sobre el campo y pone el cursor en él.
    private fun marcarError(campo: EditText, mensaje: String) {
        campo.error = mensaje
        campo.requestFocus()
    }

    // Activa o desactiva los botones mientras Firebase responde.
    // Si está cargando, el botón dice "Conectando..."; si no, recupera su texto normal.
    private fun cargando(activo: Boolean) {
        btnCreateAccount.isEnabled = !activo
        tvCambiarModo.isEnabled = !activo
        if (activo) btnCreateAccount.text = "Conectando..." else actualizarModo()
    }

    // Traduce los errores de Firebase a mensajes en español.
    // "when (e) { is Tipo -> ... }" = según de qué tipo sea el error, elegimos un texto.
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

    // Guarda en el móvil (SharedPreferences "RulaJuegoPrefs") una copia del nombre
    // y de la dirección, para que otras pantallas los lean al instante:
    // - NOMBRE_USUARIO: la usa Sesion.kt para saber que hay sesión y para la inicial del avatar.
    // - address: la usa la ficha técnica para rellenar la dirección de entrega.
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

    // companion object = cosas que pertenecen a la clase, no a cada pantalla (como "static" en Java).
    // Aquí, el nombre del archivo de preferencias, copiado de Sesion para escribir menos.
    companion object {
        private const val PREFS = Sesion.PREFS
    }
}
