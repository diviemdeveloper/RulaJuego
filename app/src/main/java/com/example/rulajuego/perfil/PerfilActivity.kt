// ==========================================================================
// ARCHIVO: perfil/PerfilActivity.kt
// QUÉ ES: la pestaña "Mi perfil". Desde aquí el usuario puede:
//   - cambiar su FOTO (cámara o galería) o quitarla
//   - cambiar su NOMBRE, CIUDAD y DIRECCIÓN
//   - cambiar su CORREO y su CONTRASEÑA (pidiendo la contraseña actual)
//   - ver y gestionar SUS JUEGOS publicados (ver, editar, reactivar, retirar)
//   - cerrar sesión
// SU DISEÑO ESTÁ EN: res/layout/activity_perfil.xml
// ==========================================================================
package com.example.rulajuego.perfil

import com.example.rulajuego.Navegacion

// IMPORTS: permisos, imágenes, diálogos, vistas, listas, Firebase y nuestras clases.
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
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

// Esta clase es una pantalla.
class PerfilActivity : AppCompatActivity() {
    // VARIABLES:
    // los tres campos editables (nombre, ciudad, dirección),
    private lateinit var etNombre: EditText
    private lateinit var etCiudad: EditText
    private lateinit var etDireccion: EditText

    // el aviso de "no has publicado ningún juego",
    private lateinit var tvSinJuegos: TextView

    // la foto redonda y la letra que se ve cuando no hay foto,
    private lateinit var imgFoto: ImageView
    private lateinit var tvAvatar: TextView

    // el adaptador de "Mis juegos" (el mismo del catálogo); al tocar un juego se abre un menú,
    private val adaptador = JuegosAdapter { juego -> opcionesJuego(juego) }

    // y el mando de la escucha de mis juegos.
    private var escuchaJuegos: ListenerRegistration? = null

    // fotoPendiente = cambio de foto SIN GUARDAR todavía:
    //   null = no se ha cambiado;  "" = quitar la foto;  texto = foto nueva (Base64).
    private var fotoPendiente: String? = null

    // tieneFoto = si ahora mismo se ve una foto (para ofrecer "Quitar la foto").
    private var tieneFoto = false

    // nombreGuardado = el nombre que hay en la base de datos (para saber si se ha cambiado).
    private var nombreGuardado = ""

    // LANZADORES (se declaran aquí porque Android lo exige):
    // hacerFoto = abre la cámara; si vuelve con foto, la ponemos como nueva.
    private val hacerFoto = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { foto ->
        if (foto != null) ponerFotoNueva(foto)
    }

    // elegirFoto = abre la galería; nos devuelve la "dirección" (Uri) de la imagen elegida.
    // La cargamos reducida; si no se puede abrir, avisamos.
    private val elegirFoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) cargarDeGaleria(uri)?.let { ponerFotoNueva(it) }
            ?: aviso("No se pudo abrir la imagen")
    }

    // pedirPermisoCamara = pide el permiso de cámara; si lo da, abre la cámara.
    private val pedirPermisoCamara = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) hacerFoto.launch(null) else aviso("Necesitas dar permiso de cámara para hacer la foto")
    }

    // onCreate = una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conectamos con el diseño activity_perfil.xml.
        setContentView(R.layout.activity_perfil)

        // Sin sesión no hay perfil: avisamos, abrimos el login y cerramos.
        val uid = Sesion.uid()
        if (uid == null || !Sesion.estaLogueado(this)) {
            aviso("Inicia sesión para ver tu perfil")
            Sesion.abrirLogin(this)
            finish()
            return
        }

        // Buscamos las vistas.
        etNombre = findViewById(R.id.etNombrePerfil)
        etCiudad = findViewById(R.id.etCiudadPerfil)
        etDireccion = findViewById(R.id.etDireccionPerfil)
        tvSinJuegos = findViewById(R.id.tvSinJuegos)
        imgFoto = findViewById(R.id.imgFotoPerfil)
        tvAvatar = findViewById(R.id.tvAvatarGrande)

        // La foto se recorta con la forma de su fondo (un círculo): así se ve redonda.
        imgFoto.clipToOutline = true

        // Preparamos la lista de "Mis juegos".
        findViewById<RecyclerView>(R.id.rvMisJuegos).apply {
            layoutManager = LinearLayoutManager(this@PerfilActivity)
            adapter = adaptador
        }

        // Mostramos el nombre guardado en el móvil (al instante) y cargamos el resto de Firestore.
        mostrarNombre(Sesion.nombreUsuario(this))
        cargarDatos(uid)

        // BOTONES:
        // tocar la foto o "Cambiar foto" -> menú de foto;
        findViewById<View>(R.id.layoutFotoPerfil).setOnClickListener { opcionesFoto() }
        findViewById<TextView>(R.id.tvCambiarFoto).setOnClickListener { opcionesFoto() }

        // "Guardar cambios" -> guardar ("it" es el propio botón);
        findViewById<TextView>(R.id.btnGuardarPerfil).setOnClickListener { guardar(uid, it as TextView) }

        // "Cambiar correo" y "Cambiar contraseña" -> sus diálogos;
        findViewById<TextView>(R.id.btnCambiarEmail).setOnClickListener { dialogoCambiarEmail() }
        findViewById<TextView>(R.id.btnCambiarPassword).setOnClickListener { dialogoCambiarPassword() }

        // "Cerrar sesión" -> confirmación; si acepta, cerramos sesión y salimos del perfil.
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

        // CABECERA: mensajes -> chats; engranaje -> Ajustes.
        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // BARRA INFERIOR (Navegacion.kt). Estamos en la pestaña "Perfil".
        Navegacion.configurar(this, R.id.navProfile)
    }

    // onStart: escuchamos MIS juegos (también los no disponibles) y mostramos
    // el aviso si no hay ninguno.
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

    // onStop: dejamos de escuchar.
    override fun onStop() {
        super.onStop()
        escuchaJuegos?.remove()
        escuchaJuegos = null
    }

    // CARGAR MIS DATOS DE FIRESTORE:
    private fun cargarDatos(uid: String) {
        val usuario = FirebaseFirestore.getInstance().collection("usuarios").document(uid)

        // 1) Perfil público (usuarios/{uid}): nombre, ciudad, foto y valoración.
        usuario.get().addOnSuccessListener { doc ->
            nombreGuardado = doc.getString("username") ?: Sesion.nombreUsuario(this)
            etNombre.setText(nombreGuardado)
            mostrarNombre(nombreGuardado)
            etCiudad.setText(doc.getString("ciudad") ?: "")
            val foto = doc.getString("foto") ?: ""

            // La foto también se guarda en el móvil, para el avatar de las demás pantallas.
            Sesion.guardarFotoPerfil(this, foto)
            mostrarFoto(Juego.textoAFoto(foto))

            // Valoración: "★ Nuevo" si nadie le ha valorado; si no, "★ 4.8 (12)".
            val valoracion = doc.getDouble("valoracion") ?: 0.0
            val opiniones = doc.getLong("numValoraciones") ?: 0L
            findViewById<TextView>(R.id.tvValoracionPerfil).text =
                if (opiniones == 0L) "★ Nuevo" else String.format(Locale.US, "★ %.1f (%d)", valoracion, opiniones)
        }

        // 2) Perfil privado: el correo (preferimos el de Firebase Authentication, que es el real)
        // y la dirección.
        usuario.collection("privado").document("perfil").get().addOnSuccessListener { doc ->
            findViewById<TextView>(R.id.tvEmailPerfil).text =
                FirebaseAuth.getInstance().currentUser?.email ?: doc.getString("email") ?: ""
            etDireccion.setText(doc.getString("direccion") ?: "")
        }
    }

    // GUARDAR CAMBIOS DEL PERFIL:
    private fun guardar(uid: String, boton: TextView) {
        // 1) Leemos los campos y comprobamos que ninguno esté vacío.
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

        // 2) Preparamos los cambios públicos: nombre y ciudad...
        val db = FirebaseFirestore.getInstance()
        val usuario = db.collection("usuarios").document(uid)
        val publico = hashMapOf<String, Any>("username" to nombre, "ciudad" to ciudad)

        // ...y la foto solo si se ha cambiado (o "" para quitarla).
        fotoPendiente?.let { publico["foto"] = it }

        // ¿Ha cambiado el nombre? ("!=" significa "distinto de")
        val cambiaNombre = nombre != nombreGuardado

        // 3) Desactivamos el botón y guardamos con un batch (todo o nada):
        // el perfil público y la dirección del perfil privado.
        boton.isEnabled = false
        boton.text = "Guardando..."
        db.batch()
            .update(usuario, publico)
            .update(usuario.collection("privado").document("perfil"), "direccion", direccion)
            .commit()

            // 4) Si va bien:
            .addOnSuccessListener {
                // - actualizamos la copia del móvil (nombre y dirección) que usan otras pantallas,
                getSharedPreferences(Sesion.PREFS, Context.MODE_PRIVATE).edit()
                    .putString("NOMBRE_USUARIO", nombre)
                    .putString("address", direccion)
                    .apply()

                // - guardamos la foto nueva en el móvil,
                fotoPendiente?.let { Sesion.guardarFotoPerfil(this, it) }

                // - si cambió el nombre, lo cambiamos también en mis juegos publicados,
                if (cambiaNombre) actualizarNombreEnMisJuegos(uid, nombre)

                // - y dejamos todo como "guardado".
                nombreGuardado = nombre
                fotoPendiente = null
                mostrarNombre(nombre)
                boton.isEnabled = true
                boton.text = "Guardar cambios"
                aviso("Perfil guardado")
            }

            // Si falla: reactivamos el botón y mostramos el error.
            .addOnFailureListener { e ->
                boton.isEnabled = true
                boton.text = "Guardar cambios"
                aviso("No se pudo guardar: ${e.message}")
            }
    }

    // Cada juego guarda una COPIA del nombre de su dueño ("duenoNombre").
    // Si cambio mi nombre, busco todos mis juegos y les actualizo ese campo en un batch.
    private fun actualizarNombreEnMisJuegos(uid: String, nombre: String) {
        val db = FirebaseFirestore.getInstance()
        db.collection("juegos").whereEqualTo("duenoId", uid).get().addOnSuccessListener { juegos ->
            if (juegos.isEmpty) return@addOnSuccessListener
            val lote = db.batch()
            juegos.documents.forEach { lote.update(it.reference, "duenoNombre", nombre) }
            lote.commit()
        }
    }

    // Pone el nombre en la tarjeta y su inicial en el círculo.
    private fun mostrarNombre(nombre: String) {
        findViewById<TextView>(R.id.tvNombrePerfil).text = nombre
        if (nombre.isNotEmpty()) tvAvatar.text = nombre.first().uppercase()
    }

    // MENÚ DE LA FOTO: "Hacer una foto", "Elegir de la galería" y, si hay foto, "Quitar la foto".
    private fun opcionesFoto() {
        val opciones = mutableListOf("Hacer una foto", "Elegir de la galería")
        if (tieneFoto) opciones += "Quitar la foto"
        AlertDialog.Builder(this)
            .setTitle("Foto de perfil")
            .setItems(opciones.toTypedArray()) { _, i ->
                // Según la opción elegida (i = su posición):
                when (opciones[i]) {
                    "Hacer una foto" -> abrirCamara()

                    // "image/*" = cualquier tipo de imagen.
                    "Elegir de la galería" -> elegirFoto.launch("image/*")

                    // Quitar: marcamos "" como pendiente y mostramos la inicial. Se aplica al pulsar Guardar.
                    else -> {
                        fotoPendiente = ""
                        mostrarFoto(null)
                        aviso("Pulsa Guardar cambios para quitarla")
                    }
                }
            }
            .show()
    }

    // Si tenemos permiso de cámara, la abrimos; si no, lo pedimos.
    private fun abrirCamara() {
        val permiso = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
        if (permiso == PackageManager.PERMISSION_GRANTED) hacerFoto.launch(null)
        else pedirPermisoCamara.launch(Manifest.permission.CAMERA)
    }

    // Una foto nueva: la reducimos y pasamos a texto (igual que las fotos de los juegos),
    // la mostramos y recordamos que hay que pulsar "Guardar cambios".
    private fun ponerFotoNueva(foto: Bitmap) {
        fotoPendiente = Juego.fotoATexto(foto)
        mostrarFoto(Juego.textoAFoto(fotoPendiente ?: ""))
        aviso("Pulsa Guardar cambios para guardar la foto")
    }

    // Muestra la foto (y oculta la letra) o, si es null, muestra la letra (y oculta la foto).
    private fun mostrarFoto(foto: Bitmap?) {
        tieneFoto = foto != null
        if (foto != null) imgFoto.setImageBitmap(foto)
        imgFoto.visibility = if (foto != null) View.VISIBLE else View.GONE
        tvAvatar.visibility = if (foto != null) View.GONE else View.VISIBLE
    }

    // CARGAR UNA FOTO DE LA GALERÍA YA REDUCIDA.
    // Las fotos del móvil pueden ser enormes (4000 píxeles) y llenar la memoria.
    private fun cargarDeGaleria(uri: Uri): Bitmap? = try {
        // 1) Leemos SOLO las medidas de la imagen, sin cargarla (inJustDecodeBounds).
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, medidas) }

        // 2) Calculamos cuánto reducirla: la dividimos entre 2, 4, 8... hasta que quede cerca de 960 píxeles.
        var reduccion = 1
        while (maxOf(medidas.outWidth, medidas.outHeight) / (reduccion * 2) >= 960) reduccion *= 2

        // 3) Ahora sí la cargamos, ya reducida (inSampleSize).
        val opciones = BitmapFactory.Options().apply { inSampleSize = reduccion }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opciones) }

    // Si algo falla al abrirla, devolvemos null (sin cerrar la app).
    } catch (e: Exception) {
        null
    }

    // Crea un campo de texto por código, con su pista (hint) y tipo de teclado.
    private fun campo(pista: String, tipo: Int) = EditText(this).apply {
        hint = pista
        inputType = tipo
    }

    // Junta varios campos en una columna con margen, para meterlos en un diálogo.
    // "vararg" = puede recibir uno o varios campos.
    private fun formulario(vararg campos: EditText) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val margen = (20 * resources.displayMetrics.density).toInt()
        setPadding(margen, margen / 2, margen, 0)
        campos.forEach { addView(it) }
    }

    // CAMBIAR EL CORREO: diálogo con el correo nuevo y la contraseña actual.
    private fun dialogoCambiarEmail() {
        val nuevo = campo("Correo nuevo", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val actual = campo("Contraseña actual", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        AlertDialog.Builder(this)
            .setTitle("Cambiar correo")
            .setMessage("Te enviaremos un enlace al correo nuevo. El cambio se hace cuando lo confirmes.")
            .setView(formulario(nuevo, actual))
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Enviar enlace") { _, _ ->
                // Al pulsar "Enviar enlace": comprobamos que el correo tiene buen formato...
                val correo = nuevo.text.toString().trim()
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(correo).matches()) return@setPositiveButton aviso("Correo no válido")

                // ...confirmamos la contraseña actual y pedimos a Firebase que envíe un enlace
                // al correo nuevo. El cambio se hace cuando el usuario pulse ese enlace.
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

    // CAMBIAR LA CONTRASEÑA: diálogo con la actual, la nueva y repetir la nueva.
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
                // Comprobamos: mínimo 6 caracteres y que las dos nuevas coincidan.
                val clave = nueva.text.toString()
                if (clave.length < 6) return@setPositiveButton aviso("La contraseña nueva necesita al menos 6 caracteres")
                if (clave != repetir.text.toString()) return@setPositiveButton aviso("Las contraseñas nuevas no coinciden")

                // Confirmamos la actual y cambiamos la contraseña.
                reautenticar(actual.text.toString()) { usuario ->
                    usuario.updatePassword(clave)
                        .addOnSuccessListener { aviso("Contraseña cambiada") }
                        .addOnFailureListener { e -> errorCuenta(e) }
                }
            }
            .show()
    }

    // CONFIRMAR LA CONTRASEÑA ACTUAL.
    // Firebase solo deja cambiar el correo o la contraseña si el usuario acaba de
    // demostrar que es él. Si la contraseña es correcta, ejecutamos "despues".
    private fun reautenticar(clave: String, despues: (com.google.firebase.auth.FirebaseUser) -> Unit) {
        val usuario = FirebaseAuth.getInstance().currentUser ?: return aviso("Inicia sesión de nuevo")
        val correo = usuario.email ?: return aviso("Inicia sesión de nuevo")
        if (clave.isEmpty()) return aviso("Escribe tu contraseña actual")

        // Creamos la "credencial" (correo + contraseña) y se la damos a Firebase para comprobarla.
        usuario.reauthenticate(EmailAuthProvider.getCredential(correo, clave))
            .addOnSuccessListener { despues(usuario) }
            .addOnFailureListener { e -> errorCuenta(e) }
    }

    // Traduce los errores de cuenta a español: contraseña débil, correo ya usado o contraseña actual incorrecta.
    private fun errorCuenta(e: Exception) = aviso(when (e) {
        is FirebaseAuthWeakPasswordException -> "La contraseña nueva es demasiado débil"
        is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo"
        is FirebaseAuthInvalidCredentialsException -> "La contraseña actual no es correcta"
        else -> "No se pudo cambiar: ${e.message}"
    })

    // MENÚ AL TOCAR UNO DE MIS JUEGOS:
    // "Ver ficha", "Editar", "Volver a ponerlo disponible" (solo si no lo está) y "Retirar del catálogo".
    private fun opcionesJuego(juego: Juego) {
        val opciones = mutableListOf("Ver ficha", "Editar")
        if (!juego.disponible) opciones += "Volver a ponerlo disponible"
        opciones += "Retirar del catálogo"
        AlertDialog.Builder(this)
            .setTitle(juego.titulo)
            .setItems(opciones.toTypedArray()) { _, i ->
                when (opciones[i]) {
                    // Ver ficha: abre su ficha técnica.
                    "Ver ficha" -> ListaJuegos.abrirFicha(this, juego)

                    // Editar: abre Publicar en modo edición con el id del juego.
                    "Editar" -> startActivity(
                        Intent(this, PublicarActivity::class.java).putExtra(PublicarActivity.EDITAR_JUEGO_ID, juego.id)
                    )

                    // Reactivar: vuelve a verse en el catálogo, sin reserva.
                    "Volver a ponerlo disponible" -> JuegosRepository.cambiarDisponible(juego.id, true, null)

                    // Retirar: con confirmación.
                    else -> confirmarRetirar(juego)
                }
            }
            .show()
    }

    // Pregunta antes de borrar el juego; si confirma, lo borra de Firestore.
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

    // Mensaje flotante largo (Toast).
    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()
}
