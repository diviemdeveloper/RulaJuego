package com.example.rulajuego

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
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

class PublicarActivity : AppCompatActivity() {

    private var modalidadSeleccionada = "Cambio"
    private var fotoTomada: Bitmap? = null

    private lateinit var imgIconoFoto: ImageView
    private lateinit var tvEstadoFoto: TextView
    private lateinit var tvSubtextoFoto: TextView

    // 1. Lanzador de la cámara para capturar la foto
    private val tomarFotoLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            fotoTomada = bitmap
            imgIconoFoto.setPadding(0, 0, 0, 0)
            imgIconoFoto.imageTintList = null
            imgIconoFoto.scaleType = ImageView.ScaleType.CENTER_CROP
            imgIconoFoto.setImageBitmap(bitmap)

            tvEstadoFoto.text = "Foto del disco capturada"
            tvSubtextoFoto.text = "Toca de nuevo si quieres repetir la foto"
            Toast.makeText(this, "Foto adjuntada correctamente", Toast.LENGTH_SHORT).show()
        }
    }

    // 2. Lanzador para pedir el permiso CAMERA al usuario
    private val pedirPermisoCamaraLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_publicar)

        // Referencias de vistas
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

        // Cabecera (igual que en el resto de pantallas)
        findViewById<TextView>(R.id.tvBadgeInvitado).setOnClickListener { Sesion.abrirLogin(this) }
        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // Configurar Spinners (Consola y Estado físico)
        val consolas = arrayOf("PlayStation 5", "PlayStation 4", "Nintendo Switch", "Xbox Series X", "PC")
        val estados = arrayOf("Como nuevo", "Buen estado", "Precintado", "Con marcas de uso")

        spinnerConsola.adapter = crearAdapterOscuro(consolas)
        spinnerEstado.adapter = crearAdapterOscuro(estados)

        // Al pulsar en la caja discontinua: comprobar permiso y abrir cámara
        layoutSubirFoto.setOnClickListener {
            abrirCamaraConPermiso()
        }

        // Selector de Modalidad (Cambio / Alquiler / Préstamo)
        fun actualizarModalidad(seleccion: String) {
            modalidadSeleccionada = seleccion
            // El precio por día solo se pide en alquiler
            layoutPrecio.visibility = if (seleccion == "Alquiler") View.VISIBLE else View.GONE
            val botones = listOf(
                "Cambio" to btnModCambio,
                "Alquiler" to btnModAlquiler,
                "Préstamo" to btnModPrestamo
            )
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

        btnModCambio.setOnClickListener { actualizarModalidad("Cambio") }
        btnModAlquiler.setOnClickListener { actualizarModalidad("Alquiler") }
        btnModPrestamo.setOnClickListener { actualizarModalidad("Préstamo") }

        // Botón Publicar en catálogo: guarda el juego en la colección "juegos" de Firestore
        btnPublicarCatalogo.setOnClickListener {
            if (!Sesion.estaLogueado(this)) {
                Toast.makeText(this, "Inicia sesión para publicar un juego", Toast.LENGTH_SHORT).show()
                Sesion.abrirLogin(this)
                return@setOnClickListener
            }

            val titulo = etTituloJuego.text.toString().trim()
            if (titulo.isEmpty()) {
                etTituloJuego.error = "Escribe el título del juego"
                etTituloJuego.requestFocus()
                return@setOnClickListener
            }

            var precioDia = 0.0
            if (modalidadSeleccionada == "Alquiler") {
                precioDia = etPrecioDia.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0
                if (precioDia <= 0.0) {
                    etPrecioDia.error = "Indica el precio por día"
                    etPrecioDia.requestFocus()
                    return@setOnClickListener
                }
            }

            val consola = spinnerConsola.selectedItem.toString()
            // Nombres del modelo de datos (MODELO_DATOS.md)
            val juego = hashMapOf(
                "titulo" to titulo,
                "plataforma" to plataformaDe(consola),
                "consola" to consola,
                "modalidad" to when (modalidadSeleccionada) {
                    "Alquiler" -> "alquiler"
                    "Préstamo" -> "prestamo"
                    else -> "intercambio"
                },
                "estado" to spinnerEstado.selectedItem.toString(),
                "descripcion" to etDescripcionJuego.text.toString().trim(),
                "precioDia" to precioDia,
                "duenoId" to Sesion.uid(),
                "duenoNombre" to Sesion.nombreUsuario(this),
                "duenoValoracion" to 0.0,
                "imagenUrl" to "",
                "caratula" to "",
                // la foto de la cámara, reducida y en texto (vacío si no se hizo)
                "foto" to (fotoTomada?.let { Juego.fotoATexto(it) } ?: ""),
                "disponible" to true,
                "reservadoPor" to null,
                "fechaPublicacion" to FieldValue.serverTimestamp()
            )

            btnPublicarCatalogo.isEnabled = false
            btnPublicarCatalogo.text = "Publicando..."
            FirebaseFirestore.getInstance().collection("juegos").add(juego)
                .addOnSuccessListener {
                    Toast.makeText(
                        this,
                        "Juego publicado: $titulo ($consola - $modalidadSeleccionada)",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                }
                .addOnFailureListener { e ->
                    btnPublicarCatalogo.isEnabled = true
                    btnPublicarCatalogo.text = "Publicar en catálogo"
                    Toast.makeText(this, "No se pudo publicar: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }

        // Barra de navegación inferior
        findViewById<ImageButton>(R.id.navExplore).setOnClickListener {
            finish() // vuelve a la pantalla anterior, como en el resto de pantallas
        }
        findViewById<ImageButton>(R.id.navPublish).setOnClickListener {
            // Ya estamos en Publicar
        }
        findViewById<ImageButton>(R.id.navShipments).setOnClickListener {
            Toast.makeText(this, "Abriendo Envíos...", Toast.LENGTH_SHORT).show()
        }
        findViewById<ImageButton>(R.id.navProfile).setOnClickListener {
            Toast.makeText(this, "Abriendo Perfil...", Toast.LENGTH_SHORT).show()
        }
    }

    // Al volver del login: "Invitado" o el avatar con la inicial
    override fun onResume() {
        super.onResume()
        val logueado = Sesion.estaLogueado(this)
        findViewById<TextView>(R.id.tvBadgeInvitado).visibility = if (logueado) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tvUserAvatar).apply {
            visibility = if (logueado) View.VISIBLE else View.GONE
            if (logueado) text = Sesion.nombreUsuario(this@PublicarActivity).first().uppercase()
        }
    }

    // Familia de la consola, como en el filtro "Consolas" del catálogo
    private fun plataformaDe(consola: String): String = when {
        consola.startsWith("PlayStation") -> "PlayStation"
        consola.startsWith("Xbox") -> "Xbox"
        consola.startsWith("Nintendo") -> "Nintendo"
        else -> "PC"
    }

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

    private fun crearAdapterOscuro(items: Array<String>): ArrayAdapter<String> {
        return object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getView(position, convertView, parent) as TextView
                tv.setTextColor(ContextCompat.getColor(this@PublicarActivity, R.color.rula_fondo_claro))
                tv.textSize = 13f
                return tv
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getDropDownView(position, convertView, parent) as TextView
                tv.setBackgroundColor(ContextCompat.getColor(this@PublicarActivity, R.color.rula_superficie_oscuro))
                tv.setTextColor(ContextCompat.getColor(this@PublicarActivity, R.color.rula_fondo_claro))
                tv.setPadding(24, 20, 24, 20)
                return tv
            }
        }
    }
}