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
import com.example.rulajuego.catalogo.JuegosRepository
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

        findViewById<Button>(R.id.ajustes_boton_ejemplos).setOnClickListener {
            subirJuegosEjemplo(it as Button)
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

    // Sube Call of Duty, Mario Kart y Halo a la colección "juegos" (si no estaban ya)
    private fun subirJuegosEjemplo(boton: Button) {
        val uid = Sesion.uid()
        if (uid == null || !Sesion.estaLogueado(this)) {
            Toast.makeText(this, R.string.ajustes_toast_ejemplos_sesion, Toast.LENGTH_SHORT).show()
            Sesion.abrirLogin(this)
            return
        }
        boton.isEnabled = false
        Toast.makeText(this, R.string.ajustes_toast_ejemplos_subiendo, Toast.LENGTH_SHORT).show()
        JuegosRepository.crearEjemplos(
            uid,
            alTerminar = { creados ->
                boton.isEnabled = true
                val mensaje = if (creados == 0) getString(R.string.ajustes_toast_ejemplos_ya)
                else resources.getQuantityString(R.plurals.ajustes_toast_ejemplos_creados, creados, creados)
                Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
            },
            alFallar = { e ->
                boton.isEnabled = true
                Toast.makeText(this, getString(R.string.ajustes_toast_ejemplos_error) + ": " + e.message, Toast.LENGTH_LONG).show()
            }
        )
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

    private fun actualizarBotonesSesion() {
        if (Sesion.estaLogueado(this)) {
            botonCerrarSesion.visibility = View.VISIBLE
            botonCrearCuenta.visibility = View.GONE
        } else {
            botonCerrarSesion.visibility = View.GONE
            botonCrearCuenta.visibility = View.VISIBLE
        }
    }
}