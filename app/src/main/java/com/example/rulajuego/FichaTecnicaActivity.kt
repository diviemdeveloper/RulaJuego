package com.example.rulajuego

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale

class FichaTecnicaActivity : AppCompatActivity() {

    private val precioBase = 13.49
    private var seguroSeleccionado = false
    private var diasAlquiler = 5

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fichatecnica)

        // 1. Recibir los datos del juego enviados desde MainActivity
        val titulo = intent.getStringExtra("TITULO") ?: "God of War Ragnarök"
        val plataforma = intent.getStringExtra("PLATAFORMA") ?: "PS5"
        val tipo = intent.getStringExtra("TIPO") ?: "Alquiler"
        val estado = intent.getStringExtra("ESTADO") ?: "Como nuevo"
        val dueno = intent.getStringExtra("DUENO") ?: "Carlos_PS"
        val valoracion = intent.getStringExtra("VALORACION") ?: "4.9"
        val descripcion = intent.getStringExtra("DESCRIPCION")
            ?: "Edición física española con caja y disco impecables.\nEnvío protegido."

        // Rellenar la ficha técnica con los datos recibidos
        findViewById<TextView>(R.id.tvSubtituloHeader).text = "$plataforma • $tipo"
        findViewById<TextView>(R.id.tvPlataformaBadge).text = plataforma
        findViewById<TextView>(R.id.tvTipoOperacion).text = tipo
        findViewById<TextView>(R.id.tvValoracion).text = valoracion
        findViewById<TextView>(R.id.tvTituloJuego).text = titulo
        findViewById<TextView>(R.id.tvEstadoJuego).text = "Estado: $estado"
        findViewById<TextView>(R.id.tvDuenoJuego).text = "Dueño: $dueno"
        findViewById<TextView>(R.id.tvHablarCon).text = "Hablar con $dueno"
        findViewById<TextView>(R.id.tvDescripcion).text = descripcion

        // 2. Referencias de botones y formulario
        val btnBack = findViewById<ImageButton>(R.id.btnBack)
        val btnRegistrarme = findViewById<Button>(R.id.btnRegistrarme)
        val btnChatReservar = findViewById<Button>(R.id.btnChatReservar)
        val btnConfirmarEnvio = findViewById<Button>(R.id.btnConfirmarEnvio)

        val spinnerEmpresa = findViewById<Spinner>(R.id.spinnerEmpresa)
        val layoutFechaRecogida = findViewById<LinearLayout>(R.id.layoutFechaRecogida)
        val tvFechaRecogida = findViewById<TextView>(R.id.tvFechaRecogida)
        val etDireccionEntrega = findViewById<EditText>(R.id.etDireccionEntrega)
        val seekBarDuracion = findViewById<SeekBar>(R.id.seekBarDuracion)
        val tvDuracionDias = findViewById<TextView>(R.id.tvDuracionDias)
        val cbSeguroAntiRotura = findViewById<CheckBox>(R.id.cbSeguroAntiRotura)
        val tvPrecioTotal = findViewById<TextView>(R.id.tvPrecioTotal)

        // 3. Configurar el Spinner de empresas con texto claro sobre fondo oscuro
        val empresas = arrayOf("Correos Express", "SEUR", "MRW", "GLS", "InPost")
        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, empresas) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getView(position, convertView, parent) as TextView
                tv.setTextColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_fondo_claro))
                tv.textSize = 13f
                return tv
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getDropDownView(position, convertView, parent) as TextView
                tv.setBackgroundColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_superficie_oscuro))
                tv.setTextColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_fondo_claro))
                tv.setPadding(24, 20, 24, 20)
                return tv
            }
        }
        spinnerEmpresa.adapter = adapter

        // 4. Configurar el DatePickerDialog para la fecha de recogida
        layoutFechaRecogida.setOnClickListener {
            val calendario = Calendar.getInstance()
            val anio = calendario.get(Calendar.YEAR)
            val mes = calendario.get(Calendar.MONTH)
            val dia = calendario.get(Calendar.DAY_OF_MONTH)

            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                val fechaFormateada = String.format(Locale.getDefault(), "%02d/%02d/%d", dayOfMonth, month + 1, year)
                tvFechaRecogida.text = fechaFormateada
            }, anio, mes, dia).show()
        }

        // 5. Configurar el SeekBar de duración (mínimo 1 día)
        seekBarDuracion.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                diasAlquiler = if (progress < 1) 1 else progress
                tvDuracionDias.text = "$diasAlquiler días"
                actualizarPrecioTotal(tvPrecioTotal)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // 6. Configurar el CheckBox del seguro (+1,50€)
        cbSeguroAntiRotura.setOnCheckedChangeListener { _, isChecked ->
            seguroSeleccionado = isChecked
            actualizarPrecioTotal(tvPrecioTotal)
        }

        // Calcular precio inicial
        actualizarPrecioTotal(tvPrecioTotal)

        // 7. Acciones de los botones
        btnBack.setOnClickListener {
            finish()
        }

        btnRegistrarme.setOnClickListener {
            Toast.makeText(this, "Abriendo registro...", Toast.LENGTH_SHORT).show()
        }

        btnChatReservar.setOnClickListener {
            Toast.makeText(this, "Abriendo chat con $dueno...", Toast.LENGTH_SHORT).show()
        }

        btnConfirmarEnvio.setOnClickListener {
            val direccion = etDireccionEntrega.text.toString().trim()
            if (direccion.isEmpty()) {
                etDireccionEntrega.error = "Introduce una dirección de entrega"
                return@setOnClickListener
            }

            val empresa = spinnerEmpresa.selectedItem.toString()
            val fecha = tvFechaRecogida.text.toString()
            Toast.makeText(
                this,
                "Envío solicitado con $empresa para el $fecha ($diasAlquiler días)",
                Toast.LENGTH_LONG
            ).show()
        }

        // 8. Barra inferior (mismos IDs que MainActivity)
        findViewById<ImageButton>(R.id.navExplore).setOnClickListener {
            finish()
        }
        findViewById<ImageButton>(R.id.navPublish).setOnClickListener { }
        findViewById<ImageButton>(R.id.navShipments).setOnClickListener { }
        findViewById<ImageButton>(R.id.navProfile).setOnClickListener { }
    }

    private fun actualizarPrecioTotal(tvPrecioTotal: TextView) {
        var total = precioBase + ((diasAlquiler - 5) * 0.30)
        if (total < 5.0) total = 5.0
        if (seguroSeleccionado) total += 1.50

        tvPrecioTotal.text = String.format(Locale.GERMANY, "%.2f €", total)
    }
}