package com.example.myapplication

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

class RegistroActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registro)

        val etNombres = findViewById<EditText>(R.id.etRegNombres)
        val etApellidos = findViewById<EditText>(R.id.etRegApellidos)
        val etEmail = findViewById<EditText>(R.id.etRegEmail)
        val etClave = findViewById<EditText>(R.id.etRegClave)
        val etRepetir = findViewById<EditText>(R.id.etRegRepetir)
        val btnRegistrar = findViewById<Button>(R.id.btnRegGuardar)

        val queue = Volley.newRequestQueue(this)
        val dbHelper = ConexionDbHelper(this)

        btnRegistrar.setOnClickListener {
            val nom = etNombres.text.toString().trim()
            val ape = etApellidos.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val pass = etClave.text.toString()
            val rep = etRepetir.text.toString()

            if (nom.isEmpty() || ape.isEmpty() || email.isEmpty() || pass.isEmpty() || rep.isEmpty()) {
                AlertaHelper.mostrarAdvertencia(this, "Campos Vacíos", "Todos los campos son obligatorios.")
                return@setOnClickListener
            }
            if (!Validaciones.soloLetras(nom) || !Validaciones.soloLetras(ape)) {
                AlertaHelper.mostrarError(this, "Formato Inválido", "Nombres y Apellidos solo admiten letras, espacios, tildes y ñ.")
                return@setOnClickListener
            }
            if (!Validaciones.esEmailValido(email)) {
                AlertaHelper.mostrarError(this, "Email Inválido", "Formato de correo electrónico no válido.")
                return@setOnClickListener
            }
            if (!Validaciones.esClaveRobusta(pass)) {
                AlertaHelper.mostrarError(
                    this,
                    "Contraseña Débil",
                    "La clave requiere mínimo 8 caracteres, 1 mayúscula, 1 minúscula, 1 número y 1 carácter especial."
                )
                return@setOnClickListener
            }
            if (pass != rep) {
                AlertaHelper.mostrarError(this, "Error", "Las contraseñas no coinciden.")
                return@setOnClickListener
            }

            if (SyncManager.hayInternet(this)) {
                btnRegistrar.isEnabled = false
                val url = Uri.parse(ApiConfig.URL_REGISTRAR).buildUpon()
                    .appendQueryParameter("nombres", nom)
                    .appendQueryParameter("apellidos", ape)
                    .appendQueryParameter("email", email)
                    .appendQueryParameter("clave", pass)
                    .build().toString()

                val req = JsonObjectRequest(Request.Method.GET, url, null,
                    { response ->
                        btnRegistrar.isEnabled = true
                        when (response.optString("estado")) {
                            "ok" -> {
                                // Guardar también en espejo local como sincronizado (1)
                                dbHelper.insertarLocal(nom, ape, email, pass, sincronizado = 1, encolarSync = false)
                                AlertaHelper.mostrarExito(this, "Registro Exitoso", "Usuario registrado correctamente en MySQL AWS.") {
                                    finish() // Retorna al menú correspondiente (Imagen 7 o Login)
                                }
                            }
                            "duplicado" -> {
                                AlertaHelper.mostrarError(
                                    this,
                                    "Usuario o Correo Duplicado",
                                    response.optString("mensaje", "El nombre de usuario o correo ya está asociado a una cuenta existente.")
                                )
                            }
                            else -> {
                                AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo registrar."))
                            }
                        }
                    },
                    { _ ->
                        btnRegistrar.isEnabled = true
                        guardarOfflineEnSQLite(dbHelper, nom, ape, email, pass)
                    }
                )
                queue.add(req)
            } else {
                guardarOfflineEnSQLite(dbHelper, nom, ape, email, pass)
            }
        }
    }

    private fun guardarOfflineEnSQLite(dbHelper: ConexionDbHelper, nom: String, ape: String, email: String, pass: String) {
        if (dbHelper.existeUsuarioDuplicadoLocal(nom, ape, email)) {
            AlertaHelper.mostrarError(this, "Registro Duplicado", "El nombre o correo ya existe en la base de datos local SQLite.")
            return
        }
        dbHelper.insertarLocal(nom, ape, email, pass, sincronizado = 0, encolarSync = true)
        AlertaHelper.mostrarExito(
            this,
            "Guardado sin Conexión (SQLite)",
            "Sin acceso a Internet. El usuario se guardó localmente y queda pendiente de sincronización automática con MySQL."
        ) {
            finish()
        }
    }
}
