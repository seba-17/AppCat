package com.example.myapplication

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.DefaultRetryPolicy
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

class RecuperarClaveActivity : AppCompatActivity() {
    private lateinit var queue: RequestQueue
    private var countDownTimer: CountDownTimer? = null
    private var codigoVigente = false
    private var emailActual = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_recuperar_clave)

        queue = Volley.newRequestQueue(this)

        val etEmail = findViewById<EditText>(R.id.etRecuperarEmail)
        val btnRecuperar = findViewById<Button>(R.id.btnRecuperar)
        val etCodigo = findViewById<EditText>(R.id.etCodigoVerificacion)
        val tvTimer = findViewById<TextView>(R.id.tvTimer)
        val btnVerificar = findViewById<Button>(R.id.btnVerificarCodigo)

        btnRecuperar.setOnClickListener {
            val email = etEmail.text.toString().trim()
            if (email.isEmpty()) {
                AlertaHelper.mostrarAdvertencia(this, "Campo Vacío", "Por favor ingrese su correo electrónico.")
                return@setOnClickListener
            }
            if (!Validaciones.esEmailValido(email)) {
                AlertaHelper.mostrarError(this, "Formato Inválido", "El correo ingresado no tiene un formato válido.")
                return@setOnClickListener
            }
            if (!SyncManager.hayInternet(this)) {
                AlertaHelper.mostrarError(this, "Sin Conexión", "Se requiere acceso a Internet para enviar el código por PHPMailer.")
                return@setOnClickListener
            }

            btnRecuperar.isEnabled = false
            val url = Uri.parse(ApiConfig.URL_RECUPERAR_ENVIAR).buildUpon()
                .appendQueryParameter("email", email)
                .build().toString()

            val request = JsonObjectRequest(Request.Method.GET, url, null,
                { response ->
                    btnRecuperar.isEnabled = true
                    if (response.optString("estado") == "ok") {
                        emailActual = email
                        etCodigo.isEnabled = true
                        etCodigo.setText("")
                        btnVerificar.isEnabled = true
                        btnRecuperar.text = "REENVIAR CÓDIGO"
                        iniciarTemporizadorUnMinuto(tvTimer)

                        AlertaHelper.mostrarExito(
                            this,
                            "Código Enviado",
                            "Se envió un código de 6 dígitos a su correo. Su cuenta ha sido bloqueada temporalmente y tiene 60 segundos para ingresarlo."
                        )
                    } else {
                        AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo enviar el código."))
                    }
                },
                { _ ->
                    btnRecuperar.isEnabled = true
                    AlertaHelper.mostrarError(this, "Error de Red", "No fue posible conectar con el servidor AWS.")
                }
            )
            // PHPMailer SMTP puede tardar unos 3-5 segundos en responder
            request.retryPolicy = DefaultRetryPolicy(15000, 0, 1f)
            queue.add(request)
        }

        btnVerificar.setOnClickListener {
            val codigoIngresado = etCodigo.text.toString().trim()
            if (codigoIngresado.length != 6) {
                AlertaHelper.mostrarAdvertencia(this, "Código Incompleto", "Debe ingresar el código de 6 dígitos enviado a su correo.")
                return@setOnClickListener
            }
            if (!codigoVigente) {
                AlertaHelper.mostrarError(this, "Código Vencido", "Ha transcurrido más de 1 minuto. Presione 'REENVIAR CÓDIGO' para solicitar uno nuevo.")
                return@setOnClickListener
            }

            val url = Uri.parse(ApiConfig.URL_RECUPERAR_CONFIRMAR).buildUpon()
                .appendQueryParameter("email", emailActual)
                .appendQueryParameter("codigo", codigoIngresado)
                .appendQueryParameter("accion", "verificar")
                .build().toString()

            val req = JsonObjectRequest(Request.Method.GET, url, null,
                { response ->
                    when (response.optString("estado")) {
                        "ok" -> {
                            countDownTimer?.cancel()
                            AlertaHelper.mostrarExito(this, "Código Verificado", "Cree su nueva contraseña para reactivar su cuenta.") {
                                val intent = Intent(this, CrearClaveActivity::class.java)
                                intent.putExtra("USER_EMAIL", emailActual)
                                intent.putExtra("USER_CODE", codigoIngresado)
                                startActivity(intent)
                                finish()
                            }
                        }
                        "expirado" -> {
                            codigoVigente = false
                            AlertaHelper.mostrarError(this, "Código Expirado", response.optString("mensaje"))
                        }
                        else -> {
                            AlertaHelper.mostrarError(this, "Código Incorrecto", response.optString("mensaje", "El código no coincide."))
                        }
                    }
                },
                { _ ->
                    AlertaHelper.mostrarError(this, "Error", "Error de conexión al verificar el código.")
                }
            )
            queue.add(req)
        }
    }

    private fun iniciarTemporizadorUnMinuto(tvTimer: TextView) {
        countDownTimer?.cancel()
        codigoVigente = true
        countDownTimer = object : CountDownTimer(60000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                tvTimer.text = "${millisUntilFinished / 1000} Segundos"
            }

            override fun onFinish() {
                codigoVigente = false
                tvTimer.text = "0 Segundos (Código vencido)"
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
    }
}
