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
import com.example.rulajuego.seguridad.Bloqueos
import com.example.rulajuego.seguridad.OpcionesUsuario
import com.example.rulajuego.seguridad.OrigenReporte
import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.Locale

// Pantalla que muestra los detalles de un juego y permite chatear o solicitar su envío
class FichaTecnicaActivity : AppCompatActivity() {
    // Almacena el precio por día del juego en euros
    private var precioPorDia = 2.50

    // Almacena el identificador único del juego en Firestore
    private var juegoId: String? = null

    // Almacena el identificador del usuario propietario del juego
    private var duenoId = ""

    // Almacena el identificador del usuario que tiene reservado el juego si existe
    private var reservadoPor: String? = null

    // Indica si el juego está disponible para ser solicitado
    private var disponible = true

    // Almacena la fecha seleccionada en el calendario para la recogida
    private var fechaRecogida: String? = null

    // Indica si el usuario ha marcado la casilla de seguro anti-rotura
    private var seguroSeleccionado = false

    // Almacena la duración en días seleccionada para el alquiler o préstamo
    private var diasAlquiler = 1

    // Inicializa la pantalla de ficha técnica y configura sus vistas y eventos
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Carga el diseño visual de la ficha técnica
        setContentView(R.layout.activity_fichatecnica)

        // Recupera los datos del juego enviados desde el catálogo a través del intent
        val titulo = intent.getStringExtra("TITULO") ?: ""
        val plataforma = intent.getStringExtra("PLATAFORMA") ?: ""
        val tipo = intent.getStringExtra("TIPO") ?: ""
        val estado = intent.getStringExtra("ESTADO") ?: ""
        val dueno = intent.getStringExtra("DUENO") ?: ""
        val valoracion = intent.getStringExtra("VALORACION") ?: ""
        juegoId = intent.getStringExtra("JUEGO_ID")
        duenoId = intent.getStringExtra("DUENO_ID") ?: ""

        // Recupera el precio diario, la carátula y la descripción del intent
        val precioRecibido = intent.getDoubleExtra("PRECIO_DIA", 0.0)
        val caratula = intent.getStringExtra("CARATULA") ?: ""
        val descripcion = intent.getStringExtra("DESCRIPCION") ?: ""

        // Asigna los textos de cabecera y plataforma en la interfaz
        findViewById<TextView>(R.id.tvSubtituloHeader).text = "$plataforma • $tipo"
        findViewById<TextView>(R.id.tvPlataformaBadge).text = plataforma

        // Comprueba si la modalidad del juego es préstamo
        val esPrestamo = tipo.equals("Préstamo", ignoreCase = true) || tipo.equals("Prestamo", ignoreCase = true)

        // Comprueba si la modalidad del juego es intercambio
        val esIntercambio = tipo.equals("Intercambio", ignoreCase = true)

        // Establece el precio diario a cero si la operación es préstamo o intercambio
        if (esPrestamo || esIntercambio) precioPorDia = 0.0

        // Aplica el texto y el color correspondiente a la etiqueta del tipo de operación
        findViewById<TextView>(R.id.tvTipoOperacion).apply {
            text = tipo
            when {
                esPrestamo -> setTextColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_dorado))
                esIntercambio -> setBackgroundResource(R.drawable.etiqueta_naranja)
            }
        }

        // Rellena los campos de valoración, título, estado y contacto con el dueño
        findViewById<TextView>(R.id.tvValoracion).text = valoracion
        findViewById<TextView>(R.id.tvTituloJuego).text = titulo
        findViewById<TextView>(R.id.tvEstadoJuego).text = "$estado • Dueño: $dueno"
        findViewById<TextView>(R.id.tvHablarCon).text = "Hablar con $dueno"

        // Muestra la descripción del juego únicamente si contiene texto
        findViewById<TextView>(R.id.tvDescripcion).apply {
            text = descripcion.trim()
            visibility = if (descripcion.isBlank()) View.GONE else View.VISIBLE
        }

        // Obtiene las referencias de la imagen del juego y la etiqueta de precio diario
        val imgJuego = findViewById<ImageView>(R.id.imgJuego)
        val tvPrecioDia = findViewById<TextView>(R.id.tvPrecioDia)

        // Carga inicialmente la imagen de carátula local por defecto
        imgJuego.setImageResource(Juego.caratulaRes(caratula))

        // Consulta en Firestore la foto real, el estado de reserva y el dueño del juego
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

        // Configura el texto y visibilidad del precio según la modalidad de operación
        when {
            // Muestra la palabra Cambio en naranja si es un intercambio
            esIntercambio -> {
                tvPrecioDia.text = "Cambio"
                tvPrecioDia.setTextColor(ContextCompat.getColor(this, R.color.rula_naranja))
            }

            // Oculta el indicador de precio si es un préstamo gratuito
            esPrestamo -> tvPrecioDia.visibility = View.GONE

            // Formatea y muestra el precio por día en euros si es un alquiler
            else -> {
                precioPorDia = precioRecibido
                tvPrecioDia.text = String.format(Locale("es", "ES"), "%.2f€/día", precioPorDia)
            }
        }

        // Obtiene las referencias de los botones de acción y campos del formulario de envío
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

        // Define el listado de empresas de mensajería disponibles
        val empresas = arrayOf("Correos Express", "SEUR", "MRW", "GLS", "InPost")

        // Crea el adaptador personalizado para estilizar las opciones del selector de empresa
        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, empresas) {
            // Estiliza el texto de la opción seleccionada en el selector cerrado
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getView(position, convertView, parent) as TextView
                tv.setTextColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_fondo_claro))
                tv.textSize = 13f
                return tv
            }

            // Estiliza cada fila de la lista desplegable abierta
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getDropDownView(position, convertView, parent) as TextView
                tv.setBackgroundColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_superficie_oscuro))
                tv.setTextColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_fondo_claro))
                tv.setPadding(24, 20, 24, 20)
                return tv
            }
        }

        // Asigna el adaptador al selector de empresas de envío
        spinnerEmpresa.adapter = adapter

        // Rellena por defecto el campo de dirección con la guardada en las preferencias del usuario
        etDireccionEntrega.setText(getSharedPreferences(Sesion.PREFS, Context.MODE_PRIVATE).getString("address", ""))

        // Establece el texto inicial del selector de fecha
        tvFechaRecogida.text = "Elegir fecha"

        // Abre el diálogo de calendario para elegir la fecha de recogida a partir de hoy
        layoutFechaRecogida.setOnClickListener {
            // Obtiene la fecha actual del sistema como punto de partida
            val calendario = Calendar.getInstance()
            val anio = calendario.get(Calendar.YEAR)
            val mes = calendario.get(Calendar.MONTH)
            val dia = calendario.get(Calendar.DAY_OF_MONTH)

            // Muestra el selector de fecha y formatea el día elegido
            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                // Formatea la fecha seleccionada en formato día, mes y año
                val fechaFormateada = String.format(Locale.getDefault(), "%02d/%02d/%d", dayOfMonth, month + 1, year)

                // Muestra y guarda la fecha elegida por el usuario
                tvFechaRecogida.text = fechaFormateada
                fechaRecogida = fechaFormateada
            }, anio, mes, dia).apply {
                // Impide seleccionar fechas anteriores al día actual
                datePicker.minDate = calendario.timeInMillis
            }.show()
        }

        // Inicializa la barra deslizante de duración en un día
        seekBarDuracion.progress = 1
        tvDuracionDias.text = "1 día"

        // Actualiza los días seleccionados y el precio total al deslizar la barra de duración
        seekBarDuracion.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            // Ajusta el valor mínimo a un día y recalcula el importe total
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                // Fuerza un mínimo de un día si el deslizador llega a cero
                if (progress < 1) {
                    seekBar?.progress = 1
                    diasAlquiler = 1
                } else {
                    diasAlquiler = progress
                }

                // Actualiza la etiqueta de duración y recalcula el precio total
                tvDuracionDias.text = if (diasAlquiler == 1) "1 día" else "$diasAlquiler días"
                actualizarPrecioTotal(tvPrecioTotal)
            }

            // Métodos vacíos requeridos por la interfaz del deslizador
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Actualiza el estado del seguro anti-rotura y recalcula el precio total al marcar la casilla
        cbSeguroAntiRotura.setOnCheckedChangeListener { _, isChecked ->
            seguroSeleccionado = isChecked

            // Recalcula el importe total tras cambiar el estado del seguro
            actualizarPrecioTotal(tvPrecioTotal)
        }

        // Calcula y muestra el importe total inicial al cargar la pantalla
        actualizarPrecioTotal(tvPrecioTotal)

        // Cierra la pantalla actual al pulsar la flecha de retroceso
        btnBack.setOnClickListener {
            finish()
        }

        // Abre la pantalla de inicio de sesión al pulsar el botón Registrarme
        btnRegistrarme.setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // Abre el menú de opciones para bloquear o reportar al propietario del juego
        findViewById<TextView>(R.id.btnOpcionesDueno).setOnClickListener {
            if (!requiereSesion("bloquear o reportar usuarios")) return@setOnClickListener
            OpcionesUsuario.mostrar(this, duenoId, dueno, OrigenReporte(juegoId = juegoId ?: "", juegoTitulo = titulo))
        }

        // Abre la pantalla de edición si el juego es propio o inicia un chat con el propietario
        btnChatReservar.setOnClickListener {
            // Comprueba que el usuario tenga sesión iniciada antes de chatear
            if (!requiereSesion("chatear con $dueno")) return@setOnClickListener

            // Impide abrir el chat si el usuario actual ha bloqueado al dueño
            if (Bloqueos.estaBloqueado(duenoId)) return@setOnClickListener aviso("Has bloqueado a $dueno. Desbloquéalo para hablarle")

            // Obtiene los identificadores del usuario y del juego verificando que sean válidos
            val uid = Sesion.uid() ?: return@setOnClickListener
            val id = juegoId
            if (id == null || duenoId.isEmpty()) return@setOnClickListener aviso("No se encuentra este juego")

            // Abre la pantalla de publicación en modo edición si el usuario es el dueño del juego
            if (uid == duenoId) {
                startActivity(Intent(this, PublicarActivity::class.java).putExtra(PublicarActivity.EDITAR_JUEGO_ID, id))
                finish()
                return@setOnClickListener
            }

            // Crea o recupera la conversación en Firestore entre el interesado y el dueño
            ChatRepository.abrirChat(
                juegoId = id, juegoTitulo = titulo, juegoConsola = plataforma, juegoTipo = tipo,
                duenoId = duenoId, duenoNombre = dueno,
                interesadoId = uid, interesadoNombre = Sesion.nombreUsuario(this),

                // Abre la pantalla de chat cuando la conversación está lista
                alTerminar = { chatId ->
                    startActivity(Intent(this, ChatActivity::class.java).putExtra(ChatActivity.EXTRA_CHAT_ID, chatId))
                },

                // Muestra un aviso si ocurre un error o si existe un bloqueo entre usuarios
                alFallar = { e ->
                    aviso(if (Bloqueos.esRechazo(e)) "No puedes contactar con este usuario" else "No se pudo abrir el chat: ${e.message}")
                }
            )
        }

        // Valida los datos del formulario y registra la solicitud de envío o borra el juego propio
        btnConfirmarEnvio.setOnClickListener {
            // Verifica que el usuario haya iniciado sesión
            if (!requiereSesion("solicitar el envío")) return@setOnClickListener
            val uid = Sesion.uid() ?: return@setOnClickListener
            val id = juegoId
            if (id == null || duenoId.isEmpty()) return@setOnClickListener aviso("No se encuentra este juego")

            // Solicita confirmación para eliminar el juego si pertenece al usuario actual
            if (uid == duenoId) return@setOnClickListener confirmarBorrar(id, titulo)

            // Verifica que no haya bloqueos y que el juego siga disponible sin reservas activas
            if (Bloqueos.estaBloqueado(duenoId)) return@setOnClickListener aviso("Has bloqueado a $dueno. Desbloquéalo para pedirle juegos")
            if (!disponible) return@setOnClickListener aviso("Este juego ya no está disponible")
            if (reservadoPor != null && reservadoPor != uid) return@setOnClickListener aviso("Otra persona tiene reservado este juego")

            // Comprueba que el campo de dirección de entrega no esté vacío
            val direccion = etDireccionEntrega.text.toString().trim()
            if (direccion.isEmpty()) {
                etDireccionEntrega.error = "Introduce una dirección de entrega"
                return@setOnClickListener
            }

            // Comprueba que se haya seleccionado una fecha de recogida
            val fecha = fechaRecogida ?: return@setOnClickListener aviso("Elige la fecha de recogida")

            // Obtiene la empresa seleccionada y traduce la modalidad al formato de base de datos
            val empresa = spinnerEmpresa.selectedItem.toString()
            val modalidad = when {
                esPrestamo -> "prestamo"
                esIntercambio -> "intercambio"
                else -> "alquiler"
            }

            // Desactiva temporalmente el botón para evitar envíos duplicados
            btnConfirmarEnvio.isEnabled = false

            // Registra la nueva operación de envío en Firestore
            OperacionesRepository.crear(
                juegoId = id, juegoTitulo = titulo, tipo = modalidad,
                duenoId = duenoId, duenoNombre = dueno,
                solicitanteId = uid, solicitanteNombre = Sesion.nombreUsuario(this),
                dias = if (esIntercambio) 0 else diasAlquiler,
                seguro = seguroSeleccionado, precioTotal = calcularTotal(),
                empresaEnvio = empresa, fechaRecogida = fecha, direccionEntrega = direccion

                // Notifica el éxito de la solicitud, abre la pantalla de envíos y reactiva el botón
            ).addOnSuccessListener {
                aviso("Solicitud enviada a $dueno. Puedes seguirla en Envíos.")
                startActivity(Intent(this, EnviosActivity::class.java))
                btnConfirmarEnvio.isEnabled = true

                // Reactiva el botón y muestra el motivo del error si falla el envío
            }.addOnFailureListener { e ->
                btnConfirmarEnvio.isEnabled = true
                aviso(if (Bloqueos.esRechazo(e)) "No puedes pedir juegos a este usuario" else "No se pudo enviar la solicitud: ${e.message}")
            }
        }

        // Abre el inicio de sesión al pulsar la insignia de Invitado en la cabecera
        findViewById<TextView>(R.id.tvBadgeInvitado).setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // Abre la pantalla de ajustes al pulsar el icono de engranaje superior
        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        // Abre la lista de chats al pulsar el icono de mensajes superior
        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }

        // Configura la barra de navegación inferior
        Navegacion.configurar(this)
    }

    // Actualiza la visibilidad de los elementos de sesión cada vez que la pantalla vuelve a primer plano
    override fun onResume() {
        super.onResume()
        val logueado = Sesion.estaLogueado(this)

        // Muestra el banner de modo gratuito solo cuando no hay sesión iniciada
        findViewById<View>(R.id.bannerModoGratis).visibility = if (logueado) View.GONE else View.VISIBLE

        // Alterna entre la insignia de Invitado y el avatar del usuario según el estado de sesión
        findViewById<TextView>(R.id.tvBadgeInvitado).visibility = if (logueado) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tvUserAvatar).apply {
            visibility = if (logueado) View.VISIBLE else View.GONE
            if (logueado) Sesion.ponerAvatar(this)
        }

        // Actualiza los textos y estados de los botones principales
        actualizarBotones()
    }

    // Comprueba si el usuario tiene sesión iniciada o lo redirige al login con un aviso
    private fun requiereSesion(accion: String): Boolean {
        if (Sesion.estaLogueado(this)) return true
        Toast.makeText(this, "Inicia sesión para $accion", Toast.LENGTH_SHORT).show()
        Sesion.abrirLogin(this)
        return false
    }

    // Adapta los textos y visibilidad de los botones según la propiedad y disponibilidad del juego
    private fun actualizarBotones() {
        val uid = Sesion.uid()
        val btnChat = findViewById<TextView>(R.id.btnChatReservar)
        val btnEnvio = findViewById<TextView>(R.id.btnConfirmarEnvio)

        // Muestra el menú de opciones del dueño solo si hay sesión y el juego es de otro usuario
        findViewById<TextView>(R.id.btnOpcionesDueno).visibility =
            if (uid != null && duenoId.isNotEmpty() && uid != duenoId) View.VISIBLE else View.GONE
        when {
            // Cambia las acciones a editar y borrar si el juego pertenece al usuario actual
            uid != null && uid == duenoId -> {
                btnChat.text = "Editar juego"
                btnEnvio.text = "Borrar juego"
                btnEnvio.setTextColor(ContextCompat.getColor(this, R.color.rula_naranja))
                findViewById<TextView>(R.id.tvHablarCon).text = "Es tu juego"
            }

            // Indica en el botón que el juego no está disponible
            !disponible -> btnEnvio.text = "No disponible"

            // Indica en el botón que el juego ya está reservado por otro usuario
            reservadoPor != null && reservadoPor != uid -> btnEnvio.text = "Reservado por otra persona"
        }
    }

    // Muestra un mensaje flotante breve en pantalla
    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    // Muestra un diálogo de confirmación y elimina el juego de firestore si el dueño acepta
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

    // Calcula el importe total multiplicando los días por el precio diario y sumando el seguro
    private fun calcularTotal(): Double {
        var total = diasAlquiler * precioPorDia
        if (seguroSeleccionado) total += 1.50
        return total
    }

    // Formatea y muestra el importe total con coma decimal en la interfaz
    private fun actualizarPrecioTotal(tvPrecioTotal: TextView) {
        val total = calcularTotal()

        tvPrecioTotal.text = String.format(Locale.GERMANY, "%.2f €", total)
    }
}