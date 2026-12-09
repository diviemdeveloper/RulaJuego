package com.example.rulajuego

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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

class PublicarActivity : AppCompatActivity() {

    private var modalidadSeleccionada = "Cambio"
    private var fotoAdjuntada = false

    private lateinit var imgIconoFoto: ImageView
    private lateinit var tvEstadoFoto: TextView
    private lateinit var tvSubtextoFoto: TextView

    // 1. Lanzador de la cámara para capturar la foto
    private val tomarFotoLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            fotoAdjuntada = true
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

        // Botón Publicar en catálogo
        btnPublicarCatalogo.setOnClickListener {
            val titulo = etTituloJuego.text.toString().trim()
            if (titulo.isEmpty()) {
                etTituloJuego.error = "Escribe el título del juego"
                return@setOnClickListener
            }

            val consola = spinnerConsola.selectedItem.toString()
            Toast.makeText(
                this,
                "Juego publicado: $titulo ($consola - $modalidadSeleccionada)",
                Toast.LENGTH_LONG
            ).show()
            finish()
        }

        // Barra de navegación inferior
        findViewById<ImageButton>(R.id.navExplore).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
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