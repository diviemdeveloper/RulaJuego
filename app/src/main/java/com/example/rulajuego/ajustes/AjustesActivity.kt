package com.example.rulajuego.ajustes

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.rulajuego.R
import com.example.rulajuego.Sesion
import com.google.firebase.firestore.FirebaseFirestore
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.materialswitch.MaterialSwitch

class AjustesActivity : AppCompatActivity() {

    private lateinit var textoInicial: TextView
    private lateinit var textoNombre: TextView
    private lateinit var textoEstado: TextView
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
        textoInicial = findViewById(R.id.ajustes_texto_inicial)
        textoNombre = findViewById(R.id.ajustes_texto_nombre)
        textoEstado = findViewById(R.id.ajustes_texto_estado)
        switchNotificaciones = findViewById(R.id.ajustes_switch_notificaciones)
        botonRestaurar = findViewById(R.id.ajustes_boton_restaurar)
        botonCerrarSesion = findViewById(R.id.ajustes_boton_cerrar_sesion)
        botonCrearCuenta = findViewById(R.id.ajustes_boton_crear_cuenta)

        toolbar.setNavigationOnClickListener {
            finish()
        }

        configurarNotificaciones()
        actualizarCuenta()

        botonRestaurar.setOnClickListener {
            mostrarDialogoRestaurar()
        }

        botonCerrarSesion.setOnClickListener {
            mostrarDialogoCerrarSesion()
        }

        botonCrearCuenta.setOnClickListener {
            Sesion.abrirLogin(this)
        }
    }

    override fun onResume() {
        super.onResume()
        actualizarCuenta()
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
        actualizarCuenta()
        Toast.makeText(this, R.string.ajustes_toast_sesion_cerrada, Toast.LENGTH_SHORT).show()
    }

    private fun actualizarCuenta() {
        if (Sesion.estaLogueado(this)) {
            val nombre = Sesion.nombreUsuario(this)
            textoNombre.text = nombre
            textoInicial.text = nombre.substring(0, 1).uppercase()
            textoEstado.setText(R.string.ajustes_estado_sesion)
            botonCerrarSesion.visibility = View.VISIBLE
            botonCrearCuenta.visibility = View.GONE
        } else {
            textoNombre.setText(R.string.ajustes_invitado)
            textoInicial.text = "?"
            textoEstado.setText(R.string.ajustes_estado_invitado)
            botonCerrarSesion.visibility = View.GONE
            botonCrearCuenta.visibility = View.VISIBLE
        }
    }
}