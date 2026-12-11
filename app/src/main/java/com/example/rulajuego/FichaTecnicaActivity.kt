// ==========================================================================
// ARCHIVO: FichaTecnicaActivity.kt
// QUÉ ES: la FICHA de un juego ("Detalle y Envío"). Se abre al tocar un juego del catálogo.
// QUÉ HACE:
//   - muestra los datos del juego (foto, título, consola, estado, dueño, precio...)
//   - botón "Chat / Reservar" para hablar con el dueño
//   - botón ⋮ para bloquear o reportar al dueño
//   - formulario de envío por paquetería (empresa, fecha, dirección, días, seguro)
//   - si el juego es TUYO, los botones cambian a "Editar juego" y "Borrar juego"
// SU DISEÑO ESTÁ EN: res/layout/activity_fichatecnica.xml
// ==========================================================================
package com.example.rulajuego

// IMPORTS: herramientas de Android (calendario, desplegables, barra de días, casillas...),
// de Firebase y nuestras clases (chat, envíos, bloqueos, reportes...).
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

// Esta clase es una pantalla (hereda de AppCompatActivity).
class FichaTecnicaActivity : AppCompatActivity() {
    // VARIABLES DE LA PANTALLA:
    // precioPorDia = euros por día. En préstamo e intercambio se pone a 0 (solo se paga el seguro).
    private var precioPorDia = 2.50

    // juegoId = el identificador del juego en Firestore ("String?" = puede ser null).
    private var juegoId: String? = null

    // duenoId = el uid del dueño del juego.
    private var duenoId = ""

    // reservadoPor = uid de quien lo tiene reservado (null si nadie).
    private var reservadoPor: String? = null

    // disponible = si el juego se puede pedir (false si ya está prestado/alquilado).
    private var disponible = true

    // fechaRecogida = la fecha elegida en el calendario (null hasta que se elige).
    private var fechaRecogida: String? = null

    // seguroSeleccionado = si se ha marcado el seguro anti-rotura.
    private var seguroSeleccionado = false

    // diasAlquiler = cuántos días se pide el juego (mínimo 1).
    private var diasAlquiler = 1

    // onCreate = se ejecuta una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conectamos con el diseño activity_fichatecnica.xml.
        setContentView(R.layout.activity_fichatecnica)

        // BLOQUE 1: RECIBIR LOS DATOS DEL JUEGO.
        // La lista del catálogo (catalogo/ListaJuegos.kt -> abrirFicha) nos manda los datos
        // pegados a la orden de abrir esta pantalla: son los "extras" del intent.
        // getStringExtra("CLAVE") los lee; "?: """ pone texto vacío si faltara alguno.
        val titulo = intent.getStringExtra("TITULO") ?: ""
        val plataforma = intent.getStringExtra("PLATAFORMA") ?: ""
        val tipo = intent.getStringExtra("TIPO") ?: ""
        val estado = intent.getStringExtra("ESTADO") ?: ""
        val dueno = intent.getStringExtra("DUENO") ?: ""
        val valoracion = intent.getStringExtra("VALORACION") ?: ""
        juegoId = intent.getStringExtra("JUEGO_ID")
        duenoId = intent.getStringExtra("DUENO_ID") ?: ""

        // El precio llega como número decimal (Double); si faltara, 0.
        val precioRecibido = intent.getDoubleExtra("PRECIO_DIA", 0.0)
        val caratula = intent.getStringExtra("CARATULA") ?: ""
        val descripcion = intent.getStringExtra("DESCRIPCION") ?: ""

        // BLOQUE 2: RELLENAR LA FICHA CON ESOS DATOS.
        // "$variable" dentro de un texto mete su valor. Ejemplo: "PS5 • Alquiler".
        findViewById<TextView>(R.id.tvSubtituloHeader).text = "$plataforma • $tipo"
        findViewById<TextView>(R.id.tvPlataformaBadge).text = plataforma

        // ¿Es préstamo? (con o sin tilde, sin importar mayúsculas). "||" significa "o".
        val esPrestamo = tipo.equals("Préstamo", ignoreCase = true) || tipo.equals("Prestamo", ignoreCase = true)

        // ¿Es intercambio?
        val esIntercambio = tipo.equals("Intercambio", ignoreCase = true)

        // Préstamo e intercambio no cobran por día.
        if (esPrestamo || esIntercambio) precioPorDia = 0.0

        // Etiqueta del tipo, con los mismos colores que en el catálogo:
        // préstamo -> letra dorada; intercambio -> fondo naranja; alquiler -> se queda turquesa.
        findViewById<TextView>(R.id.tvTipoOperacion).apply {
            text = tipo
            when {
                esPrestamo -> setTextColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_dorado))
                esIntercambio -> setBackgroundResource(R.drawable.etiqueta_naranja)
            }
        }

        // Valoración, título, estado + dueño y "Hablar con ...".
        findViewById<TextView>(R.id.tvValoracion).text = valoracion
        findViewById<TextView>(R.id.tvTituloJuego).text = titulo
        findViewById<TextView>(R.id.tvEstadoJuego).text = "$estado • Dueño: $dueno"
        findViewById<TextView>(R.id.tvHablarCon).text = "Hablar con $dueno"

        // La tarjeta de descripción solo se ve si el juego tiene descripción.
        // isBlank() = está vacía o solo tiene espacios.
        findViewById<TextView>(R.id.tvDescripcion).apply {
            text = descripcion.trim()
            visibility = if (descripcion.isBlank()) View.GONE else View.VISIBLE
        }

        // BLOQUE 3: LA IMAGEN Y LOS DATOS QUE CAMBIAN.
        val imgJuego = findViewById<ImageView>(R.id.imgJuego)
        val tvPrecioDia = findViewById<TextView>(R.id.tvPrecioDia)

        // Primero ponemos la carátula de ejemplo o, si no tiene, el logo de la app.
        imgJuego.setImageResource(Juego.caratulaRes(caratula))

        // Si tenemos el id del juego, leemos su documento en Firestore UNA vez para saber:
        // - si tiene foto propia (y la ponemos en vez de la carátula)
        // - quién lo tiene reservado y si está disponible
        // - quién es el dueño (por si no nos llegó)
        // y después actualizamos los botones.
        // "?.let { id -> ... }" = solo si no es null, y dentro lo llamamos "id".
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

        // Texto del precio según el tipo:
        when {
            // Intercambio: pone "Cambio" en naranja.
            esIntercambio -> {
                tvPrecioDia.text = "Cambio"
                tvPrecioDia.setTextColor(ContextCompat.getColor(this, R.color.rula_naranja))
            }

            // Préstamo: es gratis, se oculta el precio.
            esPrestamo -> tvPrecioDia.visibility = View.GONE

            // Alquiler: el precio real con formato español, por ejemplo "2,50€/día".
            // "%.2f" = número con 2 decimales.
            else -> {
                precioPorDia = precioRecibido
                tvPrecioDia.text = String.format(Locale("es", "ES"), "%.2f€/día", precioPorDia)
            }
        }

        // BLOQUE 4: BUSCAMOS LOS BOTONES Y LOS CAMPOS DEL FORMULARIO DE ENVÍO.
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

        // BLOQUE 5: DESPLEGABLE (Spinner) DE EMPRESAS DE ENVÍO.
        val empresas = arrayOf("Correos Express", "SEUR", "MRW", "GLS", "InPost")

        // El adaptador dice cómo se pinta cada opción. Lo personalizamos para que
        // el texto se vea claro sobre el fondo oscuro de la app.
        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, empresas) {
            // getView = la opción elegida, la que se ve con el desplegable cerrado: texto claro y tamaño 13.
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getView(position, convertView, parent) as TextView
                tv.setTextColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_fondo_claro))
                tv.textSize = 13f
                return tv
            }

            // getDropDownView = cada fila de la lista abierta: fondo oscuro, texto claro y márgenes.
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getDropDownView(position, convertView, parent) as TextView
                tv.setBackgroundColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_superficie_oscuro))
                tv.setTextColor(ContextCompat.getColor(this@FichaTecnicaActivity, R.color.rula_fondo_claro))
                tv.setPadding(24, 20, 24, 20)
                return tv
            }
        }

        // Le damos el adaptador al desplegable.
        spinnerEmpresa.adapter = adapter

        // La dirección de entrega empieza rellena con la del perfil (guardada en el móvil al iniciar sesión).
        etDireccionEntrega.setText(getSharedPreferences(Sesion.PREFS, Context.MODE_PRIVATE).getString("address", ""))

        // Texto inicial de la fecha.
        tvFechaRecogida.text = "Elegir fecha"

        // BLOQUE 6: CALENDARIO PARA LA FECHA DE RECOGIDA.
        layoutFechaRecogida.setOnClickListener {
            // Cogemos la fecha de hoy (año, mes y día) para que el calendario empiece en hoy.
            val calendario = Calendar.getInstance()
            val anio = calendario.get(Calendar.YEAR)
            val mes = calendario.get(Calendar.MONTH)
            val dia = calendario.get(Calendar.DAY_OF_MONTH)

            // Abrimos el calendario. Cuando el usuario elige un día:
            DatePickerDialog(this, { _, year, month, dayOfMonth ->
                // lo formateamos como dd/MM/aaaa ("%02d" = número con 2 cifras, por ejemplo 05).
                // "month + 1" porque Android cuenta los meses desde 0 (enero = 0).
                val fechaFormateada = String.format(Locale.getDefault(), "%02d/%02d/%d", dayOfMonth, month + 1, year)

                // Lo mostramos y lo guardamos.
                tvFechaRecogida.text = fechaFormateada
                fechaRecogida = fechaFormateada
            }, anio, mes, dia).apply {
                // minDate = no se pueden elegir días anteriores a hoy.
                datePicker.minDate = calendario.timeInMillis
            }.show()
        }

        // BLOQUE 7: BARRA DE DURACIÓN (SeekBar). Empieza en 1 día.
        seekBarDuracion.progress = 1
        tvDuracionDias.text = "1 día"

        // Escuchamos cuando el usuario mueve la barra.
        seekBarDuracion.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            // Se llama cada vez que cambia el valor ("progress" = el número de días).
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                // Si llega a 0, la devolvemos a 1 (mínimo un día).
                if (progress < 1) {
                    seekBar?.progress = 1
                    diasAlquiler = 1
                } else {
                    diasAlquiler = progress
                }

                // Texto "1 día" o "N días" y recalculamos el total.
                tvDuracionDias.text = if (diasAlquiler == 1) "1 día" else "$diasAlquiler días"
                actualizarPrecioTotal(tvPrecioTotal)
            }

            // Estas dos funciones son obligatorias pero no las necesitamos (vacías).
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // BLOQUE 8: CASILLA DEL SEGURO (+1,50 €). Al marcarla o desmarcarla, recalculamos el total.
        cbSeguroAntiRotura.setOnCheckedChangeListener { _, isChecked ->
            seguroSeleccionado = isChecked

            // Calculamos el total al abrir la pantalla.
            actualizarPrecioTotal(tvPrecioTotal)
        }

        actualizarPrecioTotal(tvPrecioTotal)

        // BLOQUE 9: ACCIONES DE LOS BOTONES.
        // Flecha de volver: cierra la ficha.
        btnBack.setOnClickListener {
            finish()
        }

        // "Registrarme" (banner Modo Gratis): abre el login.
        btnRegistrarme.setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // Botón ⋮ junto al dueño: bloquear, desbloquear o reportar (ver seguridad/OpcionesUsuario.kt).
        // Hace falta sesión. Le pasamos el juego como "origen" del reporte.
        findViewById<TextView>(R.id.btnOpcionesDueno).setOnClickListener {
            if (!requiereSesion("bloquear o reportar usuarios")) return@setOnClickListener
            OpcionesUsuario.mostrar(this, duenoId, dueno, OrigenReporte(juegoId = juegoId ?: "", juegoTitulo = titulo))
        }

        // Botón "Chat / Reservar":
        btnChatReservar.setOnClickListener {
            // 1) Si es invitado, le mandamos al login y paramos.
            if (!requiereSesion("chatear con $dueno")) return@setOnClickListener

            // 2) Si tú has bloqueado al dueño, no puedes hablarle.
            if (Bloqueos.estaBloqueado(duenoId)) return@setOnClickListener aviso("Has bloqueado a $dueno. Desbloquéalo para hablarle")

            // 3) Mi uid y el id del juego; si falta algo, avisamos.
            val uid = Sesion.uid() ?: return@setOnClickListener
            val id = juegoId
            if (id == null || duenoId.isEmpty()) return@setOnClickListener aviso("No se encuentra este juego")

            // 4) Si el juego es MÍO, este botón sirve para EDITARLO: abre Publicar en modo edición.
            if (uid == duenoId) {
                startActivity(Intent(this, PublicarActivity::class.java).putExtra(PublicarActivity.EDITAR_JUEGO_ID, id))
                finish()
                return@setOnClickListener
            }

            // 5) Si no es mío: creamos (o reutilizamos) el chat con el dueño y lo abrimos.
            // Se guardan los datos del juego y de las dos personas.
            ChatRepository.abrirChat(
                juegoId = id, juegoTitulo = titulo, juegoConsola = plataforma, juegoTipo = tipo,
                duenoId = duenoId, duenoNombre = dueno,
                interesadoId = uid, interesadoNombre = Sesion.nombreUsuario(this),

                // Cuando el chat está listo, abrimos la pantalla del chat con su id.
                alTerminar = { chatId ->
                    startActivity(Intent(this, ChatActivity::class.java).putExtra(ChatActivity.EXTRA_CHAT_ID, chatId))
                },

                // Si falla: si es porque el dueño te ha bloqueado (lo rechazan las reglas), lo decimos claro.
                alFallar = { e ->
                    aviso(if (Bloqueos.esRechazo(e)) "No puedes contactar con este usuario" else "No se pudo abrir el chat: ${e.message}")
                }
            )
        }

        // Botón "Solicitar envío":
        btnConfirmarEnvio.setOnClickListener {
            // 1) Hace falta sesión.
            if (!requiereSesion("solicitar el envío")) return@setOnClickListener
            val uid = Sesion.uid() ?: return@setOnClickListener
            val id = juegoId
            if (id == null || duenoId.isEmpty()) return@setOnClickListener aviso("No se encuentra este juego")

            // 2) Si el juego es MÍO, este botón sirve para BORRARLO (con confirmación).
            if (uid == duenoId) return@setOnClickListener confirmarBorrar(id, titulo)

            // 3) Comprobaciones: no lo he bloqueado, está disponible y no lo ha reservado otra persona.
            if (Bloqueos.estaBloqueado(duenoId)) return@setOnClickListener aviso("Has bloqueado a $dueno. Desbloquéalo para pedirle juegos")
            if (!disponible) return@setOnClickListener aviso("Este juego ya no está disponible")
            if (reservadoPor != null && reservadoPor != uid) return@setOnClickListener aviso("Otra persona tiene reservado este juego")

            // 4) La dirección es obligatoria.
            val direccion = etDireccionEntrega.text.toString().trim()
            if (direccion.isEmpty()) {
                etDireccionEntrega.error = "Introduce una dirección de entrega"
                return@setOnClickListener
            }

            // 5) La fecha es obligatoria.
            val fecha = fechaRecogida ?: return@setOnClickListener aviso("Elige la fecha de recogida")

            // 6) La empresa elegida y la modalidad con el nombre que se guarda en la base de datos.
            val empresa = spinnerEmpresa.selectedItem.toString()
            val modalidad = when {
                esPrestamo -> "prestamo"
                esIntercambio -> "intercambio"
                else -> "alquiler"
            }

            // 7) Desactivamos el botón para no enviar dos veces...
            btnConfirmarEnvio.isEnabled = false

            // ...y guardamos la solicitud en Firestore (colección "operaciones", estado "pendiente").
            // En intercambio los días son 0 (no se devuelve).
            OperacionesRepository.crear(
                juegoId = id, juegoTitulo = titulo, tipo = modalidad,
                duenoId = duenoId, duenoNombre = dueno,
                solicitanteId = uid, solicitanteNombre = Sesion.nombreUsuario(this),
                dias = if (esIntercambio) 0 else diasAlquiler,
                seguro = seguroSeleccionado, precioTotal = calcularTotal(),
                empresaEnvio = empresa, fechaRecogida = fecha, direccionEntrega = direccion

            // Si va bien: avisamos, abrimos la pantalla Envíos y reactivamos el botón.
            ).addOnSuccessListener {
                aviso("Solicitud enviada a $dueno. Puedes seguirla en Envíos.")
                startActivity(Intent(this, EnviosActivity::class.java))
                btnConfirmarEnvio.isEnabled = true

            // Si falla: reactivamos el botón y explicamos el error (por ejemplo, si el dueño te ha bloqueado).
            }.addOnFailureListener { e ->
                btnConfirmarEnvio.isEnabled = true
                aviso(if (Bloqueos.esRechazo(e)) "No puedes pedir juegos a este usuario" else "No se pudo enviar la solicitud: ${e.message}")
            }
        }

        // CABECERA: "Invitado" -> login; engranaje -> Ajustes; mensajes -> lista de chats.
        findViewById<TextView>(R.id.tvBadgeInvitado).setOnClickListener {
            Sesion.abrirLogin(this)
        }

        findViewById<ImageButton>(R.id.btnTopSettings).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }

        findViewById<ImageButton>(R.id.btnTopChat).setOnClickListener {
            startActivity(Intent(this, ChatsListActivity::class.java))
        }

        // BARRA INFERIOR (Navegacion.kt).
        Navegacion.configurar(this)
    }

    // onResume = cada vez que la pantalla vuelve a verse (por ejemplo, al volver del login).
    override fun onResume() {
        super.onResume()
        val logueado = Sesion.estaLogueado(this)

        // El banner "Modo Gratis" solo se ve si NO hay sesión.
        findViewById<View>(R.id.bannerModoGratis).visibility = if (logueado) View.GONE else View.VISIBLE

        // "Invitado" o avatar, como en el resto de pantallas.
        findViewById<TextView>(R.id.tvBadgeInvitado).visibility = if (logueado) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.tvUserAvatar).apply {
            visibility = if (logueado) View.VISIBLE else View.GONE
            if (logueado) Sesion.ponerAvatar(this)
        }

        // Y repasamos los textos de los botones.
        actualizarBotones()
    }

    // Si hay sesión devuelve true (puede seguir).
    // Si es invitado: avisa "Inicia sesión para ...", abre el login y devuelve false.
    private fun requiereSesion(accion: String): Boolean {
        if (Sesion.estaLogueado(this)) return true
        Toast.makeText(this, "Inicia sesión para $accion", Toast.LENGTH_SHORT).show()
        Sesion.abrirLogin(this)
        return false
    }

    // Cambia los botones según el caso:
    private fun actualizarBotones() {
        val uid = Sesion.uid()
        val btnChat = findViewById<TextView>(R.id.btnChatReservar)
        val btnEnvio = findViewById<TextView>(R.id.btnConfirmarEnvio)

        // El ⋮ solo se ve si hay sesión y el juego es de OTRA persona.
        findViewById<TextView>(R.id.btnOpcionesDueno).visibility =
            if (uid != null && duenoId.isNotEmpty() && uid != duenoId) View.VISIBLE else View.GONE
        when {
            // Juego MÍO: "Editar juego", "Borrar juego" en naranja y "Es tu juego".
            uid != null && uid == duenoId -> {
                btnChat.text = "Editar juego"
                btnEnvio.text = "Borrar juego"
                btnEnvio.setTextColor(ContextCompat.getColor(this, R.color.rula_naranja))
                findViewById<TextView>(R.id.tvHablarCon).text = "Es tu juego"
            }

            // No disponible: lo decimos en el botón.
            !disponible -> btnEnvio.text = "No disponible"

            // Reservado por otra persona: también.
            reservadoPor != null && reservadoPor != uid -> btnEnvio.text = "Reservado por otra persona"
        }
    }

    // Muestra un mensaje corto flotante (Toast).
    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    // Pregunta antes de borrar un juego propio. Si confirma, lo borra de Firestore,
    // avisa y cierra la ficha.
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

    // Calcula el precio total: días x precio por día, más 1,50 € si hay seguro.
    // En préstamo e intercambio el precio por día es 0, así que solo cuenta el seguro.
    private fun calcularTotal(): Double {
        var total = diasAlquiler * precioPorDia
        if (seguroSeleccionado) total += 1.50
        return total
    }

    // Escribe el total con formato europeo (coma decimal), por ejemplo "3,50 €".
    // Locale.GERMANY se usa solo para que el decimal salga con coma.
    private fun actualizarPrecioTotal(tvPrecioTotal: TextView) {
        val total = calcularTotal()

        tvPrecioTotal.text = String.format(Locale.GERMANY, "%.2f €", total)
    }
}
