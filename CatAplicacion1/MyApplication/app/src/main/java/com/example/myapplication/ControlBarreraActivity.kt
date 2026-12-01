package com.example.myapplication

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

class ControlBarreraActivity : AppCompatActivity() {

    private lateinit var queue: RequestQueue
    private lateinit var tvEstadoBarrera: TextView
    private lateinit var tvEstadoLed: TextView
    private lateinit var tvEstadoAccesoVivo: TextView
    private lateinit var tvQuienIngresa: TextView
    private lateinit var tvDetalleSensorVivo: TextView
    private lateinit var tvFechaEventoVivo: TextView
    private lateinit var tvConexionBarrera: TextView

    private var ultimoIdEvento: Int = 0
    private var ultimoCodigoSensor: String = ""

    private val handler = Handler(Looper.getMainLooper())
    private val pollingRunnable = object : Runnable {
        override fun run() {
            consultarEstadoEnTiempoReal()
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_control_barrera)

        queue = Volley.newRequestQueue(this)

        findViewById<TextView>(R.id.tvSubtituloDeptoBarrera).text =
            "Llavero Digital • ${UserSession.descripcionDepartamento()}"

        tvEstadoBarrera = findViewById(R.id.tvEstadoBarrera)
        tvEstadoLed = findViewById(R.id.tvEstadoLed)
        tvEstadoAccesoVivo = findViewById(R.id.tvEstadoAccesoVivo)
        tvQuienIngresa = findViewById(R.id.tvQuienIngresa)
        tvDetalleSensorVivo = findViewById(R.id.tvDetalleSensorVivo)
        tvFechaEventoVivo = findViewById(R.id.tvFechaEventoVivo)
        tvConexionBarrera = findViewById(R.id.tvConexionBarrera)

        val btnAbrir = findViewById<Button>(R.id.btnAbrirBarrera)
        val btnCerrar = findViewById<Button>(R.id.btnCerrarBarrera)
        val btnPermitir = findViewById<Button>(R.id.btnPermitirAcceso)
        val btnDenegar = findViewById<Button>(R.id.btnDenegarAcceso)
        val btnVerHistorial = findViewById<Button>(R.id.btnVerHistorialDesdeBarrera)
        val btnVolver = findViewById<Button>(R.id.btnVolverBarrera)

        btnAbrir.setOnClickListener {
            enviarAccionBarrera("abrir", "Barrera Abierta", "Se envió la orden de apertura manual al NodeMCU y se registró el evento.")
        }

        btnCerrar.setOnClickListener {
            enviarAccionBarrera("cerrar", "Barrera Cerrada", "Se envió la orden de cierre manual al NodeMCU y se registró el evento.")
        }

        btnPermitir.setOnClickListener {
            enviarAccionBarrera("permitir_acceso", "Acceso Permitido", "Aro LED en verde y servo levantando barrera.")
        }

        btnDenegar.setOnClickListener {
            enviarAccionBarrera("denegar_acceso", "Acceso Denegado", "Aro LED en rojo. La barrera permanece cerrada.")
        }

        btnVerHistorial.setOnClickListener {
            startActivity(Intent(this, HistorialAccesosActivity::class.java))
        }

        btnVolver.setOnClickListener {
            finish()
        }
    }

    private fun consultarEstadoEnTiempoReal() {
        if (!NetworkUtils.hayInternet(this)) {
            tvConexionBarrera.text = "🔴 Sin conexión a Internet"
            tvConexionBarrera.setTextColor(Color.parseColor("#C62828"))
            return
        }

        val url = Uri.parse(ApiConfig.URL_BARRERA_ESTADO).buildUpon()
            .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
            .build().toString()

        val req = JsonObjectRequest(
            Request.Method.GET, url, null,
            { response ->
                if (!isFinishing && !isDestroyed) {
                    val estadoBarrera = response.optString("estado_barrera", "CERRADA").uppercase()
                    val estadoLed = response.optString("estado_led", "APAGADO").uppercase()
                    actualizarEstadoBarreraYLED(estadoBarrera, estadoLed)

                    val evento = response.optJSONObject("ultimo_evento")
                    if (evento != null) {
                        ultimoIdEvento = evento.optInt("id_evento", 0)
                        ultimoCodigoSensor = evento.optString("codigo_sensor", "")
                        val tipoSensor = evento.optString("tipo_sensor", "RFID")
                        val nombrePersona = evento.optString("nombre_usuario", "Desconocido / No registrado")
                        val tipoEvento = evento.optString("tipo_evento", "")
                        val resultado = evento.optString("resultado", "").uppercase()
                        val fechaHora = evento.optString("fecha_hora", "--")

                        tvQuienIngresa.text = "Persona: $nombrePersona"
                        tvDetalleSensorVivo.text = if (ultimoCodigoSensor.isNotBlank()) {
                            "Sensor ($tipoSensor): $ultimoCodigoSensor"
                        } else {
                            "Origen: $tipoEvento"
                        }
                        tvFechaEventoVivo.text = "Fecha/Hora: $fechaHora"

                        if (resultado == "PERMITIDO" || tipoEvento == "ACCESO_VALIDO" || tipoEvento.startsWith("APERTURA")) {
                            tvEstadoAccesoVivo.text = "✅ ACCESO VÁLIDO ($tipoEvento)"
                            tvEstadoAccesoVivo.setBackgroundColor(Color.parseColor("#E8F5E9"))
                            tvEstadoAccesoVivo.setTextColor(Color.parseColor("#2E7D32"))
                        } else if (resultado == "DENEGADO" || tipoEvento == "ACCESO_RECHAZADO") {
                            tvEstadoAccesoVivo.text = "⛔ ACCESO FALLIDO / DENEGADO"
                            tvEstadoAccesoVivo.setBackgroundColor(Color.parseColor("#FFEBEE"))
                            tvEstadoAccesoVivo.setTextColor(Color.parseColor("#C62828"))
                        } else {
                            tvEstadoAccesoVivo.text = "ℹ️ $tipoEvento"
                            tvEstadoAccesoVivo.setBackgroundColor(Color.parseColor("#E3F2FD"))
                            tvEstadoAccesoVivo.setTextColor(Color.parseColor("#1565C0"))
                        }
                    } else {
                        tvEstadoAccesoVivo.text = "⏳ Sin eventos recientes registrados"
                        tvEstadoAccesoVivo.setBackgroundColor(Color.parseColor("#ECEFF1"))
                        tvEstadoAccesoVivo.setTextColor(Color.parseColor("#455A64"))
                    }

                    tvConexionBarrera.text = "🟢 Conectado en tiempo real con AWS / NodeMCU"
                    tvConexionBarrera.setTextColor(Color.parseColor("#2E7D32"))
                }
            },
            { _ ->
                if (!isFinishing && !isDestroyed) {
                    tvConexionBarrera.text = "🔴 Error al consultar AWS (Reintentando...)"
                    tvConexionBarrera.setTextColor(Color.parseColor("#C62828"))
                }
            }
        )
        queue.add(req)
    }

    private fun actualizarEstadoBarreraYLED(estadoBarrera: String, estadoLed: String) {
        if (estadoBarrera == "ABIERTA") {
            tvEstadoBarrera.text = "BARRERA: ABIERTA"
            tvEstadoBarrera.setTextColor(Color.parseColor("#2E7D32"))
        } else {
            tvEstadoBarrera.text = "BARRERA: CERRADA"
            tvEstadoBarrera.setTextColor(Color.parseColor("#C62828"))
        }

        when (estadoLed) {
            "VERDE" -> {
                tvEstadoLed.text = "🟢 Aro LED: VERDE (Acceso Permitido)"
                tvEstadoLed.setTextColor(Color.parseColor("#2E7D32"))
            }
            "ROJO" -> {
                tvEstadoLed.text = "🔴 Aro LED: ROJO (Acceso Denegado)"
                tvEstadoLed.setTextColor(Color.parseColor("#C62828"))
            }
            else -> {
                tvEstadoLed.text = "⚪ Aro LED: En espera"
                tvEstadoLed.setTextColor(Color.parseColor("#546E7A"))
            }
        }
    }

    private fun enviarAccionBarrera(accion: String, tituloOk: String, mensajeOk: String) {
        if (!NetworkUtils.hayInternet(this)) {
            AlertaHelper.mostrarError(this, "Sin Conexión", "No hay acceso a Internet para enviar la orden al NodeMCU.")
            return
        }

        val url = Uri.parse(ApiConfig.URL_BARRERA_CONTROL).buildUpon()
            .appendQueryParameter("accion", accion)
            .appendQueryParameter("id_usuario", UserSession.idUsuario.toString())
            .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
            .appendQueryParameter("id_evento", ultimoIdEvento.toString())
            .appendQueryParameter("codigo_sensor", ultimoCodigoSensor)
            .build().toString()

        val req = JsonObjectRequest(
            Request.Method.GET, url, null,
            { response ->
                if (!isFinishing && !isDestroyed) {
                    if (response.optString("estado").equals("ok", ignoreCase = true)) {
                        val estBar = response.optString("estado_barrera", if (accion == "abrir" || accion == "permitir_acceso") "ABIERTA" else "CERRADA").uppercase()
                        val estLed = response.optString("estado_led", if (accion == "abrir" || accion == "permitir_acceso") "VERDE" else if (accion == "denegar_acceso") "ROJO" else "APAGADO").uppercase()
                        actualizarEstadoBarreraYLED(estBar, estLed)
                        AlertaHelper.mostrarExito(this, tituloOk, response.optString("mensaje", mensajeOk))
                        consultarEstadoEnTiempoReal()
                    } else {
                        AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo ejecutar la acción."))
                    }
                }
            },
            { _ ->
                if (!isFinishing && !isDestroyed) {
                    AlertaHelper.mostrarError(this, "Error de Red", "No se recibió respuesta del servidor AWS.")
                }
            }
        )
        queue.add(req)
    }

    override fun onResume() {
        super.onResume()
        handler.post(pollingRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(pollingRunnable)
    }
}
