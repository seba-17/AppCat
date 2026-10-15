package com.example.myapplication

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

class CrearClaveActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_crear_clave)

        val etNuevaClave = findViewById<EditText>(R.id.etNuevaClave)
        val etRepetirClave = findViewById<EditText>(R.id.etRepetirClave)
        val btnCrear = findViewById<Button>(R.id.btnCrearClave)

        val email = intent.getStringExtra("USER_EMAIL") ?: ""
        val codigo = intent.getStringExtra("USER_CODE") ?: ""
        val queue = Volley.newRequestQueue(this)

        btnCrear.setOnClickListener {
            val pass1 = etNuevaClave.text.toString()
            val pass2 = etRepetirClave.text.toString()

            if (pass1.isEmpty() || pass2.isEmpty()) {
                AlertaHelper.mostrarAdvertencia(this, "Campos Vacíos", "Debe completar ambos campos de contraseña.")
                return@setOnClickListener
            }
            if (!Validaciones.esClaveRobusta(pass1)) {
                AlertaHelper.mostrarError(
                    this,
                    "Contraseña Débil",
                    "Debe tener mín. 8 caracteres, 1 mayúscula, 1 minúscula, 1 número y 1 carácter especial."
                )
                return@setOnClickListener
            }
            if (pass1 != pass2) {
                AlertaHelper.mostrarError(this, "No coinciden", "Las contraseñas ingresadas no coinciden.")
                return@setOnClickListener
            }

            val url = Uri.parse(ApiConfig.URL_RECUPERAR_CONFIRMAR).buildUpon()
                .appendQueryParameter("email", email)
                .appendQueryParameter("codigo", codigo)
                .appendQueryParameter("accion", "cambiar")
                .appendQueryParameter("clave", pass1)
                .build().toString()

            val req = JsonObjectRequest(Request.Method.GET, url, null,
                { response ->
                    if (response.optString("estado") == "ok") {
                        AlertaHelper.mostrarExito(
                            this,
                            "¡Cuenta Reactivada!",
                            "Su nueva contraseña se guardó correctamente y su cuenta ha sido reactivada."
                        ) {
                            finish() // Regresa a Login para iniciar sesión con las nuevas credenciales
                        }
                    } else {
                        AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "El código expiró o ocurrió un error."))
                    }
                },
                { _ ->
                    AlertaHelper.mostrarError(this, "Error de Conexión", "No se pudo conectar con el servidor.")
                }
            )
            queue.add(req)
        }
    }
}
