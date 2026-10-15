package com.example.myapplication

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import cn.pedant.SweetAlert.SweetAlertDialog
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

class ModificarUsuarioActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_modificar_usuario)

        val etNom = findViewById<EditText>(R.id.etModNombres)
        val etApe = findViewById<EditText>(R.id.etModApellidos)
        val etEmail = findViewById<EditText>(R.id.etModEmail)
        val btnModificar = findViewById<Button>(R.id.btnModificar)
        val btnEliminar = findViewById<Button>(R.id.btnEliminar)

        val queue = Volley.newRequestQueue(this)
        val dbHelper = ConexionDbHelper(this)
        val user = RepositorioUsuarios.usuarioSeleccionado

        user?.let {
            etNom.setText(it.nombres)
            etApe.setText(it.apellidos)
            etEmail.setText(it.email)
        }

        btnModificar.setOnClickListener {
            val idUsu = user?.id ?: return@setOnClickListener
            val nom = etNom.text.toString().trim()
            val ape = etApe.text.toString().trim()
            val email = etEmail.text.toString().trim()

            if (nom.isEmpty() || ape.isEmpty() || email.isEmpty()) {
                AlertaHelper.mostrarAdvertencia(this, "Campos Obligatorios", "Ningún campo puede quedar vacío.")
                return@setOnClickListener
            }
            if (!Validaciones.soloLetras(nom) || !Validaciones.soloLetras(ape)) {
                AlertaHelper.mostrarError(this, "Formato Inválido", "Nombres y apellidos solo admiten letras, espacios, tildes y ñ.")
                return@setOnClickListener
            }
            if (!Validaciones.esEmailValido(email)) {
                AlertaHelper.mostrarError(this, "Email Inválido", "Ingrese un formato de correo válido.")
                return@setOnClickListener
            }

            if (SyncManager.hayInternet(this)) {
                val url = Uri.parse(ApiConfig.URL_MOD_ELIM).buildUpon()
                    .appendQueryParameter("accion", "modificar")
                    .appendQueryParameter("id", idUsu.toString())
                    .appendQueryParameter("nombres", nom)
                    .appendQueryParameter("apellidos", ape)
                    .appendQueryParameter("email", email)
                    .build().toString()

                val req = JsonObjectRequest(Request.Method.GET, url, null,
                    { response ->
                        when (response.optString("estado")) {
                            "ok" -> {
                                dbHelper.modificarLocal(idUsu, nom, ape, email, sincronizado = 1, encolarSync = false)
                                AlertaHelper.mostrarExito(this, "Actualizado", "Datos modificados correctamente en MySQL.") {
                                    finish()
                                }
                            }
                            "duplicado" -> {
                                AlertaHelper.mostrarError(this, "Correo en Uso", response.optString("mensaje"))
                            }
                            else -> {
                                AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo modificar."))
                            }
                        }
                    },
                    { _ ->
                        modificarOffline(dbHelper, idUsu, nom, ape, email)
                    }
                )
                queue.add(req)
            } else {
                modificarOffline(dbHelper, idUsu, nom, ape, email)
            }
        }

        btnEliminar.setOnClickListener {
            val idUsu = user?.id ?: return@setOnClickListener
            SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
                .setTitleText("¿Estás seguro?")
                .setContentText("Esta acción eliminará permanentemente al usuario.")
                .setCancelText("No")
                .setConfirmText("Sí, eliminar")
                .setCancelClickListener { dialog -> dialog.dismissWithAnimation() }
                .setConfirmClickListener { sDialog ->
                    sDialog.dismissWithAnimation()
                    if (SyncManager.hayInternet(this)) {
                        val url = Uri.parse(ApiConfig.URL_MOD_ELIM).buildUpon()
                            .appendQueryParameter("accion", "eliminar")
                            .appendQueryParameter("id", idUsu.toString())
                            .build().toString()

                        val req = JsonObjectRequest(Request.Method.GET, url, null,
                            { response ->
                                if (response.optString("estado") == "ok") {
                                    dbHelper.eliminarLocal(idUsu, encolarSync = false)
                                    AlertaHelper.mostrarExito(this, "Eliminado", "El usuario fue eliminado de MySQL.") {
                                        finish()
                                    }
                                } else {
                                    AlertaHelper.mostrarError(this, "Error", "No se pudo eliminar en el servidor.")
                                }
                            },
                            { _ ->
                                eliminarOffline(dbHelper, idUsu)
                            }
                        )
                        queue.add(req)
                    } else {
                        eliminarOffline(dbHelper, idUsu)
                    }
                }
                .show()
        }
    }

    private fun modificarOffline(dbHelper: ConexionDbHelper, idUsu: Int, nom: String, ape: String, email: String) {
        if (dbHelper.existeUsuarioDuplicadoLocal(nom, ape, email, excluirId = idUsu)) {
            AlertaHelper.mostrarError(this, "Correo Duplicado", "El correo ya pertenece a otro usuario registrado localmente.")
            return
        }
        dbHelper.modificarLocal(idUsu, nom, ape, email, sincronizado = 0, encolarSync = true)
        AlertaHelper.mostrarExito(
            this,
            "Modificado en SQLite (Offline)",
            "Cambio guardado localmente y marcado como pendiente de sincronización."
        ) {
            finish()
        }
    }

    private fun eliminarOffline(dbHelper: ConexionDbHelper, idUsu: Int) {
        dbHelper.eliminarLocal(idUsu, encolarSync = true)
        AlertaHelper.mostrarExito(
            this,
            "Eliminado en SQLite (Offline)",
            "El registro se eliminó localmente y se sincronizará con MySQL al recuperar conexión."
        ) {
            finish()
        }
    }
}
