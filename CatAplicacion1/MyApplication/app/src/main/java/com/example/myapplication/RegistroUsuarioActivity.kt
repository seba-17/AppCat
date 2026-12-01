package com.example.myapplication

import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

class RegistroUsuarioActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!UserSession.esAdministrador()) {
            AlertaHelper.mostrarError(this, "Acceso Denegado", "Solo el Administrador del departamento puede agregar usuarios.")
            finish()
            return
        }

        setContentView(R.layout.activity_registro_usuario)

        findViewById<TextView>(R.id.tvDeptoNuevoUsuario).text =
            "Rol: OPERADOR • ${UserSession.descripcionDepartamento()}"

        val etNombre = findViewById<EditText>(R.id.etRegNombre)
        val etEmail = findViewById<EditText>(R.id.etRegEmail)
        val etOtrosDatos = findViewById<EditText>(R.id.etRegOtrosDatos)
        val etClave = findViewById<EditText>(R.id.etRegClave)
        val etRepetir = findViewById<EditText>(R.id.etRegRepetir)
        val spEstado = findViewById<Spinner>(R.id.spRegEstadoUsuario)
        val btnGuardar = findViewById<Button>(R.id.btnRegGuardar)

        val estados = arrayOf("ACTIVO", "INACTIVO", "BLOQUEADO")
        spEstado.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, estados)

        val queue = Volley.newRequestQueue(this)

        btnGuardar.setOnClickListener {
            val nombre = etNombre.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val otros = etOtrosDatos.text.toString().trim()
            val clave = etClave.text.toString()
            val repetir = etRepetir.text.toString()
            val estado = spEstado.selectedItem.toString()

            if (nombre.isEmpty() || email.isEmpty() || clave.isEmpty() || repetir.isEmpty()) {
                AlertaHelper.mostrarAdvertencia(this, "Campos Vacíos", "Complete nombre, correo y contraseña.")
                return@setOnClickListener
            }
            if (!Validaciones.esEmailValido(email)) {
                AlertaHelper.mostrarError(this, "Email Inválido", "Ingrese un correo electrónico válido.")
                return@setOnClickListener
            }
            if (!Validaciones.esClaveValida(clave)) {
                AlertaHelper.mostrarError(this, "Contraseña Corta", "La contraseña debe tener al menos 6 caracteres.")
                return@setOnClickListener
            }
            if (clave != repetir) {
                AlertaHelper.mostrarError(this, "No Coinciden", "Las contraseñas ingresadas no coinciden.")
                return@setOnClickListener
            }
            if (!NetworkUtils.hayInternet(this)) {
                AlertaHelper.mostrarError(this, "Sin Conexión", "Se requiere acceso a Internet para guardar en AWS.")
                return@setOnClickListener
            }

            btnGuardar.isEnabled = false
            // Regla de negocio: exactamente 1 administrador por depto; nuevos residentes se crean como OPERADOR
            val url = Uri.parse(ApiConfig.URL_USUARIOS_GESTION).buildUpon()
                .appendQueryParameter("accion", "agregar")
                .appendQueryParameter("nombre", nombre)
                .appendQueryParameter("email", email)
                .appendQueryParameter("clave", clave)
                .appendQueryParameter("rol", "OPERADOR")
                .appendQueryParameter("estado", estado)
                .appendQueryParameter("otros_datos", otros)
                .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
                .build().toString()

            val req = JsonObjectRequest(
                Request.Method.GET, url, null,
                { response ->
                    btnGuardar.isEnabled = true
                    when (response.optString("estado").lowercase()) {
                        "ok" -> {
                            AlertaHelper.mostrarExito(this, "Usuario Agregado", "El residente fue registrado correctamente en AWS.") {
                                finish()
                            }
                        }
                        "duplicado" -> {
                            AlertaHelper.mostrarError(this, "Correo en Uso", response.optString("mensaje", "Ese correo ya está registrado."))
                        }
                        else -> {
                            AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo registrar el usuario."))
                        }
                    }
                },
                { _ ->
                    btnGuardar.isEnabled = true
                    AlertaHelper.mostrarError(this, "Error de Red", "No fue posible conectar con el servidor AWS.")
                }
            )
            queue.add(req)
        }
    }
}
