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

class AjustesActivity : AppCompatActivity() {

    private lateinit var switchNotificaciones: MaterialSwitch
    private lateinit var botonRestaurar: Button
    private lateinit var botonCerrarSesion: Button
    private lateinit var botonCrearCuenta: Button

    private val pedirPermiso =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (concedido) {
                guardarAvisos(true)
                Toast.makeText(this, R.string.ajustes_toast_permiso_concedido, Toast.LENGTH_SHORT).show()
                Notificaciones.enviarAvisoPrueba(this)
            } else {
                switchNotificaciones.isChecked = false
                Toast.makeText(this, R.string.ajustes_toast_permiso_denegado, Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajustes)

        val toolbar = findViewById<MaterialToolbar>(R.id.ajustes_toolbar)
        switchNotificaciones = findViewById(R.id.ajustes_switch_notificaciones)
        botonRestaurar = findViewById(R.id.ajustes_boton_restaurar)
        botonCerrarSesion = findViewById(R.id.ajustes_boton_cerrar_sesion)
        botonCrearCuenta = findViewById(R.id.ajustes_boton_crear_cuenta)

        toolbar.setNavigationOnClickListener {
            finish()
        }

        configurarNotificaciones()
        actualizarBotonesSesion()

        botonRestaurar.setOnClickListener {
            mostrarDialogoRestaurar()
        }

        botonCerrarSesion.setOnClickListener {
            mostrarDialogoCerrarSesion()
        }

        botonCrearCuenta.setOnClickListener {
            Sesion.abrirLogin(this)
        }

        findViewById<Button>(R.id.ajustes_boton_bloqueados).setOnClickListener {
            mostrarBloqueados()
        }

        findViewById<Button>(R.id.ajustes_boton_mis_reportes).setOnClickListener {
            mostrarMisReportes()
        }

        findViewById<Button>(R.id.ajustes_boton_terminos).setOnClickListener {
            com.example.rulajuego.legal.Legal.abrir(this)
        }

        findViewById<Button>(R.id.ajustes_boton_eliminar_cuenta).setOnClickListener {
            com.example.rulajuego.seguridad.EliminarCuenta.pedir(this) { actualizarBotonesSesion() }
        }

        findViewById<Button>(R.id.ajustes_boton_admin).setOnClickListener {
            startActivity(android.content.Intent(this, AdminActivity::class.java))
        }
    }

    // Al volver del login, mostrar el botón que toca
    override fun onResume() {
        super.onResume()
        actualizarBotonesSesion()
    }

    private fun configurarNotificaciones() {
        val activadas = PreferenciasApp.notificacionesActivadas(this)
        switchNotificaciones.isChecked = activadas && tienePermiso()

        switchNotificaciones.setOnCheckedChangeListener { _, activado ->
            if (activado) {
                activarNotificaciones()
            } else {
                guardarAvisos(false)
            }
        }
    }

    private fun activarNotificaciones() {
        if (tienePermiso()) {
            guardarAvisos(true)
            Notificaciones.enviarAvisoPrueba(this)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Guarda la preferencia en el móvil y, con sesión iniciada, en usuarios/{uid}/privado/perfil
    private fun guardarAvisos(activadas: Boolean) {
        PreferenciasApp.guardarNotificaciones(this, activadas)
        val uid = Sesion.uid() ?: return
        FirebaseFirestore.getInstance()
            .collection("usuarios").document(uid)
            .collection("privado").document("perfil")
            .update("notificaciones", activadas)
    }

    private fun tienePermiso(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        val estado = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        return estado == PackageManager.PERMISSION_GRANTED
    }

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

    private fun restaurarDatos() {
        PreferenciasApp.borrarTodo(this)
        switchNotificaciones.isChecked = false
        actualizarBotonesSesion()
        Toast.makeText(this, R.string.ajustes_toast_restaurado, Toast.LENGTH_SHORT).show()
    }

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

    private fun cerrarSesion() {
        Sesion.cerrarSesion(this)
        actualizarBotonesSesion()
        Toast.makeText(this, R.string.ajustes_toast_sesion_cerrada, Toast.LENGTH_SHORT).show()
    }

    // Usuarios que he bloqueado: al pulsar uno se puede desbloquear
    private fun mostrarBloqueados() {
        val bloqueados = Bloqueos.lista()
        if (bloqueados.isEmpty()) {
            Toast.makeText(this, "No has bloqueado a nadie", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Usuarios bloqueados")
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

    // Reportes que he enviado y en qué estado están (sin el detalle de la decisión)
    private fun mostrarMisReportes() {
        var escucha: com.google.firebase.firestore.ListenerRegistration? = null
        escucha = Reportes.escucharMios { reportes ->
            escucha?.remove() // basta con leerlos una vez
            if (reportes.isEmpty()) {
                Toast.makeText(this, "No has enviado ningún reporte", Toast.LENGTH_SHORT).show()
                return@escucharMios
            }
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

    private fun actualizarBotonesSesion() {
        val conSesion = if (Sesion.estaLogueado(this)) View.VISIBLE else View.GONE
        findViewById<Button>(R.id.ajustes_boton_bloqueados).visibility = conSesion
        findViewById<Button>(R.id.ajustes_boton_mis_reportes).visibility = conSesion
        findViewById<Button>(R.id.ajustes_boton_eliminar_cuenta).visibility = conSesion
        // el panel solo se ve si la cuenta es de administrador (admins/{uid} en Firestore)
        val botonAdmin = findViewById<Button>(R.id.ajustes_boton_admin)
        botonAdmin.visibility = View.GONE
        if (Sesion.estaLogueado(this)) Admin.comprobar { esAdmin ->
            botonAdmin.visibility = if (esAdmin) View.VISIBLE else View.GONE
        }
        if (Sesion.estaLogueado(this)) {
            botonCerrarSesion.visibility = View.VISIBLE
            botonCrearCuenta.visibility = View.GONE
        } else {
            botonCerrarSesion.visibility = View.GONE
            botonCrearCuenta.visibility = View.VISIBLE
        }
    }
}