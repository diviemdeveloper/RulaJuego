// ==========================================================================
// ARCHIVO: ajustes/AjustesActivity.kt
// QUÉ ES: la pantalla "Configuración" (Ajustes). Desde aquí se puede:
//   - activar los avisos de paquetería (notificaciones)
//   - restaurar las preferencias
//   - leer los términos y la privacidad
//   - entrar en el panel de administración (solo administradores)
//   - ver y desbloquear usuarios bloqueados
//   - ver el estado de mis reportes
//   - cerrar sesión, eliminar la cuenta o crear una cuenta (si eres invitado)
// SU DISEÑO ESTÁ EN: res/layout/activity_ajustes.xml
// LOS TEXTOS ESTÁN EN: res/values/textos_ajustes.xml (por eso se usa R.string.ajustes_...)
// ==========================================================================
package com.example.rulajuego.ajustes

// IMPORTS: permisos, versión de Android, vistas, diálogos, nuestras clases y Firestore.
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

// Esta clase es una pantalla.
class AjustesActivity : AppCompatActivity() {
    // VARIABLES: el interruptor de avisos y algunos botones que se usan en varias funciones.
    private lateinit var switchNotificaciones: MaterialSwitch
    private lateinit var botonRestaurar: Button
    private lateinit var botonCerrarSesion: Button
    private lateinit var botonCrearCuenta: Button

    // LANZADOR para pedir el permiso de notificaciones (obligatorio desde Android 13).
    private val pedirPermiso =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            // Si lo concede: guardamos "activado", avisamos y lanzamos una notificación de prueba.
            if (concedido) {
                guardarAvisos(true)
                Toast.makeText(this, R.string.ajustes_toast_permiso_concedido, Toast.LENGTH_SHORT).show()
                Notificaciones.enviarAvisoPrueba(this)

            // Si lo deniega: desmarcamos el interruptor y explicamos cómo activarlo en el móvil.
            } else {
                switchNotificaciones.isChecked = false
                Toast.makeText(this, R.string.ajustes_toast_permiso_denegado, Toast.LENGTH_LONG).show()
            }
        }

    // onCreate = una vez al crear la pantalla.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conectamos con el diseño activity_ajustes.xml.
        setContentView(R.layout.activity_ajustes)

        // Buscamos la barra de arriba, el interruptor y los botones.
        val toolbar = findViewById<MaterialToolbar>(R.id.ajustes_toolbar)
        switchNotificaciones = findViewById(R.id.ajustes_switch_notificaciones)
        botonRestaurar = findViewById(R.id.ajustes_boton_restaurar)
        botonCerrarSesion = findViewById(R.id.ajustes_boton_cerrar_sesion)
        botonCrearCuenta = findViewById(R.id.ajustes_boton_crear_cuenta)

        // Flecha de volver: cierra Ajustes.
        toolbar.setNavigationOnClickListener {
            finish()
        }

        // Preparamos el interruptor y mostramos los botones que tocan según haya sesión.
        configurarNotificaciones()
        actualizarBotonesSesion()

        // "Restaurar datos de ejemplo": pregunta antes de borrar las preferencias.
        botonRestaurar.setOnClickListener {
            mostrarDialogoRestaurar()
        }

        // "Cerrar sesión": pregunta antes.
        botonCerrarSesion.setOnClickListener {
            mostrarDialogoCerrarSesion()
        }

        // "Crear cuenta" (solo invitados): abre el login.
        botonCrearCuenta.setOnClickListener {
            Sesion.abrirLogin(this)
        }

        // "Usuarios bloqueados": lista para desbloquear.
        findViewById<Button>(R.id.ajustes_boton_bloqueados).setOnClickListener {
            mostrarBloqueados()
        }

        // "Mis reportes": estado de los reportes que he enviado.
        findViewById<Button>(R.id.ajustes_boton_mis_reportes).setOnClickListener {
            mostrarMisReportes()
        }

        // "Términos y privacidad": abre los textos legales.
        findViewById<Button>(R.id.ajustes_boton_terminos).setOnClickListener {
            com.example.rulajuego.legal.Legal.abrir(this)
        }

        // "Eliminar mi cuenta": todo el proceso está en seguridad/EliminarCuenta.kt.
        // Al terminar, repintamos los botones (ya sin sesión).
        findViewById<Button>(R.id.ajustes_boton_eliminar_cuenta).setOnClickListener {
            com.example.rulajuego.seguridad.EliminarCuenta.pedir(this) { actualizarBotonesSesion() }
        }

        // "Panel de administración" (solo admins): abre AdminActivity.
        findViewById<Button>(R.id.ajustes_boton_admin).setOnClickListener {
            startActivity(android.content.Intent(this, AdminActivity::class.java))
        }
    }

    // onResume = cada vez que vuelve a verse (por ejemplo, al volver del login):
    // repintamos los botones según haya sesión.
    override fun onResume() {
        super.onResume()
        actualizarBotonesSesion()
    }

    // PREPARA EL INTERRUPTOR DE AVISOS.
    private fun configurarNotificaciones() {
        // Empieza marcado solo si estaba activado Y tenemos permiso.
        val activadas = PreferenciasApp.notificacionesActivadas(this)
        switchNotificaciones.isChecked = activadas && tienePermiso()

        // Al tocarlo: si se activa, intentamos activar los avisos; si se desactiva, lo guardamos.
        switchNotificaciones.setOnCheckedChangeListener { _, activado ->
            if (activado) {
                activarNotificaciones()
            } else {
                guardarAvisos(false)
            }
        }
    }

    // ACTIVAR AVISOS: con permiso, guardamos y mandamos una notificación de prueba;
    // sin permiso (Android 13 = TIRAMISU o superior), lo pedimos.
    private fun activarNotificaciones() {
        if (tienePermiso()) {
            guardarAvisos(true)
            Notificaciones.enviarAvisoPrueba(this)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // GUARDAR LA PREFERENCIA: en el móvil y, si hay sesión, también en
    // usuarios/{uid}/privado/perfil (campo "notificaciones").
    private fun guardarAvisos(activadas: Boolean) {
        PreferenciasApp.guardarNotificaciones(this, activadas)
        val uid = Sesion.uid() ?: return
        FirebaseFirestore.getInstance()
            .collection("usuarios").document(uid)
            .collection("privado").document("perfil")
            .update("notificaciones", activadas)
    }

    // ¿Tenemos permiso de notificaciones? Antes de Android 13 no hacía falta (true).
    private fun tienePermiso(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        val estado = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        return estado == PackageManager.PERMISSION_GRANTED
    }

    // Diálogo "¿Restaurar datos de ejemplo?" con Cancelar / Restaurar.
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

    // Borra las preferencias de Ajustes (no la sesión), desmarca el interruptor y avisa.
    private fun restaurarDatos() {
        PreferenciasApp.borrarTodo(this)
        switchNotificaciones.isChecked = false
        actualizarBotonesSesion()
        Toast.makeText(this, R.string.ajustes_toast_restaurado, Toast.LENGTH_SHORT).show()
    }

    // Diálogo "¿Cerrar sesión?" con Cancelar / Cerrar sesión.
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

    // Cierra la sesión, repinta los botones y avisa (modo invitado).
    private fun cerrarSesion() {
        Sesion.cerrarSesion(this)
        actualizarBotonesSesion()
        Toast.makeText(this, R.string.ajustes_toast_sesion_cerrada, Toast.LENGTH_SHORT).show()
    }

    // LISTA DE USUARIOS BLOQUEADOS:
    private fun mostrarBloqueados() {
        // Pares (uid, nombre) de los bloqueados. Si no hay ninguno, lo decimos y salimos.
        val bloqueados = Bloqueos.lista()
        if (bloqueados.isEmpty()) {
            Toast.makeText(this, "No has bloqueado a nadie", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Usuarios bloqueados")

            // Mostramos sus nombres ("second" = el segundo valor del par).
            // Al tocar uno (posición i), preguntamos si desbloquearlo.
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

    // MIS REPORTES: los leemos una vez y los mostramos con su estado.
    private fun mostrarMisReportes() {
        // Abrimos la escucha y, en cuanto llega la primera respuesta, la cerramos (solo queremos leer una vez).
        var escucha: com.google.firebase.firestore.ListenerRegistration? = null
        escucha = Reportes.escucharMios { reportes ->
            escucha?.remove()

            // Si no hay reportes, lo decimos.
            if (reportes.isEmpty()) {
                Toast.makeText(this, "No has enviado ningún reporte", Toast.LENGTH_SHORT).show()
                return@escucharMios
            }

            // Cada línea: "Nombre · Motivo" y debajo el estado ("Pendiente de revisar", "En revisión" o "Revisado").
            // Quien reporta NO ve qué sanción se aplicó.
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

    // MUESTRA U OCULTA BOTONES SEGÚN HAYA SESIÓN:
    private fun actualizarBotonesSesion() {
        // Bloqueados, Mis reportes y Eliminar cuenta: solo con sesión.
        val conSesion = if (Sesion.estaLogueado(this)) View.VISIBLE else View.GONE
        findViewById<Button>(R.id.ajustes_boton_bloqueados).visibility = conSesion
        findViewById<Button>(R.id.ajustes_boton_mis_reportes).visibility = conSesion
        findViewById<Button>(R.id.ajustes_boton_eliminar_cuenta).visibility = conSesion

        // Panel de administración: oculto, y solo se muestra si Admin.comprobar
        // confirma que existe admins/{mi uid} en Firestore.
        val botonAdmin = findViewById<Button>(R.id.ajustes_boton_admin)
        botonAdmin.visibility = View.GONE
        if (Sesion.estaLogueado(this)) Admin.comprobar { esAdmin ->
            botonAdmin.visibility = if (esAdmin) View.VISIBLE else View.GONE
        }

        // Con sesión: "Cerrar sesión". Sin sesión: "Crear cuenta".
        if (Sesion.estaLogueado(this)) {
            botonCerrarSesion.visibility = View.VISIBLE
            botonCrearCuenta.visibility = View.GONE
        } else {
            botonCerrarSesion.visibility = View.GONE
            botonCrearCuenta.visibility = View.VISIBLE
        }
    }
}
