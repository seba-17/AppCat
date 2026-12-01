package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import cn.pedant.SweetAlert.SweetAlertDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private val handlerReloj = Handler(Looper.getMainLooper())
    private lateinit var tvFecha: TextView

    private val actualizarHoraRunnable = object : Runnable {
        override fun run() {
            val sdf = SimpleDateFormat("dd-MM-yyyy, HH:mm:ss", Locale.getDefault())
            val estadoRed = if (NetworkUtils.hayInternet(this@MainActivity)) {
                "🟢 CONECTADO A AWS CLOUD"
            } else {
                "🔴 SIN CONEXIÓN A INTERNET"
            }
            tvFecha.text = "${sdf.format(Date())} | $estadoRed"
            handlerReloj.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (UserSession.idUsuario == 0) {
            irALogin()
            return
        }

        val tvBienvenida = findViewById<TextView>(R.id.tvBienvenidaUsuario)
        val tvRolDepto = findViewById<TextView>(R.id.tvRolDepto)
        tvFecha = findViewById(R.id.tvFechaHora)

        val btnControlBarrera = findViewById<LinearLayout>(R.id.btnControlBarrera)
        val btnHistorialAccesos = findViewById<LinearLayout>(R.id.btnHistorialAccesos)
        val btnGestionSensores = findViewById<LinearLayout>(R.id.btnGestionSensores)
        val btnGestionUsuarios = findViewById<LinearLayout>(R.id.btnGestionUsuarios)
        val tvAvisoOperador = findViewById<TextView>(R.id.tvAvisoOperador)
        val btnCerrarSesion = findViewById<Button>(R.id.btnCerrarSesion)

        val esAdmin = UserSession.esAdministrador()
        val rolLabel = if (esAdmin) "👑 ADMINISTRADOR" else "🔑 OPERADOR"
        tvBienvenida.text = UserSession.nombre
        tvRolDepto.text = "$rolLabel  •  ${UserSession.descripcionDepartamento()}"

        // Control estricto de roles según pauta:
        // Operador solo accede a Llavero Digital (Barrera / Tiempo Real) e Historial de Accesos.
        // Administrador además gestiona Sensores RFID y Usuarios del Departamento.
        if (esAdmin) {
            btnGestionSensores.visibility = View.VISIBLE
            btnGestionUsuarios.visibility = View.VISIBLE
            tvAvisoOperador.visibility = View.GONE
        } else {
            btnGestionSensores.visibility = View.GONE
            btnGestionUsuarios.visibility = View.GONE
            tvAvisoOperador.visibility = View.VISIBLE
        }

        btnControlBarrera.setOnClickListener {
            startActivity(Intent(this, ControlBarreraActivity::class.java))
        }

        btnHistorialAccesos.setOnClickListener {
            startActivity(Intent(this, HistorialAccesosActivity::class.java))
        }

        btnGestionSensores.setOnClickListener {
            if (UserSession.esAdministrador()) {
                startActivity(Intent(this, GestionSensoresActivity::class.java))
            } else {
                AlertaHelper.mostrarError(this, "Acceso Restringido", "Solo el Administrador del departamento puede gestionar sensores.")
            }
        }

        btnGestionUsuarios.setOnClickListener {
            if (UserSession.esAdministrador()) {
                startActivity(Intent(this, GestionUsuariosActivity::class.java))
            } else {
                AlertaHelper.mostrarError(this, "Acceso Restringido", "Solo el Administrador del departamento puede gestionar usuarios.")
            }
        }

        btnCerrarSesion.setOnClickListener {
            confirmarCierreSesion()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                confirmarCierreSesion()
            }
        })
    }

    private fun confirmarCierreSesion() {
        SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
            .setTitleText("¿Cerrar Sesión?")
            .setContentText("Volverás a la pantalla de Inicio de Sesión.")
            .setConfirmText("Sí, salir")
            .setCancelText("Cancelar")
            .setConfirmClickListener { dialog ->
                dialog.dismissWithAnimation()
                UserSession.cerrarSesion()
                irALogin()
            }
            .show()
    }

    private fun irALogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun onResume() {
        super.onResume()
        handlerReloj.post(actualizarHoraRunnable)
    }

    override fun onPause() {
        super.onPause()
        handlerReloj.removeCallbacks(actualizarHoraRunnable)
    }
}
