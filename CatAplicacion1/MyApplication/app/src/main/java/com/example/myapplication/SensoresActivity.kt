package com.example.myapplication

import android.content.Context
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class SensoresActivity : AppCompatActivity() {
    private lateinit var fecha: TextView
    private lateinit var temp: TextView
    private lateinit var hum: TextView
    private lateinit var tvIconoTemp: TextView
    private lateinit var tvEstadoApi: TextView
    private lateinit var datos: RequestQueue

    private var ampolletaEncendida = false
    private var linternaEncendida = false
    private var alertaErrorMostrada = false

    private val mHandler = Handler(Looper.getMainLooper())

    private val refrescar = object : Runnable {
        override fun run() {
            fecha.text = fechahora()
            obtenerDatos()
            mHandler.postDelayed(this, 1000) // Consulta cada 1 segundo según guía vista en clases
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sensores)

        fecha = findViewById(R.id.txt_fecha)
        temp = findViewById(R.id.txt_temp)
        hum = findViewById(R.id.txt_humedad)
        tvIconoTemp = findViewById(R.id.tvIconoTemp)
        tvEstadoApi = findViewById(R.id.tvEstadoApiSensor)

        val btnAmpolleta = findViewById<LinearLayout>(R.id.btnAmpolleta)
        val imgAmpolleta = findViewById<ImageView>(R.id.imgAmpolleta)
        val tvEstadoAmpolleta = findViewById<TextView>(R.id.tvEstadoAmpolleta)

        val btnLinterna = findViewById<LinearLayout>(R.id.btnLinterna)
        val imgLinterna = findViewById<ImageView>(R.id.imgLinterna)
        val tvEstadoLinterna = findViewById<TextView>(R.id.tvEstadoLinterna)

        datos = Volley.newRequestQueue(this)

        // 1. Funcionalidad Ampolleta (Únicamente visual, no activa hardware físico)
        actualizarUIAmpolleta(imgAmpolleta, tvEstadoAmpolleta)
        btnAmpolleta.setOnClickListener {
            ampolletaEncendida = !ampolletaEncendida
            actualizarUIAmpolleta(imgAmpolleta, tvEstadoAmpolleta)
        }

        // 2. Funcionalidad Linterna (Controla el flash físico del teléfono)
        actualizarUILinterna(imgLinterna, tvEstadoLinterna)
        btnLinterna.setOnClickListener {
            cambiarEstadoLinternaReal(!linternaEncendida, imgLinterna, tvEstadoLinterna)
        }
    }

    private fun fechahora(): String {
        val c = Calendar.getInstance()
        val sdf = SimpleDateFormat("dd MMMM yyyy, hh:mm:ss a", Locale.getDefault())
        return sdf.format(c.time)
    }

    private fun obtenerDatos() {
        val url = ApiConfig.URL_SENSORES_PNK
        val request = JsonObjectRequest(
            Request.Method.GET, url, null,
            { response ->
                try {
                    val tempStr = response.optString("temperatura", "0")
                    val humStr = response.optString("humedad", "0")

                    temp.text = "$tempStr °C"
                    hum.text = "$humStr %"

                    val valor = tempStr.toFloatOrNull() ?: 0f
                    cambiarImagen(valor)

                    tvEstadoApi.text = "🟢 Lectura en tiempo real desde www.pnk.cl"
                    tvEstadoApi.setTextColor(Color.parseColor("#2E7D32"))
                    alertaErrorMostrada = false
                } catch (e: Exception) {
                    tvEstadoApi.text = "⚠️ Error al procesar formato JSON del sensor"
                    tvEstadoApi.setTextColor(Color.parseColor("#E52521"))
                }
            },
            { _ ->
                tvEstadoApi.text = "🔴 Sin conexión con www.pnk.cl (Reintentando...)"
                tvEstadoApi.setTextColor(Color.parseColor("#E52521"))
                if (!alertaErrorMostrada) {
                    alertaErrorMostrada = true
                    AlertaHelper.mostrarAdvertencia(
                        this,
                        "Error de Consulta IoT",
                        "No se pudo obtener respuesta desde www.pnk.cl. Verifique su conexión a Internet."
                    )
                }
            }
        )
        datos.add(request)
    }

    private fun cambiarImagen(valor: Float) {
        if (valor >= 20f) {
            tvIconoTemp.text = "🥵🌡️"
            temp.setTextColor(Color.parseColor("#E52521")) // Rojo para temperatura alta
        } else {
            tvIconoTemp.text = "❄️🌡️"
            temp.setTextColor(Color.parseColor("#1E88E5")) // Azul para temperatura baja
        }
    }

    private fun actualizarUIAmpolleta(img: ImageView, tv: TextView) {
        if (ampolletaEncendida) {
            // Muestra el PNG con su color amarillo y bordes negros originales
            img.clearColorFilter()
            img.alpha = 1.0f
            tv.text = "Ampolleta: ON"
            tv.setTextColor(Color.parseColor("#F57F17"))
        } else {
            // Muestra el PNG en escala de grises (blanco y negro) sin perder los bordes
            val matrix = ColorMatrix()
            matrix.setSaturation(0f)
            img.colorFilter = ColorMatrixColorFilter(matrix)
            img.alpha = 0.55f
            tv.text = "Ampolleta: OFF"
            tv.setTextColor(Color.parseColor("#666666"))
        }
    }

    private fun cambiarEstadoLinternaReal(encender: Boolean, img: ImageView, tv: TextView) {
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                cameraManager.setTorchMode(cameraId, encender)
                linternaEncendida = encender
                actualizarUILinterna(img, tv)
            } else {
                AlertaHelper.mostrarError(this, "Sin Flash", "Este dispositivo no cuenta con linterna LED.")
            }
        } catch (e: Exception) {
            AlertaHelper.mostrarError(this, "Error de Linterna", "No se pudo accionar la linterna del teléfono: ${e.message}")
        }
    }

    private fun actualizarUILinterna(img: ImageView, tv: TextView) {
        if (linternaEncendida) {
            // Muestra el PNG con su color amarillo y bordes negros originales
            img.clearColorFilter()
            img.alpha = 1.0f
            tv.text = "Linterna: ON"
            tv.setTextColor(Color.parseColor("#F57F17"))
        } else {
            // Muestra el PNG en escala de grises (blanco y negro) sin perder los bordes
            val matrix = ColorMatrix()
            matrix.setSaturation(0f)
            img.colorFilter = ColorMatrixColorFilter(matrix)
            img.alpha = 0.55f
            tv.text = "Linterna: OFF"
            tv.setTextColor(Color.parseColor("#666666"))
        }
    }

    override fun onResume() {
        super.onResume()
        mHandler.post(refrescar)
    }

    override fun onPause() {
        super.onPause()
        mHandler.removeCallbacks(refrescar)
        // Apagar linterna si sale de la pantalla por seguridad
        if (linternaEncendida) {
            try {
                val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val cameraId = cameraManager.cameraIdList.firstOrNull()
                if (cameraId != null) cameraManager.setTorchMode(cameraId, false)
                linternaEncendida = false
            } catch (_: Exception) {}
        }
    }
}
