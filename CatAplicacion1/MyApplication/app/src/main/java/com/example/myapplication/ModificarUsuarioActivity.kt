package com.example.myapplication

import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import cn.pedant.SweetAlert.SweetAlertDialog
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

class ModificarUsuarioActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!UserSession.esAdministrador()) {
            AlertaHelper.mostrarError(this, "Acceso Denegado", "Solo el Administrador puede modificar o eliminar usuarios.")
            finish()
            return
        }

        setContentView(R.layout.activity_modificar_usuario)

        val user = RepositorioApp.usuarioSeleccionado
        if (user == null) {
            finish()
            return
        }

        val tvRol = findViewById<TextView>(R.id.tvModRolUsuario)
        val etNombre = findViewById<EditText>(R.id.etModNombre)
        val etEmail = findViewById<EditText>(R.id.etModEmail)
        val etOtros = findViewById<EditText>(R.id.etModOtrosDatos)
        val spEstado = findViewById<Spinner>(R.id.spModEstadoUsuario)
        val btnModificar = findViewById<Button>(R.id.btnModificar)
        val btnEliminar = findViewById<Button>(R.id.btnEliminar)

        val estados = arrayOf("ACTIVO", "INACTIVO", "BLOQUEADO")
        spEstado.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, estados)

        tvRol.text = "Rol: ${user.rol} • ${UserSession.descripcionDepartamento()}"
        etNombre.setText(user.nombre)
        etEmail.setText(user.email)
        etOtros.setText(if (user.otrosDatos == "null") "" else user.otrosDatos)

        val idxEstado = estados.indexOf(user.estado.uppercase())
        if (idxEstado >= 0) spEstado.setSelection(idxEstado)

        val queue = Volley.newRequestQueue(this)

        btnModificar.setOnClickListener {
            val nombre = etNombre.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val otros = etOtros.text.toString().trim()
            val nuevoEstado = spEstado.selectedItem.toString()

            if (nombre.isEmpty() || email.isEmpty()) {
                AlertaHelper.mostrarAdvertencia(this, "Campos Obligatorios", "Nombre y correo no pueden quedar vacíos.")
                return@setOnClickListener
            }
            if (!Validaciones.esEmailValido(email)) {
                AlertaHelper.mostrarError(this, "Email Inválido", "Ingrese un formato de correo válido.")
                return@setOnClickListener
            }
            if (user.idUsuario == UserSession.idUsuario && nuevoEstado != "ACTIVO") {
                AlertaHelper.mostrarAdvertencia(this, "Acción No Permitida", "No puedes desactivar o bloquear tu propia cuenta de Administrador.")
                return@setOnClickListener
            }
            if (!NetworkUtils.hayInternet(this)) {
                AlertaHelper.mostrarError(this, "Sin Conexión", "Se requiere acceso a Internet para guardar cambios en AWS.")
                return@setOnClickListener
            }

            val url = Uri.parse(ApiConfig.URL_USUARIOS_GESTION).buildUpon()
                .appendQueryParameter("accion", "modificar")
                .appendQueryParameter("id_usuario", user.idUsuario.toString())
                .appendQueryParameter("nombre", nombre)
                .appendQueryParameter("email", email)
                .appendQueryParameter("otros_datos", otros)
                .appendQueryParameter("estado", nuevoEstado)
                .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
                .build().toString()

            val req = JsonObjectRequest(
                Request.Method.GET, url, null,
                { response ->
                    when (response.optString("estado").lowercase()) {
                        "ok" -> {
                            AlertaHelper.mostrarExito(this, "Usuario Actualizado", "Los datos y el estado del usuario fueron guardados en AWS.") {
                                finish()
                            }
                        }
                        "duplicado" -> {
                            AlertaHelper.mostrarError(this, "Correo en Uso", response.optString("mensaje", "Ese correo ya pertenece a otro usuario."))
                        }
                        else -> {
                            AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo actualizar el usuario."))
                        }
                    }
                },
                { _ ->
                    AlertaHelper.mostrarError(this, "Error de Red", "No se pudo conectar con AWS.")
                }
            )
            queue.add(req)
        }

        btnEliminar.setOnClickListener {
            if (user.idUsuario == UserSession.idUsuario) {
                AlertaHelper.mostrarAdvertencia(this, "Acción No Permitida", "No puedes eliminar tu propia cuenta de Administrador.")
                return@setOnClickListener
            }

            SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
                .setTitleText("¿Eliminar usuario?")
                .setContentText("Se eliminará a ${user.nombre} del departamento.")
                .setConfirmText("Sí, eliminar")
                .setCancelText("Cancelar")
                .setConfirmClickListener { dialog ->
                    dialog.dismissWithAnimation()
                    val url = Uri.parse(ApiConfig.URL_USUARIOS_GESTION).buildUpon()
                        .appendQueryParameter("accion", "eliminar")
                        .appendQueryParameter("id_usuario", user.idUsuario.toString())
                        .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
                        .build().toString()

                    val req = JsonObjectRequest(
                        Request.Method.GET, url, null,
                        { response ->
                            if (response.optString("estado").equals("ok", ignoreCase = true)) {
                                AlertaHelper.mostrarExito(this, "Usuario Eliminado", "El usuario fue eliminado de la base de datos.") {
                                    finish()
                                }
                            } else {
                                AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo eliminar el usuario."))
                            }
                        },
                        { _ ->
                            AlertaHelper.mostrarError(this, "Error de Red", "Error de conexión al intentar eliminar.")
                        }
                    )
                    queue.add(req)
                }
                .show()
        }
    }
}
