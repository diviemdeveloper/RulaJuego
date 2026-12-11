// ==========================================================================
// ARCHIVO: PublicarActivity.kt
// QUÉ ES: la pantalla para PUBLICAR un juego en el catálogo:
// foto con la cámara, título, consola, estado, modalidad, precio y descripción.
// TAMBIÉN SIRVE PARA EDITAR: si se abre con el extra EDITAR_JUEGO_ID, carga
// un juego tuyo, rellena el formulario y "Publicar" pasa a "Guardar cambios".
// SU DISEÑO ESTÁ EN: res/layout/activity_publicar.xml
// ==========================================================================
package com.example.rulajuego

// IMPORTS: permisos y cámara de Android, vistas, Firebase y nuestras clases.
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import java.util.Locale
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.ajustes.AjustesActivity
import com.example.rulajuego.catalogo.Juego
import com.example.rulajuego.chat.ChatsListActivity
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

// Esta clase es una pantalla (hereda de AppCompatActivity).
class PublicarActivity : AppCompatActivity() {
    // VARIABLES:
    // modalidadSeleccionada = "Cambio", "Alquiler" o "Préstamo" (empieza en Cambio).
    private var modalidadSeleccionada = "Cambio"

    // fotoTomada = la foto hecha con la cámara (null si no se ha hecho ninguna).
    private var fotoTomada: Bitmap? = null

    // juegoEditado = id del juego que estamos editando; null si estamos publicando uno nuevo.
    private var juegoEditado: String? = null

    // Las vistas de la caja de la foto: el icono/imagen y sus dos textos.
    private lateinit var imgIconoFoto: ImageView
    private lateinit var tvEstadoFoto: TextView
    private lateinit var tvSubtextoFoto: TextView

    // LANZADOR DE LA CÁMARA.
    // registerForActivityResult prepara "abrir algo y esperar su resultado".
    // TakePicturePreview = abre la cámara y nos devuelve la foto como imagen (Bitmap) pequeña.
    // Hay que declararlo aquí arriba (no dentro de una función): Android lo exige.
    private val tomarFotoLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview()

    // Cuando vuelve de la cámara: si hay foto, la guardamos, la mostramos y cambiamos los textos.
    ) { bitmap ->
        if (bitmap != null) {
            fotoTomada = bitmap
            mostrarFoto(bitmap)

            tvEstadoFoto.text = "Foto del disco capturada"
            tvSubtextoFoto.text = "Toca de nuevo si quieres repetir la foto"
            Toast.makeText(this, "Foto adjuntada correctamente", Toast.LENGTH_SHORT).show()
        }
    }

    // LANZADOR DEL PERMISO DE CÁMARA.
    // La cámara es un permiso "peligroso": además de estar en el AndroidManifest.xml,
    // hay que pedírselo al usuario con una ventanita.
    private val pedirPermisoCamaraLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()

    // Si dice que sí, abrimos la cámara. Si dice que no, le avisamos de que hace falta.
    ) { concedido ->
        if (concedido) {
            tomarFotoLauncher.launch(null)
        } else {
            Toast.makeText(
                this,
                "Necesitas aceptar el permiso de cámara para hacer la foto",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // onCreate = se ejecuta una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conectamos con el diseño activity_publicar.xml.
        setContentView(R.layout.activity_publicar)

        // Buscamos todas las vistas del formulario por su id.
        val layoutSubirFoto = findViewById<LinearLayout>(R.id.layoutSubirFoto)
        imgIconoFoto = findViewById(R.id.imgIconoFoto)
        tvEstadoFoto = findViewById(R.id.tvEstadoFoto)
        tvSubtextoFoto = findViewById(R.id.tvSubtextoFoto)

        val etTituloJuego = findViewById<EditText>(R.id.etTituloJuego)
        val spinnerConsola = findViewById<Spinner>(R.id.spinnerConsola)
        val spinnerEstado = findViewById<Spinner>(R.id.spinnerEstado)
        val etDescripcionJuego = findViewById<EditText>(R.id.etDescripcionJuego)

        val btnModCambio = findViewById<TextView>(R.id.btnModCambio)
        val btnModAlquiler = findViewById<TextView>(R.id.btnModAlquiler)
        val btnModPrestamo = findViewById<TextView>(R.id.btnModPrestamo)
        val btnPublicarCatalogo = findViewById<TextView>(R.id.btnPublicarCatalogo)
        val layoutPrecio = findViewById<LinearLayout>(R.id.layoutPrecio)
        val etPrecioDia = findViewById<EditText>(R.id.etPrecioDia)

        // CABECERA: "Invitado" -> login; mensajes -> chats; engranaje -> Ajustes.
        findViewById<TextView>(R.id.tvBadgeInvitado).setOnClickListener { Sesion.abrirLogin(this) }
        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // DESPLEGABLES: las opciones de consola y de estado físico.
        val consolas = arrayOf("PlayStation 5", "PlayStation 4", "Nintendo Switch", "Xbox Series X", "PC")
        val estados = arrayOf("Como nuevo", "Buen estado", "Precintado", "Con marcas de uso")

        // Les ponemos un adaptador con texto claro sobre fondo oscuro (función al final del archivo).
        spinnerConsola.adapter = crearAdapterOscuro(consolas)
        spinnerEstado.adapter = crearAdapterOscuro(estados)

        // Al tocar la caja discontinua: comprobamos el permiso y abrimos la cámara.
        layoutSubirFoto.setOnClickListener {
            abrirCamaraConPermiso()
        }

        // Función dentro de onCreate que marca la modalidad elegida:
        fun actualizarModalidad(seleccion: String) {
            // 1) La guardamos.
            modalidadSeleccionada = seleccion

            // 2) El campo "Precio por día" solo se ve en Alquiler.
            layoutPrecio.visibility = if (seleccion == "Alquiler") View.VISIBLE else View.GONE

            // 3) Emparejamos cada nombre con su botón...
            val botones = listOf(
                "Cambio" to btnModCambio,
                "Alquiler" to btnModAlquiler,
                "Préstamo" to btnModPrestamo
            )

            // ...y los recorremos: el elegido en turquesa, los demás en oscuro.
            for ((nombre, boton) in botones) {
                if (nombre == seleccion) {
                    boton.setBackgroundResource(R.drawable.banner_turquesa_oscuro)
                    boton.setTextColor(ContextCompat.getColor(this, R.color.rula_turquesa))
                } else {
                    boton.setBackgroundResource(R.drawable.borde_redondo_oscuro)
                    boton.setTextColor(ContextCompat.getColor(this, R.color.rula_gris_mando))
                }
            }
        }

        // Cada botón de modalidad llama a la función anterior con su nombre.
        btnModCambio.setOnClickListener { actualizarModalidad("Cambio") }
        btnModAlquiler.setOnClickListener { actualizarModalidad("Alquiler") }
        btnModPrestamo.setOnClickListener { actualizarModalidad("Préstamo") }

        // MODO EDICIÓN: si nos llega el id de un juego, estamos editando.
        juegoEditado = intent.getStringExtra(EDITAR_JUEGO_ID)

        // Solo si hay id: cambiamos los textos de la pantalla y del botón...
        juegoEditado?.let { id ->
            findViewById<TextView>(R.id.tvTituloPantalla).text = "Editar juego"
            findViewById<TextView>(R.id.tvSubtituloPantalla).text = "Cambia lo que quieras y guarda"
            btnPublicarCatalogo.text = "Guardar cambios"

            // ...y leemos el juego de Firestore.
            FirebaseFirestore.getInstance().collection("juegos").document(id).get()
                .addOnSuccessListener { doc ->
                    // Seguridad: si el juego no existe o NO es mío, salimos de la pantalla.
                    if (!doc.exists() || doc.getString("duenoId") != Sesion.uid()) {
                        Toast.makeText(this, "Solo puedes editar tus propios juegos", Toast.LENGTH_SHORT).show()
                        finish()
                        return@addOnSuccessListener
                    }

                    // Rellenamos el formulario con los datos guardados:
                    // título, descripción, consola y estado en los desplegables...
                    etTituloJuego.setText(doc.getString("titulo") ?: "")
                    etDescripcionJuego.setText(doc.getString("descripcion") ?: "")
                    seleccionar(spinnerConsola, consolas, nombreConsola(doc.getString("consola") ?: ""))
                    seleccionar(spinnerEstado, estados, doc.getString("estado") ?: "")

                    // ...la modalidad (en la base de datos se guarda en minúsculas y sin tilde)...
                    actualizarModalidad(when (doc.getString("modalidad")) {
                        "alquiler" -> "Alquiler"
                        "prestamo" -> "Préstamo"
                        else -> "Cambio"
                    })

                    // ...el precio con 2 decimales (si tiene)...
                    val precio = doc.getDouble("precioDia") ?: 0.0
                    if (precio > 0.0) etPrecioDia.setText(String.format(Locale.US, "%.2f", precio))

                    // ...y la foto actual, si tiene. Se mantiene salvo que se haga otra.
                    val foto = Juego.textoAFoto(doc.getString("foto") ?: "")
                    if (foto != null) {
                        mostrarFoto(foto)
                        tvEstadoFoto.text = "Foto actual del juego"
                    }
                }
        }

        // BOTÓN PUBLICAR / GUARDAR CAMBIOS:
        btnPublicarCatalogo.setOnClickListener {
            // 1) Hace falta sesión: si es invitado, le mandamos al login.
            if (!Sesion.estaLogueado(this)) {
                Toast.makeText(this, "Inicia sesión para publicar un juego", Toast.LENGTH_SHORT).show()
                Sesion.abrirLogin(this)
                return@setOnClickListener
            }

            // 2) El título es obligatorio.
            val titulo = etTituloJuego.text.toString().trim()
            if (titulo.isEmpty()) {
                etTituloJuego.error = "Escribe el título del juego"
                etTituloJuego.requestFocus()
                return@setOnClickListener
            }

            // 3) El precio solo se pide en alquiler y tiene que ser mayor que 0.
            // replace(',', '.') = acepta "2,50" y "2.50". toDoubleOrNull() = convierte a número (null si no es un número).
            var precioDia = 0.0
            if (modalidadSeleccionada == "Alquiler") {
                precioDia = etPrecioDia.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0
                if (precioDia <= 0.0) {
                    etPrecioDia.error = "Indica el precio por día"
                    etPrecioDia.requestFocus()
                    return@setOnClickListener
                }
            }

            // 4) La consola elegida en el desplegable.
            val consola = spinnerConsola.selectedItem.toString()

            // 5) Preparamos los datos del juego con los nombres de campo de la base de datos
            // (ver MODELO_DATOS.md). "Any?" = cualquier tipo de valor, también null.
            val juego = hashMapOf<String, Any?>(
                "titulo" to titulo,

                // plataforma = la familia de la consola (PlayStation, Xbox, Nintendo o PC); la usa el filtro "Consolas".
                "plataforma" to plataformaDe(consola),
                "consola" to consola,

                // La modalidad se guarda en minúsculas y sin tilde.
                "modalidad" to when (modalidadSeleccionada) {
                    "Alquiler" -> "alquiler"
                    "Préstamo" -> "prestamo"
                    else -> "intercambio"
                },
                "estado" to spinnerEstado.selectedItem.toString(),
                "descripcion" to etDescripcionJuego.text.toString().trim(),
                "precioDia" to precioDia,

                // Datos del dueño: mi uid, mi nombre y valoración 0.
                "duenoId" to Sesion.uid(),
                "duenoNombre" to Sesion.nombreUsuario(this),
                "duenoValoracion" to 0.0,

                // Sin carátula de ejemplo (eso era solo para los juegos de prueba).
                "caratula" to "",

                // La foto convertida a texto (Base64) y reducida; "" si no se hizo foto.
                "foto" to (fotoTomada?.let { Juego.fotoATexto(it) } ?: ""),

                // Recién publicado: disponible, sin reserva y con la fecha del servidor.
                "disponible" to true,
                "reservadoPor" to null,
                "fechaPublicacion" to FieldValue.serverTimestamp()
            )

            // 6) Si estamos editando, guardamos los cambios en vez de crear un juego nuevo.
            val editando = juegoEditado
            if (editando != null) {
                guardarCambios(editando, juego, btnPublicarCatalogo)
                return@setOnClickListener
            }

            // 7) Publicar uno nuevo: desactivamos el botón y escribimos "Publicando..."
            btnPublicarCatalogo.isEnabled = false
            btnPublicarCatalogo.text = "Publicando..."

            // add() crea un documento nuevo en la colección "juegos" con un id automático.
            FirebaseFirestore.getInstance().collection("juegos").add(juego)

                // Si va bien: avisamos y cerramos la pantalla.
                .addOnSuccessListener {
                    Toast.makeText(
                        this,
                        "Juego publicado: $titulo ($consola - $modalidadSeleccionada)",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                }

                // Si falla: reactivamos el botón y mostramos el error.
                .addOnFailureListener { e ->
                    btnPublicarCatalogo.isEnabled = true
                    btnPublicarCatalogo.text = "Publicar en catálogo"
                    Toast.makeText(this, "No se pudo publicar: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }

        // BARRA INFERIOR (Navegacion.kt). Estamos en la pestaña "Publicar".
        Navegacion.configurar(this, R.id.navPublish)
    }

    // Cada vez que vuelve a verse: "Invitado" o el avatar, según haya sesión.
    override fun onResume() {
        super.onResume()
        val logueado = Sesion.estaLogueado(this)
        findViewById<TextView>(R.id.tvBadgeInvitado).visibility = if (logueado) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tvUserAvatar).apply {
            visibility = if (logueado) View.VISIBLE else View.GONE
            if (logueado) Sesion.ponerAvatar(this)
        }
    }

    // Guarda los cambios de un juego que se está editando.
    private fun guardarCambios(id: String, juego: HashMap<String, Any?>, boton: TextView) {
        // Copiamos los datos y QUITAMOS los que no deben cambiar al editar:
        // el dueño, la valoración, la carátula, la disponibilidad, la reserva y la fecha.
        val cambios = HashMap(juego)
        listOf("duenoId", "duenoNombre", "duenoValoracion", "caratula",
            "disponible", "reservadoPor", "fechaPublicacion").forEach { cambios.remove(it) }

        // Si no se ha hecho foto nueva, quitamos "foto" para conservar la que había.
        if (fotoTomada == null) cambios.remove("foto")

        // Desactivamos el botón y actualizamos (update) solo esos campos del documento.
        boton.isEnabled = false
        boton.text = "Guardando..."
        FirebaseFirestore.getInstance().collection("juegos").document(id).update(cambios)

            // Bien: avisamos y cerramos.
            .addOnSuccessListener {
                Toast.makeText(this, "Cambios guardados", Toast.LENGTH_SHORT).show()
                finish()
            }

            // Mal: reactivamos el botón y mostramos el error.
            .addOnFailureListener { e ->
                boton.isEnabled = true
                boton.text = "Guardar cambios"
                Toast.makeText(this, "No se pudieron guardar: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // Pone una foto en la caja: quita el margen y el color del icono y la recorta
    // para que llene el hueco (CENTER_CROP).
    private fun mostrarFoto(foto: Bitmap) {
        imgIconoFoto.setPadding(0, 0, 0, 0)
        imgIconoFoto.imageTintList = null
        imgIconoFoto.scaleType = ImageView.ScaleType.CENTER_CROP
        imgIconoFoto.setImageBitmap(foto)
    }

    // Marca en un desplegable la opción que coincide con "valor".
    // indexOf da su posición (o -1 si no está).
    private fun seleccionar(spinner: Spinner, opciones: Array<String>, valor: String) {
        val i = opciones.indexOf(valor)
        if (i >= 0) spinner.setSelection(i)
    }

    // Los juegos de ejemplo guardaban la consola abreviada (PS5, Switch...).
    // Esta función la pasa al nombre completo del desplegable.
    private fun nombreConsola(consola: String): String = when (consola) {
        "PS5" -> "PlayStation 5"
        "PS4" -> "PlayStation 4"
        "Switch" -> "Nintendo Switch"
        else -> consola
    }

    // Saca la familia de la consola: "PlayStation 5" -> "PlayStation", etc.
    // startsWith = "empieza por".
    private fun plataformaDe(consola: String): String = when {
        consola.startsWith("PlayStation") -> "PlayStation"
        consola.startsWith("Xbox") -> "Xbox"
        consola.startsWith("Nintendo") -> "Nintendo"
        else -> "PC"
    }

    // Si ya tenemos permiso de cámara, la abrimos; si no, lo pedimos primero.
    private fun abrirCamaraConPermiso() {
        val permisoConcedido = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (permisoConcedido) {
            tomarFotoLauncher.launch(null)
        } else {
            pedirPermisoCamaraLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Crea un adaptador para los desplegables con texto claro sobre fondo oscuro:
    private fun crearAdapterOscuro(items: Array<String>): ArrayAdapter<String> {
        return object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            // getView = la opción que se ve con el desplegable cerrado.
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getView(position, convertView, parent) as TextView
                tv.setTextColor(ContextCompat.getColor(this@PublicarActivity, R.color.rula_fondo_claro))
                tv.textSize = 13f
                return tv
            }

            // getDropDownView = cada fila de la lista abierta.
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getDropDownView(position, convertView, parent) as TextView
                tv.setBackgroundColor(ContextCompat.getColor(this@PublicarActivity, R.color.rula_superficie_oscuro))
                tv.setTextColor(ContextCompat.getColor(this@PublicarActivity, R.color.rula_fondo_claro))
                tv.setPadding(24, 20, 24, 20)
                return tv
            }
        }
    }

    // EDITAR_JUEGO_ID = el nombre del "extra" para abrir esta pantalla en modo edición.
    // Lo usan la ficha técnica y el perfil.
    companion object {
        const val EDITAR_JUEGO_ID = "editar_juego_id"
    }
}
