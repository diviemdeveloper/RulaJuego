package com.example.rulajuego

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.chat.ChatActivity
import com.example.rulajuego.chat.ChatRepository
import com.example.rulajuego.ajustes.AjustesActivity
import com.example.rulajuego.catalogo.Juego
import com.example.rulajuego.catalogo.JuegosRepository
import androidx.appcompat.app.AlertDialog
import com.example.rulajuego.chat.ChatsListActivity
import com.example.rulajuego.envios.EnviosActivity
import com.example.rulajuego.envios.OperacionesRepository
import com.example.rulajuego.perfil.PerfilActivity
import com.example.rulajuego.seguridad.Bloqueos
import com.example.rulajuego.seguridad.OpcionesUsuario
import com.example.rulajuego.seguridad.OrigenReporte
import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.Locale

class FichaTecnicaActivity : AppCompatActivity() {

    // 2,50 €/día en alquiler; 0 € en préstamo e intercambio (solo se paga el seguro si se marca)
    private var precioPorDia = 2.50

    // Datos del juego que se leen de Firestore al abrir la ficha
    private var juegoId: String? = null
    private var duenoId = ""
    private var reservadoPor: String? = null
    private var disponible = true
    private var fechaRecogida: String? = null
    private var seguroSeleccionado = false
    private var diasAlquiler = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fichatecnica)

        // 1. Recibir los datos del juego enviados desde MainActivity
        val titulo = intent.getStringExtra("TITULO") ?: "Call of Duty: Modern Warfare 4"
        val plataforma = intent.getStringExtra("PLATAFORMA") ?: "PS5"
        val tipo = intent.getStringExtra("TIPO") ?: "Alquiler"
        val estado = intent.getStringExtra("ESTADO") ?: "Como nuevo"
        val dueno = intent.getStringExtra("DUENO") ?: "Carlos_PS"
        val valoracion = intent.getStringExtra("VALORACION") ?: "4.9"
        juegoId = intent.getStringExtra("JUEGO_ID")
        duenoId = intent.getStringExtra("DUENO_ID") ?: ""
        val precioRecibido = intent.getDoubleExtra("PRECIO_DIA", 2.50)
        val caratula = intent.getStringExtra("CARATULA") ?: ""
        val descripcion = intent.getStringExtra("DESCRIPCION")
            ?: "Edición física española con caja y disco impecables.\nEnvío protegido."

        // Rellenar la ficha técnica con los datos recibidos
        findViewById<TextView>(R.id.tvSubtituloHeader).text = "$plataforma • $tipo"
        findViewById<TextView>(R.id.tvPlataformaBadge).text = plataforma
        val esPrestamo = tipo.equals("Préstamo", ignoreCase = true) || tipo.equals("Prestamo", ignoreCase = true)
        val esIntercambio = tipo.equals("Intercambio", ignoreCase = true)
        if (esPrestamo || esIntercambio) precioPorDia = 0.0

        // Etiqueta del tipo con los mismos colores que en la pantalla de inicio
        findViewById<TextView>(R.id.tvTipoOperacion).apply {
            text = tipo
            when {
                esPrestamo -> setTextColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_dorado))
                esIntercambio -> setBackgroundResource(R.drawable.etiqueta_naranja)
            }
        }
        findViewById<TextView>(R.id.tvValoracion).text = valoracion
        findViewById<TextView>(R.id.tvTituloJuego).text = titulo
        findViewById<TextView>(R.id.tvEstadoJuego).text = "$estado • Dueño: $dueno"
        findViewById<TextView>(R.id.tvHablarCon).text = "Hablar con $dueno"
        // la tarjeta de descripción solo se ve si el juego tiene descripción
        findViewById<TextView>(R.id.tvDescripcion).apply {
            text = descripcion.trim()
            visibility = if (descripcion.isBlank()) View.GONE else View.VISIBLE
        }

        // Cambiar la carátula y etiqueta derecha según el juego seleccionado
        val imgJuego = findViewById<ImageView>(R.id.imgJuego)
        val tvPrecioDia = findViewById<TextView>(R.id.tvPrecioDia)
        imgJuego.setImageResource(Juego.caratulaRes(caratula))
        // Si el juego tiene foto propia, se pide a Firestore y sustituye a la carátula
        intent.getStringExtra("JUEGO_ID")?.let { id ->
            FirebaseFirestore.getInstance().collection("juegos").document(id).get()
                .addOnSuccessListener { doc ->
                    val foto = doc.getString("foto") ?: ""
                    if (foto.isNotEmpty()) Juego.ponerImagen(imgJuego, foto, caratula)
                    reservadoPor = doc.getString("reservadoPor")
                    disponible = doc.getBoolean("disponible") ?: true
                    if (duenoId.isEmpty()) duenoId = doc.getString("duenoId") ?: ""
                    actualizarBotones()
                }
        }
        when {
            // intercambio y préstamo: solo se paga el seguro si se marca
            esIntercambio -> {
                tvPrecioDia.text = "Cambio"
                tvPrecioDia.setTextColor(ContextCompat.getColor(this, R.color.rula_naranja))
            }
            esPrestamo -> tvPrecioDia.visibility = View.GONE
            else -> {
                precioPorDia = precioRecibido
                tvPrecioDia.text = String.format(Locale("es", "ES"), "%.2f€/día", precioPorDia)
            }
        }

        // 2. Referencias de botones y formulario
        val btnBack = findViewById<ImageButton>(R.id.btnBack)
        val btnRegistrarme = findViewById<TextView>(R.id.btnRegistrarme)
        val btnChatReservar = findViewById<TextView>(R.id.btnChatReservar)
        val btnConfirmarEnvio = findViewById<TextView>(R.id.btnConfirmarEnvio)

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

        // La dirección de entrega empieza con la del perfil del usuario
        etDireccionEntrega.setText(getSharedPreferences(Sesion.PREFS, Context.MODE_PRIVATE).getString("address", ""))
        tvFechaRecogida.text = "Elegir fecha"

        // 4. Configurar el DatePickerDialog para la fecha de recogida
        layoutFechaRecogida.setOnClickListener {
            val calendario = Calendar.getInstance()
            val anio = calendario.get(Calendar.YEAR)
            val mes = calendario.get(Calendar.MONTH)
            val dia = calendario.get(Calendar.DAY_OF_MONTH)

            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                val fechaFormateada = String.format(Locale.getDefault(), "%02d/%02d/%d", dayOfMonth, month + 1, year)
                tvFechaRecogida.text = fechaFormateada
                fechaRecogida = fechaFormateada
            }, anio, mes, dia).apply {
                datePicker.minDate = calendario.timeInMillis
            }.show()
        }

        // 5. Configurar el SeekBar de duración (empieza en día 1 = 2,50 € y suma 2,50 € por día)
        seekBarDuracion.progress = 1
        tvDuracionDias.text = "1 día"

        seekBarDuracion.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (progress < 1) {
                    seekBar?.progress = 1
                    diasAlquiler = 1
                } else {
                    diasAlquiler = progress
                }
                tvDuracionDias.text = if (diasAlquiler == 1) "1 día" else "$diasAlquiler días"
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

        // Calcular precio inicial (Día 1 = 2,50 €)
        actualizarPrecioTotal(tvPrecioTotal)

        // 7. Acciones de los botones
        btnBack.setOnClickListener {
            finish()
        }

        btnRegistrarme.setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // ⋮ junto al dueño: bloquearlo, desbloquearlo o reportarlo
        findViewById<TextView>(R.id.btnOpcionesDueno).setOnClickListener {
            if (!requiereSesion("bloquear o reportar usuarios")) return@setOnClickListener
            OpcionesUsuario.mostrar(this, duenoId, dueno, OrigenReporte(juegoId = juegoId ?: "", juegoTitulo = titulo))
        }

        btnChatReservar.setOnClickListener {
            if (!requiereSesion("chatear con $dueno")) return@setOnClickListener
            if (Bloqueos.estaBloqueado(duenoId)) return@setOnClickListener aviso("Has bloqueado a $dueno. Desbloquéalo para hablarle")
            val uid = Sesion.uid() ?: return@setOnClickListener
            val id = juegoId
            if (id == null || duenoId.isEmpty()) return@setOnClickListener aviso("No se encuentra este juego")
            if (uid == duenoId) {
                // juego propio: este botón sirve para editarlo
                startActivity(Intent(this, PublicarActivity::class.java).putExtra(PublicarActivity.EDITAR_JUEGO_ID, id))
                finish()
                return@setOnClickListener
            }
            // Un chat por juego e interesado, guardado en Firestore
            ChatRepository.abrirChat(
                juegoId = id, juegoTitulo = titulo, juegoConsola = plataforma, juegoTipo = tipo,
                duenoId = duenoId, duenoNombre = dueno,
                interesadoId = uid, interesadoNombre = Sesion.nombreUsuario(this),
                alTerminar = { chatId ->
                    startActivity(Intent(this, ChatActivity::class.java).putExtra(ChatActivity.EXTRA_CHAT_ID, chatId))
                },
                alFallar = { e ->
                    aviso(if (Bloqueos.esRechazo(e)) "No puedes contactar con este usuario" else "No se pudo abrir el chat: ${e.message}")
                }
            )
        }

        btnConfirmarEnvio.setOnClickListener {
            if (!requiereSesion("solicitar el envío")) return@setOnClickListener
            val uid = Sesion.uid() ?: return@setOnClickListener
            val id = juegoId
            if (id == null || duenoId.isEmpty()) return@setOnClickListener aviso("No se encuentra este juego")
            if (uid == duenoId) return@setOnClickListener confirmarBorrar(id, titulo)
            if (Bloqueos.estaBloqueado(duenoId)) return@setOnClickListener aviso("Has bloqueado a $dueno. Desbloquéalo para pedirle juegos")
            if (!disponible) return@setOnClickListener aviso("Este juego ya no está disponible")
            if (reservadoPor != null && reservadoPor != uid) return@setOnClickListener aviso("Otra persona tiene reservado este juego")

            val direccion = etDireccionEntrega.text.toString().trim()
            if (direccion.isEmpty()) {
                etDireccionEntrega.error = "Introduce una dirección de entrega"
                return@setOnClickListener
            }
            val fecha = fechaRecogida ?: return@setOnClickListener aviso("Elige la fecha de recogida")
            val empresa = spinnerEmpresa.selectedItem.toString()
            val modalidad = when {
                esPrestamo -> "prestamo"
                esIntercambio -> "intercambio"
                else -> "alquiler"
            }

            btnConfirmarEnvio.isEnabled = false
            OperacionesRepository.crear(
                juegoId = id, juegoTitulo = titulo, tipo = modalidad,
                duenoId = duenoId, duenoNombre = dueno,
                solicitanteId = uid, solicitanteNombre = Sesion.nombreUsuario(this),
                dias = if (esIntercambio) 0 else diasAlquiler,
                seguro = seguroSeleccionado, precioTotal = calcularTotal(),
                empresaEnvio = empresa, fechaRecogida = fecha, direccionEntrega = direccion
            ).addOnSuccessListener {
                aviso("Solicitud enviada a $dueno. Puedes seguirla en Envíos.")
                startActivity(Intent(this, EnviosActivity::class.java))
                btnConfirmarEnvio.isEnabled = true
            }.addOnFailureListener { e ->
                btnConfirmarEnvio.isEnabled = true
                aviso(if (Bloqueos.esRechazo(e)) "No puedes pedir juegos a este usuario" else "No se pudo enviar la solicitud: ${e.message}")
            }
        }

        // Etiqueta Invitado de la cabecera -> login (igual que en inicio)
        findViewById<TextView>(R.id.tvBadgeInvitado).setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // Icono de ajustes de la cabecera -> Ajustes
        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // Icono de mensajes de la cabecera -> lista de chats
        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }

        // 8. Barra inferior (mismos IDs que MainActivity)
        Navegacion.configurar(this)
    }

    // Al volver del login, ocultar el banner de "Modo Gratis" si ya hay sesión
    override fun onResume() {
        super.onResume()
        val logueado = Sesion.estaLogueado(this)
        findViewById<View>(R.id.bannerModoGratis).visibility = if (logueado) View.GONE else View.VISIBLE

        // Cabecera: "Invitado" o el avatar con la inicial, como en las demás pantallas
        findViewById<TextView>(R.id.tvBadgeInvitado).visibility = if (logueado) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tvUserAvatar).apply {
            visibility = if (logueado) View.VISIBLE else View.GONE
            if (logueado) Sesion.ponerAvatar(this)
        }
        actualizarBotones()
    }

    // Si es invitado, avisa y abre el login. Devuelve true si puede continuar
    private fun requiereSesion(accion: String): Boolean {
        if (Sesion.estaLogueado(this)) return true
        Toast.makeText(this, "Inicia sesión para $accion", Toast.LENGTH_SHORT).show()
        Sesion.abrirLogin(this)
        return false
    }

    // Dueño, reservado por otro o no disponible: se avisa en los botones
    private fun actualizarBotones() {
        val uid = Sesion.uid()
        val btnChat = findViewById<TextView>(R.id.btnChatReservar)
        val btnEnvio = findViewById<TextView>(R.id.btnConfirmarEnvio)
        // el ⋮ solo sale en juegos de otra persona
        findViewById<TextView>(R.id.btnOpcionesDueno).visibility =
            if (uid != null && duenoId.isNotEmpty() && uid != duenoId) View.VISIBLE else View.GONE
        when {
            uid != null && uid == duenoId -> {
                // juego propio: editar y borrar en lugar de chatear y pedirlo
                btnChat.text = "Editar juego"
                btnEnvio.text = "Borrar juego"
                btnEnvio.setTextColor(ContextCompat.getColor(this, R.color.rula_naranja))
                findViewById<TextView>(R.id.tvHablarCon).text = "Es tu juego"
            }
            !disponible -> btnEnvio.text = "No disponible"
            reservadoPor != null && reservadoPor != uid -> btnEnvio.text = "Reservado por otra persona"
        }
    }

    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    // Borra el juego propio de Firestore tras confirmarlo
    private fun confirmarBorrar(id: String, titulo: String) {
        AlertDialog.Builder(this)
            .setTitle("Borrar juego")
            .setMessage("¿Borrar $titulo del catálogo? No se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Borrar") { _, _ ->
                JuegosRepository.retirar(id)
                    .addOnSuccessListener {
                        aviso("Juego borrado")
                        finish()
                    }
                    .addOnFailureListener { e -> aviso("No se pudo borrar: ${e.message}") }
            }
            .show()
    }

    private fun calcularTotal(): Double {
        var total = diasAlquiler * precioPorDia
        if (seguroSeleccionado) total += 1.50
        return total
    }

    private fun actualizarPrecioTotal(tvPrecioTotal: TextView) {
        val total = calcularTotal()

        tvPrecioTotal.text = String.format(Locale.GERMANY, "%.2f €", total)
    }
}