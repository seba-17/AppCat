package com.example.myapplication

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

class LoginActivity : AppCompatActivity() {
    private lateinit var queue: RequestQueue

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        queue = Volley.newRequestQueue(this)

        val etUsuario = findViewById<EditText>(R.id.etUsuario)
        val etClave = findViewById<EditText>(R.id.etClave)
        val btnIngresar = findViewById<Button>(R.id.btnIngresar)
        val tvEstadoServidor = findViewById<TextView>(R.id.tvEstadoServidorLogin)

        tvEstadoServidor.text = if (NetworkUtils.hayInternet(this)) {
            "🟢 Servidor AWS: ${ApiConfig.AWS_IP}"
        } else {
            "🔴 Sin conexión a Internet"
        }

        btnIngresar.setOnClickListener {
            val email = etUsuario.text.toString().trim()
            val pass = etClave.text.toString().trim()

            if (email.isEmpty() || pass.isEmpty()) {
                AlertaHelper.mostrarAdvertencia(this, "Campos Vacíos", "Ingrese su correo y contraseña.")
                return@setOnClickListener
            }
            if (!Validaciones.esEmailValido(email)) {
                AlertaHelper.mostrarError(this, "Formato Inválido", "Ingrese un correo electrónico válido.")
                return@setOnClickListener
            }
            if (!NetworkUtils.hayInternet(this)) {
                AlertaHelper.mostrarError(this, "Sin Conexión", "Se requiere conexión a Internet para autenticarse con AWS.")
                return@setOnClickListener
            }

            btnIngresar.isEnabled = false
            autenticarEnAWS(email, pass, btnIngresar)
        }
    }

    private fun autenticarEnAWS(email: String, pass: String, btn: Button) {
        val url = Uri.parse(ApiConfig.URL_LOGIN).buildUpon()
            .appendQueryParameter("email", email)
            .appendQueryParameter("pass", pass)
            .build().toString()

        val request = JsonObjectRequest(
            Request.Method.GET, url, null,
            { response ->
                btn.isEnabled = true
                val estadoResp = response.optString("estado", "error").lowercase()
                if (estadoResp == "ok" || estadoResp == "1") {
                    val estadoUsu = response.optString("estado_usuario", "ACTIVO").uppercase()
                    if (estadoUsu != "ACTIVO") {
                        AlertaHelper.mostrarError(
                            this,
                            "Usuario $estadoUsu",
                            "Su cuenta se encuentra en estado $estadoUsu. Contacte al administrador de su departamento."
                        )
                    } else {
                        UserSession.idUsuario = response.optInt("id_usuario", 0)
                        UserSession.nombre = response.optString("nombre", email)
                        UserSession.email = response.optString("email", email)
                        UserSession.rol = response.optString("rol", "OPERADOR").uppercase()
                        UserSession.estado = estadoUsu
                        UserSession.idDepartamento = response.optInt("id_departamento", 0)
                        UserSession.numeroDepto = response.optString("numero_depto", "")
                        UserSession.torre = response.optString("torre", "")
                        UserSession.otrosDatos = response.optString("otros_datos", "")

                        val etiquetaRol = if (UserSession.esAdministrador()) "Administrador" else "Operador"
                        AlertaHelper.mostrarExito(
                            this,
                            "¡Bienvenido!",
                            "Ingreso exitoso como $etiquetaRol (${UserSession.descripcionDepartamento()})."
                        ) {
                            startActivity(Intent(this, MainActivity::class.java))
                            finish()
                        }
                    }
                } else {
                    AlertaHelper.mostrarError(
                        this,
                        "Acceso Denegado",
                        response.optString("mensaje", "Correo o contraseña incorrectos.")
                    )
                }
            },
            { _ ->
                btn.isEnabled = true
                AlertaHelper.mostrarError(
                    this,
                    "Error de Conexión",
                    "No se pudo conectar con la API en AWS (${ApiConfig.AWS_IP})."
                )
            }
        )
        queue.add(request)
    }
}
