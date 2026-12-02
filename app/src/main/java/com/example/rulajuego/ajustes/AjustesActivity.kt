package com.example.rulajuego.ajustes

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.R
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch

class AjustesActivity : AppCompatActivity() {

    private lateinit var switchNotificaciones: MaterialSwitch
    private lateinit var botonRestaurar: MaterialButton
    private lateinit var botonCerrarSesion: MaterialButton
    private lateinit var botonCrearCuenta: MaterialButton

    private val pedirPermisoNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (concedido) {
                PreferenciasApp.guardarNotificaciones(this, true)
                Toast.makeText(this, R.string.ajustes_toast_permiso_concedido, Toast.LENGTH_SHORT).show()
            } else {
                switchNotificaciones.isChecked = false
                PreferenciasApp.guardarNotificaciones(this, false)
                Toast.makeText(this, R.string.ajustes_toast_permiso_denegado, Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajustes)

        val toolbar = findViewById<MaterialToolbar>(R.id.ajustes_toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        switchNotificaciones = findViewById(R.id.ajustes_switch_notificaciones)
        botonRestaurar = findViewById(R.id.ajustes_boton_restaurar)
        botonCerrarSesion = findViewById(R.id.ajustes_boton_cerrar_sesion)
        botonCrearCuenta = findViewById(R.id.ajustes_boton_crear_cuenta)

        configurarNotificaciones()
        configurarRestaurar()
        configurarSesion()
    }

    private fun configurarNotificaciones() {
        switchNotificaciones.isChecked =
            PreferenciasApp.notificacionesActivadas(this) && tienePermisoNotificaciones()

        switchNotificaciones.setOnCheckedChangeListener { _, activado ->
            if (activado) {
                if (tienePermisoNotificaciones()) {
                    PreferenciasApp.guardarNotificaciones(this, true)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pedirPermisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                PreferenciasApp.guardarNotificaciones(this, false)
            }
        }
    }

    private fun tienePermisoNotificaciones(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun configurarRestaurar() {
        botonRestaurar.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.ajustes_dialogo_restaurar_titulo)
                .setMessage(R.string.ajustes_dialogo_restaurar_mensaje)
                .setNegativeButton(R.string.ajustes_cancelar, null)
                .setPositiveButton(R.string.ajustes_restaurar) { _, _ ->
                    PreferenciasApp.borrarTodo(this)
                    Toast.makeText(this, R.string.ajustes_toast_restaurado, Toast.LENGTH_SHORT).show()
                    recreate()
                }
                .show()
        }
    }

    private fun configurarSesion() {
        actualizarBotonesSesion()

        botonCerrarSesion.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.ajustes_dialogo_sesion_titulo)
                .setMessage(R.string.ajustes_dialogo_sesion_mensaje)
                .setNegativeButton(R.string.ajustes_cancelar, null)
                .setPositiveButton(R.string.ajustes_cerrar_sesion_corto) { _, _ ->
                    PreferenciasApp.guardarSesion(this, false)
                    actualizarBotonesSesion()
                    Toast.makeText(this, R.string.ajustes_toast_sesion_cerrada, Toast.LENGTH_SHORT).show()
                }
                .show()
        }

        botonCrearCuenta.setOnClickListener {
            Toast.makeText(this, R.string.ajustes_toast_registro_pendiente, Toast.LENGTH_SHORT).show()
        }
    }

    private fun actualizarBotonesSesion() {
        val conSesion = PreferenciasApp.sesionIniciada(this)
        botonCerrarSesion.visibility = if (conSesion) View.VISIBLE else View.GONE
        botonCrearCuenta.visibility = if (conSesion) View.GONE else View.VISIBLE
    }
}