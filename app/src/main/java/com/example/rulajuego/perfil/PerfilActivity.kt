package com.example.rulajuego.perfil

import com.example.rulajuego.Navegacion
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rulajuego.PublicarActivity
import com.example.rulajuego.R
import com.example.rulajuego.Sesion
import com.example.rulajuego.ajustes.AjustesActivity
import com.example.rulajuego.catalogo.Juego
import com.example.rulajuego.catalogo.JuegosAdapter
import com.example.rulajuego.catalogo.JuegosRepository
import com.example.rulajuego.catalogo.ListaJuegos
import com.example.rulajuego.chat.ChatsListActivity
import com.example.rulajuego.envios.EnviosActivity
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

// Pantalla Perfil: foto, nombre, ciudad y dirección editables, correo y contraseña,
// y mis juegos publicados. Datos en usuarios/{uid} y usuarios/{uid}/privado/perfil
class PerfilActivity : AppCompatActivity() {

    private lateinit var etNombre: EditText
    private lateinit var etCiudad: EditText
    private lateinit var etDireccion: EditText
    private lateinit var tvSinJuegos: TextView
    private lateinit var imgFoto: ImageView
    private lateinit var tvAvatar: TextView
    private val adaptador = JuegosAdapter { juego -> opcionesJuego(juego) }
    private var escuchaJuegos: ListenerRegistration? = null

    // Foto: null = sin cambios; "" = quitarla; texto = foto nueva en Base64
    private var fotoPendiente: String? = null
    private var tieneFoto = false
    private var nombreGuardado = ""

    // Cámara, galería y permiso de cámara
    private val hacerFoto = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { foto ->
        if (foto != null) ponerFotoNueva(foto)
    }
    private val elegirFoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) cargarDeGaleria(uri)?.let { ponerFotoNueva(it) }
            ?: aviso("No se pudo abrir la imagen")
    }
    private val pedirPermisoCamara = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) hacerFoto.launch(null) else aviso("Necesitas dar permiso de cámara para hacer la foto")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perfil)

        val uid = Sesion.uid()
        if (uid == null || !Sesion.estaLogueado(this)) {
            aviso("Inicia sesión para ver tu perfil")
            Sesion.abrirLogin(this)
            finish()
            return
        }

        etNombre = findViewById(R.id.etNombrePerfil)
        etCiudad = findViewById(R.id.etCiudadPerfil)
        etDireccion = findViewById(R.id.etDireccionPerfil)
        tvSinJuegos = findViewById(R.id.tvSinJuegos)
        imgFoto = findViewById(R.id.imgFotoPerfil)
        tvAvatar = findViewById(R.id.tvAvatarGrande)
        imgFoto.clipToOutline = true // foto redonda, con la forma del círculo de fondo

        findViewById<RecyclerView>(R.id.rvMisJuegos).apply {
            layoutManager = LinearLayoutManager(this@PerfilActivity)
            adapter = adaptador
        }

        mostrarNombre(Sesion.nombreUsuario(this))
        cargarDatos(uid)

        findViewById<View>(R.id.layoutFotoPerfil).setOnClickListener { opcionesFoto() }
        findViewById<TextView>(R.id.tvCambiarFoto).setOnClickListener { opcionesFoto() }
        findViewById<TextView>(R.id.btnGuardarPerfil).setOnClickListener { guardar(uid, it as TextView) }
        findViewById<TextView>(R.id.btnCambiarEmail).setOnClickListener { dialogoCambiarEmail() }
        findViewById<TextView>(R.id.btnCambiarPassword).setOnClickListener { dialogoCambiarPassword() }
        findViewById<TextView>(R.id.btnCerrarSesionPerfil).setOnClickListener {
            AlertDialog.Builder(this)
                .setMessage("¿Cerrar sesión?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Cerrar sesión") { _, _ ->
                    Sesion.cerrarSesion(this)
                    aviso("Sesión cerrada")
                    finish()
                }
                .show()
        }

        // Cabecera
        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // Barra inferior
        Navegacion.configurar(this, R.id.navProfile)
    }

    override fun onStart() {
        super.onStart()
        val uid = Sesion.uid() ?: return
        escuchaJuegos = JuegosRepository.escucharDeDueno(uid, { juegos ->
            adaptador.actualizar(juegos)
            tvSinJuegos.visibility = if (juegos.isEmpty()) View.VISIBLE else View.GONE
        }, { e ->
            tvSinJuegos.visibility = View.VISIBLE
            tvSinJuegos.text = "No se pudieron cargar tus juegos: ${e.message}"
        })
    }

    override fun onStop() {
        super.onStop()
        escuchaJuegos?.remove()
        escuchaJuegos = null
    }

    // ---------- datos del perfil ----------

    // Lee el perfil público (nombre, ciudad, foto, valoración) y el privado (correo, dirección)
    private fun cargarDatos(uid: String) {
        val usuario = FirebaseFirestore.getInstance().collection("usuarios").document(uid)
        usuario.get().addOnSuccessListener { doc ->
            nombreGuardado = doc.getString("username") ?: Sesion.nombreUsuario(this)
            etNombre.setText(nombreGuardado)
            mostrarNombre(nombreGuardado)
            etCiudad.setText(doc.getString("ciudad") ?: "")
            val foto = doc.getString("foto") ?: ""
            Sesion.guardarFotoPerfil(this, foto) // para el avatar de las demás pantallas
            mostrarFoto(Juego.textoAFoto(foto))
            val valoracion = doc.getDouble("valoracion") ?: 0.0
            val opiniones = doc.getLong("numValoraciones") ?: 0L
            findViewById<TextView>(R.id.tvValoracionPerfil).text =
                if (opiniones == 0L) "★ Nuevo" else String.format(Locale.US, "★ %.1f (%d)", valoracion, opiniones)
        }
        usuario.collection("privado").document("perfil").get().addOnSuccessListener { doc ->
            findViewById<TextView>(R.id.tvEmailPerfil).text =
                FirebaseAuth.getInstance().currentUser?.email ?: doc.getString("email") ?: ""
            etDireccion.setText(doc.getString("direccion") ?: "")
        }
    }

    // Guarda nombre, ciudad, dirección y foto. Si cambia el nombre, también lo cambia
    // en los juegos publicados para que el catálogo muestre el nuevo como dueño.
    private fun guardar(uid: String, boton: TextView) {
        val nombre = etNombre.text.toString().trim()
        val ciudad = etCiudad.text.toString().trim()
        val direccion = etDireccion.text.toString().trim()
        if (nombre.isEmpty()) {
            etNombre.error = "Escribe un nombre de usuario"
            return
        }
        if (ciudad.isEmpty()) {
            etCiudad.error = "Indica tu ciudad"
            return
        }
        if (direccion.isEmpty()) {
            etDireccion.error = "Indica una dirección para envíos"
            return
        }

        val db = FirebaseFirestore.getInstance()
        val usuario = db.collection("usuarios").document(uid)
        val publico = hashMapOf<String, Any>("username" to nombre, "ciudad" to ciudad)
        fotoPendiente?.let { publico["foto"] = it }
        val cambiaNombre = nombre != nombreGuardado

        boton.isEnabled = false
        boton.text = "Guardando..."
        db.batch()
            .update(usuario, publico)
            .update(usuario.collection("privado").document("perfil"), "direccion", direccion)
            .commit()
            .addOnSuccessListener {
                // copia local que usan las demás pantallas
                getSharedPreferences(Sesion.PREFS, Context.MODE_PRIVATE).edit()
                    .putString("NOMBRE_USUARIO", nombre)
                    .putString("username", nombre)
                    .putString("city", ciudad)
                    .putString("address", direccion)
                    .apply()
                fotoPendiente?.let { Sesion.guardarFotoPerfil(this, it) }
                if (cambiaNombre) actualizarNombreEnMisJuegos(uid, nombre)
                nombreGuardado = nombre
                fotoPendiente = null
                mostrarNombre(nombre)
                boton.isEnabled = true
                boton.text = "Guardar cambios"
                aviso("Perfil guardado")
            }
            .addOnFailureListener { e ->
                boton.isEnabled = true
                boton.text = "Guardar cambios"
                aviso("No se pudo guardar: ${e.message}")
            }
    }

    private fun actualizarNombreEnMisJuegos(uid: String, nombre: String) {
        val db = FirebaseFirestore.getInstance()
        db.collection("juegos").whereEqualTo("duenoId", uid).get().addOnSuccessListener { juegos ->
            if (juegos.isEmpty) return@addOnSuccessListener
            val lote = db.batch()
            juegos.documents.forEach { lote.update(it.reference, "duenoNombre", nombre) }
            lote.commit()
        }
    }

    private fun mostrarNombre(nombre: String) {
        findViewById<TextView>(R.id.tvNombrePerfil).text = nombre
        if (nombre.isNotEmpty()) tvAvatar.text = nombre.first().uppercase()
    }

    // ---------- foto de perfil ----------

    private fun opcionesFoto() {
        val opciones = mutableListOf("Hacer una foto", "Elegir de la galería")
        if (tieneFoto) opciones += "Quitar la foto"
        AlertDialog.Builder(this)
            .setTitle("Foto de perfil")
            .setItems(opciones.toTypedArray()) { _, i ->
                when (opciones[i]) {
                    "Hacer una foto" -> abrirCamara()
                    "Elegir de la galería" -> elegirFoto.launch("image/*")
                    else -> {
                        fotoPendiente = ""
                        mostrarFoto(null)
                        aviso("Pulsa Guardar cambios para quitarla")
                    }
                }
            }
            .show()
    }

    private fun abrirCamara() {
        val permiso = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
        if (permiso == PackageManager.PERMISSION_GRANTED) hacerFoto.launch(null)
        else pedirPermisoCamara.launch(Manifest.permission.CAMERA)
    }

    // Se reduce y se guarda como texto, igual que las fotos de los juegos
    private fun ponerFotoNueva(foto: Bitmap) {
        fotoPendiente = Juego.fotoATexto(foto)
        mostrarFoto(Juego.textoAFoto(fotoPendiente ?: ""))
        aviso("Pulsa Guardar cambios para guardar la foto")
    }

    private fun mostrarFoto(foto: Bitmap?) {
        tieneFoto = foto != null
        if (foto != null) imgFoto.setImageBitmap(foto)
        imgFoto.visibility = if (foto != null) View.VISIBLE else View.GONE
        tvAvatar.visibility = if (foto != null) View.GONE else View.VISIBLE
    }

    // Abre una imagen de la galería ya reducida (las fotos del móvil pueden ser enormes)
    private fun cargarDeGaleria(uri: Uri): Bitmap? = try {
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, medidas) }
        var reduccion = 1
        while (maxOf(medidas.outWidth, medidas.outHeight) / (reduccion * 2) >= 960) reduccion *= 2
        val opciones = BitmapFactory.Options().apply { inSampleSize = reduccion }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opciones) }
    } catch (e: Exception) {
        null
    }

    // ---------- correo y contraseña (Firebase pide la contraseña actual) ----------

    private fun campo(pista: String, tipo: Int) = EditText(this).apply {
        hint = pista
        inputType = tipo
    }

    private fun formulario(vararg campos: EditText) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val margen = (20 * resources.displayMetrics.density).toInt()
        setPadding(margen, margen / 2, margen, 0)
        campos.forEach { addView(it) }
    }

    private fun dialogoCambiarEmail() {
        val nuevo = campo("Correo nuevo", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val actual = campo("Contraseña actual", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        AlertDialog.Builder(this)
            .setTitle("Cambiar correo")
            .setMessage("Te enviaremos un enlace al correo nuevo. El cambio se hace cuando lo confirmes.")
            .setView(formulario(nuevo, actual))
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Enviar enlace") { _, _ ->
                val correo = nuevo.text.toString().trim()
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(correo).matches()) return@setPositiveButton aviso("Correo no válido")
                reautenticar(actual.text.toString()) { usuario ->
                    usuario.verifyBeforeUpdateEmail(correo)
                        .addOnSuccessListener {
                            aviso("Revisa $correo y pulsa el enlace. Hasta entonces sigues entrando con el actual.")
                        }
                        .addOnFailureListener { e -> errorCuenta(e) }
                }
            }
            .show()
    }

    private fun dialogoCambiarPassword() {
        val tipo = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val actual = campo("Contraseña actual", tipo)
        val nueva = campo("Contraseña nueva (mínimo 6)", tipo)
        val repetir = campo("Repite la contraseña nueva", tipo)
        AlertDialog.Builder(this)
            .setTitle("Cambiar contraseña")
            .setView(formulario(actual, nueva, repetir))
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Cambiar") { _, _ ->
                val clave = nueva.text.toString()
                if (clave.length < 6) return@setPositiveButton aviso("La contraseña nueva necesita al menos 6 caracteres")
                if (clave != repetir.text.toString()) return@setPositiveButton aviso("Las contraseñas nuevas no coinciden")
                reautenticar(actual.text.toString()) { usuario ->
                    usuario.updatePassword(clave)
                        .addOnSuccessListener { aviso("Contraseña cambiada") }
                        .addOnFailureListener { e -> errorCuenta(e) }
                }
            }
            .show()
    }

    // Firebase solo deja cambiar el correo o la contraseña si se acaba de confirmar la actual
    private fun reautenticar(clave: String, despues: (com.google.firebase.auth.FirebaseUser) -> Unit) {
        val usuario = FirebaseAuth.getInstance().currentUser ?: return aviso("Inicia sesión de nuevo")
        val correo = usuario.email ?: return aviso("Inicia sesión de nuevo")
        if (clave.isEmpty()) return aviso("Escribe tu contraseña actual")
        usuario.reauthenticate(EmailAuthProvider.getCredential(correo, clave))
            .addOnSuccessListener { despues(usuario) }
            .addOnFailureListener { e -> errorCuenta(e) }
    }

    private fun errorCuenta(e: Exception) = aviso(when (e) {
        is FirebaseAuthWeakPasswordException -> "La contraseña nueva es demasiado débil"
        is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo"
        is FirebaseAuthInvalidCredentialsException -> "La contraseña actual no es correcta"
        else -> "No se pudo cambiar: ${e.message}"
    })

    // ---------- mis juegos ----------

    // Al pulsar uno de mis juegos: ver, editar, volver a ponerlo disponible o retirarlo
    private fun opcionesJuego(juego: Juego) {
        val opciones = mutableListOf("Ver ficha", "Editar")
        if (!juego.disponible) opciones += "Volver a ponerlo disponible"
        opciones += "Retirar del catálogo"
        AlertDialog.Builder(this)
            .setTitle(juego.titulo)
            .setItems(opciones.toTypedArray()) { _, i ->
                when (opciones[i]) {
                    "Ver ficha" -> ListaJuegos.abrirFicha(this, juego)
                    "Editar" -> startActivity(
                        Intent(this, PublicarActivity::class.java).putExtra(PublicarActivity.EDITAR_JUEGO_ID, juego.id)
                    )
                    "Volver a ponerlo disponible" -> JuegosRepository.cambiarDisponible(juego.id, true, null)
                    else -> confirmarRetirar(juego)
                }
            }
            .show()
    }

    private fun confirmarRetirar(juego: Juego) {
        AlertDialog.Builder(this)
            .setMessage("¿Retirar ${juego.titulo} del catálogo? Se borrará y no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Retirar") { _, _ ->
                JuegosRepository.retirar(juego.id)
                    .addOnSuccessListener { aviso("Juego retirado") }
                    .addOnFailureListener { e -> aviso("No se pudo retirar: ${e.message}") }
            }
            .show()
    }

    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()
}
