package com.example.rulajuego.ajustes

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.R
import com.example.rulajuego.Sesion
import com.example.rulajuego.seguridad.Bloqueos
import com.example.rulajuego.seguridad.OpcionesUsuario
import com.example.rulajuego.seguridad.Reportes
import com.example.rulajuego.admin.Admin
import com.example.rulajuego.admin.AdminActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.materialswitch.MaterialSwitch

// Pantalla de configuración que gestiona notificaciones, privacidad, bloqueos, reportes y sesión
class AjustesActivity : AppCompatActivity() {
    // Almacena las referencias al interruptor de notificaciones y los botones principales de sesión
    private lateinit var switchNotificaciones: MaterialSwitch
    private lateinit var botonRestaurar: Button
    private lateinit var botonCerrarSesion: Button
    private lateinit var botonCrearCuenta: Button

    // Gestiona la respuesta del usuario al solicitar el permiso de notificaciones del sistema
    private val pedirPermiso =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            // Guarda la preferencia activa y envía un aviso de prueba si el permiso fue concedido
            if (concedido) {
                guardarAvisos(true)
                Toast.makeText(this, R.string.ajustes_toast_permiso_concedido, Toast.LENGTH_SHORT).show()
                Notificaciones.enviarAvisoPrueba(this)

                // Desmarca el interruptor y notifica al usuario si el permiso fue denegado
            } else {
                switchNotificaciones.isChecked = false
                Toast.makeText(this, R.string.ajustes_toast_permiso_denegado, Toast.LENGTH_LONG).show()
            }
        }

    // Inicializa la pantalla de configuración, vincula las vistas y asigna las acciones de cada botón
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Carga el diseño visual de la pantalla de ajustes
        setContentView(R.layout.activity_ajustes)

        // Obtiene las referencias de la barra superior, el interruptor y los botones de acción
        val toolbar = findViewById<MaterialToolbar>(R.id.ajustes_toolbar)
        switchNotificaciones = findViewById(R.id.ajustes_switch_notificaciones)
        botonRestaurar = findViewById(R.id.ajustes_boton_restaurar)
        botonCerrarSesion = findViewById(R.id.ajustes_boton_cerrar_sesion)
        botonCrearCuenta = findViewById(R.id.ajustes_boton_crear_cuenta)

        // Cierra la pantalla de ajustes al pulsar la flecha de navegación superior
        toolbar.setNavigationOnClickListener {
            finish()
        }

        // Inicializa el estado del interruptor de avisos y la visibilidad según la sesión
        configurarNotificaciones()
        actualizarBotonesSesion()

        // Muestra el diálogo de confirmación para restablecer las preferencias locales
        botonRestaurar.setOnClickListener {
            mostrarDialogoRestaurar()
        }

        // Muestra el diálogo de confirmación antes de cerrar la sesión actual
        botonCerrarSesion.setOnClickListener {
            mostrarDialogoCerrarSesion()
        }

        // Abre la pantalla de inicio de sesión y registro cuando el usuario es invitado
        botonCrearCuenta.setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // Abre el diálogo con la lista de usuarios bloqueados para poder desbloquearlos
        findViewById<Button>(R.id.ajustes_boton_bloqueados).setOnClickListener {
            mostrarBloqueados()
        }

        // Abre el diálogo que muestra el estado de los reportes enviados por el usuario
        findViewById<Button>(R.id.ajustes_boton_mis_reportes).setOnClickListener {
            mostrarMisReportes()
        }

        // Abre la pantalla de lectura de los términos de uso y la política de privacidad
        findViewById<Button>(R.id.ajustes_boton_terminos).setOnClickListener {
            com.example.rulajuego.legal.Legal.abrir(this)
        }

        // Inicia el flujo de eliminación de cuenta y actualiza la interfaz al finalizar
        findViewById<Button>(R.id.ajustes_boton_eliminar_cuenta).setOnClickListener {
            com.example.rulajuego.seguridad.EliminarCuenta.pedir(this) { actualizarBotonesSesion() }
        }

        // Abre el panel de administración cuando la cuenta tiene permisos de administrador
        findViewById<Button>(R.id.ajustes_boton_admin).setOnClickListener {
            startActivity(android.content.Intent(this, AdminActivity::class.java))
        }
    }

    // Actualiza la visibilidad de las opciones de sesión cada vez que la pantalla vuelve a primer plano
    override fun onResume() {
        super.onResume()
        actualizarBotonesSesion()
    }

    // Sincroniza el estado inicial del interruptor de notificaciones y escucha sus cambios
    private fun configurarNotificaciones() {
        // Marca el interruptor solo si las notificaciones están activadas y tienen permiso del sistema
        val activadas = PreferenciasApp.notificacionesActivadas(this)
        switchNotificaciones.isChecked = activadas && tienePermiso()

        // Activa o desactiva las notificaciones según el cambio realizado en el interruptor
        switchNotificaciones.setOnCheckedChangeListener { _, activado ->
            if (activado) {
                activarNotificaciones()
            } else {
                guardarAvisos(false)
            }
        }
    }

    // Activa los avisos directamente o solicita el permiso del sistema en Android 13 o superior
    private fun activarNotificaciones() {
        if (tienePermiso()) {
            guardarAvisos(true)
            Notificaciones.enviarAvisoPrueba(this)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Guarda la preferencia de notificaciones en el dispositivo y en el perfil privado de Firestore
    private fun guardarAvisos(activadas: Boolean) {
        PreferenciasApp.guardarNotificaciones(this, activadas)
        val uid = Sesion.uid() ?: return
        FirebaseFirestore.getInstance()
            .collection("usuarios").document(uid)
            .collection("privado").document("perfil")
            .update("notificaciones", activadas)
    }

    // Comprueba si la aplicación dispone del permiso del sistema para mostrar notificaciones
    private fun tienePermiso(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        val estado = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        return estado == PackageManager.PERMISSION_GRANTED
    }

    // Muestra un diálogo de confirmación antes de restablecer las preferencias locales
    private fun mostrarDialogoRestaurar() {
        val dialogo = AlertDialog.Builder(this)
        dialogo.setTitle(R.string.ajustes_dialogo_restaurar_titulo)
        dialogo.setMessage(R.string.ajustes_dialogo_restaurar_mensaje)
        dialogo.setNegativeButton(R.string.ajustes_cancelar, null)
        dialogo.setPositiveButton(R.string.ajustes_restaurar) { _, _ ->
            restaurarDatos()
        }
        dialogo.show()
    }

    // Borra las preferencias almacenadas localmente sin cerrar la sesión y actualiza la interfaz
    private fun restaurarDatos() {
        PreferenciasApp.borrarTodo(this)
        switchNotificaciones.isChecked = false
        actualizarBotonesSesion()
        Toast.makeText(this, R.string.ajustes_toast_restaurado, Toast.LENGTH_SHORT).show()
    }

    // Muestra un diálogo de confirmación antes de cerrar la sesión del usuario
    private fun mostrarDialogoCerrarSesion() {
        val dialogo = AlertDialog.Builder(this)
        dialogo.setTitle(R.string.ajustes_dialogo_sesion_titulo)
        dialogo.setMessage(R.string.ajustes_dialogo_sesion_mensaje)
        dialogo.setNegativeButton(R.string.ajustes_cancelar, null)
        dialogo.setPositiveButton(R.string.ajustes_cerrar_sesion_corto) { _, _ ->
            cerrarSesion()
        }
        dialogo.show()
    }

    // Cierra la sesión activa, cambia la interfaz a modo invitado y muestra una confirmación
    private fun cerrarSesion() {
        Sesion.cerrarSesion(this)
        actualizarBotonesSesion()
        Toast.makeText(this, R.string.ajustes_toast_sesion_cerrada, Toast.LENGTH_SHORT).show()
    }

    // Muestra la lista de usuarios bloqueados permitiendo seleccionar uno para desbloquearlo
    private fun mostrarBloqueados() {
        // Obtiene la lista ordenada de bloqueados y avisa si está vacía
        val bloqueados = Bloqueos.lista()
        if (bloqueados.isEmpty()) {
            Toast.makeText(this, "No has bloqueado a nadie", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Usuarios bloqueados")

            // Muestra los nombres bloqueados y abre una confirmación al pulsar sobre cualquiera
            .setItems(bloqueados.map { it.second }.toTypedArray()) { _, i ->
                val (uid, nombre) = bloqueados[i]
                AlertDialog.Builder(this)
                    .setMessage("¿Desbloquear a $nombre? Volverás a ver sus juegos y podrá escribirte.")
                    .setNegativeButton(R.string.ajustes_cancelar, null)
                    .setPositiveButton("Desbloquear") { _, _ -> OpcionesUsuario.desbloquear(this, uid, nombre) }
                    .show()
            }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    // Consulta una vez los reportes enviados por el usuario y los muestra con su estado actual
    private fun mostrarMisReportes() {
        // Inicia una lectura puntual en Firestore y cierra la suscripción al recibir los datos
        var escucha: com.google.firebase.firestore.ListenerRegistration? = null
        escucha = Reportes.escucharMios { reportes ->
            escucha?.remove()

            // Notifica mediante un mensaje si el usuario no ha enviado ningún reporte
            if (reportes.isEmpty()) {
                Toast.makeText(this, "No has enviado ningún reporte", Toast.LENGTH_SHORT).show()
                return@escucharMios
            }

            // Formatea cada fila con el usuario reportado, el motivo y el estado de revisión
            val lineas = reportes.map { r ->
                "${r.reportadoNombre} · ${Reportes.MOTIVOS[r.motivo] ?: r.motivo}\n${Reportes.textoEstado(r.estado)}"
            }
            AlertDialog.Builder(this)
                .setTitle("Mis reportes")
                .setItems(lineas.toTypedArray(), null)
                .setPositiveButton("Cerrar", null)
                .show()
        }
    }

    // Ajusta la visibilidad de los botones según si el usuario tiene sesión iniciada o es administrador
    private fun actualizarBotonesSesion() {
        // Muestra los botones de bloqueados, reportes y eliminar cuenta solo si hay sesión activa
        val conSesion = if (Sesion.estaLogueado(this)) View.VISIBLE else View.GONE
        findViewById<Button>(R.id.ajustes_boton_bloqueados).visibility = conSesion
        findViewById<Button>(R.id.ajustes_boton_mis_reportes).visibility = conSesion
        findViewById<Button>(R.id.ajustes_boton_eliminar_cuenta).visibility = conSesion

        // Verifica en Firestore si el usuario es administrador para mostrar el acceso al panel
        val botonAdmin = findViewById<Button>(R.id.ajustes_boton_admin)
        botonAdmin.visibility = View.GONE
        if (Sesion.estaLogueado(this)) Admin.comprobar { esAdmin ->
            botonAdmin.visibility = if (esAdmin) View.VISIBLE else View.GONE
        }

        // Alterna entre el botón de cerrar sesión y el de crear cuenta según el estado de acceso
        if (Sesion.estaLogueado(this)) {
            botonCerrarSesion.visibility = View.VISIBLE
            botonCrearCuenta.visibility = View.GONE
        } else {
            botonCerrarSesion.visibility = View.GONE
            botonCrearCuenta.visibility = View.VISIBLE
        }
    }
}