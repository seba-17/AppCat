package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
    private lateinit var dbHelper: ConexionDbHelper

    private val actualizarHoraRunnable = object : Runnable {
        override fun run() {
            val sdf = SimpleDateFormat("dd-MM-yyyy, HH:mm:ss", Locale.getDefault())
            val online = SyncManager.hayInternet(this@MainActivity)
            val pendientes = dbHelper.contarPendientes()
            val estadoRed = when {
                !online -> "🔴 SIN CONEXIÓN (SQLite Local) | Pendientes: $pendientes"
                pendientes > 0 -> "🟠 CONECTADO | Sincronizando $pendientes cambio(s)..."
                else -> "🟢 CONECTADO A MYSQL AWS (Sincronizado)"
            }
            tvFecha.text = "Fecha/Hora: ${sdf.format(Date())}\n$estadoRed"
            handlerReloj.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = ConexionDbHelper(this)
        SyncManager.iniciarMonitoreoRed(this)

        tvFecha = findViewById(R.id.tvFechaHora)

        SyncManager.listenerCambioEstado = { online, pendientes, _ ->
            if (online && pendientes == 0) {
                AlertaHelper.mostrarExito(
                    this,
                    "Sincronización Completada",
                    "Todos los cambios locales pendientes se han sincronizado correctamente con MySQL en AWS."
                )
            }
        }

        // Navegación de módulos principales
        findViewById<LinearLayout>(R.id.btnCrudUsuario).setOnClickListener {
            startActivity(Intent(this, MenuGestionUsuariosActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.btnDatosSensores).setOnClickListener {
            startActivity(Intent(this, SensoresActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.btnDesarrollador).setOnClickListener {
            startActivity(Intent(this, DesarrolladorActivity::class.java))
        }

        // ==========================================
        // CERRAR SESIÓN Y CONTROL DE RETROCESO
        // ==========================================
        val btnCerrarSesion = findViewById<Button>(R.id.btnCerrarSesion)
        btnCerrarSesion.setOnClickListener {
            confirmarCierreSesion()
        }

        // Evita que deslizar hacia atrás te saque de la aplicación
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

                // Limpiar la sesión en memoria
                UserSession.idUsu = ""
                UserSession.nombres = ""
                UserSession.email = ""

                // Redirigir a Iniciar Sesión eliminando la pila de actividades
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .show()
    }

    override fun onResume() {
        super.onResume()
        handlerReloj.post(actualizarHoraRunnable)
        if (SyncManager.hayInternet(this) && dbHelper.contarPendientes() > 0) {
            SyncManager.sincronizarPendientes(this)
        }
    }

    override fun onPause() {
        super.onPause()
        handlerReloj.removeCallbacks(actualizarHoraRunnable)
    }
}
