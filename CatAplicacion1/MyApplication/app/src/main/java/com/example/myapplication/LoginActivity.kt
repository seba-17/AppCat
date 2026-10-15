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
    private lateinit var datos: RequestQueue
    private lateinit var dbHelper: ConexionDbHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        SyncManager.iniciarMonitoreoRed(this)
        datos = Volley.newRequestQueue(this)
        dbHelper = ConexionDbHelper(this)

        val etUsuario = findViewById<EditText>(R.id.etUsuario)
        val etClave = findViewById<EditText>(R.id.etClave)
        val btnIngresar = findViewById<Button>(R.id.btnIngresar)
        val tvRegistrar = findViewById<TextView>(R.id.tvRegistrar)
        val tvOlvideClave = findViewById<TextView>(R.id.tvOlvideClave)

        btnIngresar.setOnClickListener {
            val user = etUsuario.text.toString().trim()
            val pass = etClave.text.toString().trim()

            if (user.isEmpty() || pass.isEmpty()) {
                AlertaHelper.mostrarAdvertencia(this, "Campos Vacíos", "Todos los campos son obligatorios.")
                return@setOnClickListener
            }
            if (!Validaciones.esEmailValido(user)) {
                AlertaHelper.mostrarError(this, "Formato Inválido", "Ingrese un correo electrónico válido.")
                return@setOnClickListener
            }

            btnIngresar.isEnabled = false

            if (SyncManager.hayInternet(this)) {
                consultarDatosAWS(user, pass, btnIngresar)
            } else {
                autenticarLocalSQLite(user, pass, btnIngresar)
            }
        }

        tvRegistrar.setOnClickListener {
            val intent = Intent(this, RegistroActivity::class.java)
            intent.putExtra("ORIGEN", "LOGIN")
            startActivity(intent)
        }

        tvOlvideClave.setOnClickListener {
            startActivity(Intent(this, RecuperarClaveActivity::class.java))
        }
    }

    private fun consultarDatosAWS(usu: String, pass: String, btn: Button) {
        val url = Uri.parse(ApiConfig.URL_LOGIN).buildUpon()
            .appendQueryParameter("usu", usu)
            .appendQueryParameter("pass", pass)
            .build().toString()

        val request = JsonObjectRequest(Request.Method.GET, url, null,
            { response ->
                btn.isEnabled = true
                when (response.optString("estado", "0")) {
                    "1" -> {
                        AlertaHelper.mostrarExito(this, "¡Bienvenido!", "Autenticación exitosa con MySQL AWS.") {
                            startActivity(Intent(this, MainActivity::class.java))
                            finish()
                        }
                    }
                    "bloqueado" -> {
                        AlertaHelper.mostrarError(
                            this,
                            "Cuenta Bloqueada",
                            response.optString("mensaje", "Su cuenta está bloqueada por recuperación de contraseña.")
                        )
                    }
                    else -> {
                        AlertaHelper.mostrarError(
                            this,
                            "Acceso Denegado",
                            response.optString("mensaje", "Credenciales incorrectas.")
                        )
                    }
                }
            },
            { _ ->
                btn.isEnabled = true
                autenticarLocalSQLite(usu, pass, btn)
            }
        )
        datos.add(request)
    }

    private fun autenticarLocalSQLite(usu: String, pass: String, btn: Button) {
        btn.isEnabled = true
        val usuariosLocales = dbHelper.obtenerUsuariosLocales()
        val encontrado = usuariosLocales.find { it.email.equals(usu, ignoreCase = true) }

        if (encontrado == null || encontrado.clave != pass) {
            AlertaHelper.mostrarError(this, "Modo Sin Conexión", "Credenciales incorrectas en la base de datos local SQLite.")
        } else if (encontrado.estado == 0) {
            AlertaHelper.mostrarError(this, "Cuenta Bloqueada", "Esta cuenta se encuentra bloqueada temporalmente.")
        } else {
            AlertaHelper.mostrarExito(
                this,
                "Modo Offline (SQLite)",
                "Sin conexión a Internet. Ingresando con datos locales almacenados en el teléfono."
            ) {
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
        }
    }
}
