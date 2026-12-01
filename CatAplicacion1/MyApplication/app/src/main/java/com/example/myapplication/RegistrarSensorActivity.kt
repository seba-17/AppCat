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
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import org.json.JSONArray

class RegistrarSensorActivity : AppCompatActivity() {

    private lateinit var queue: RequestQueue
    private lateinit var spUsuario: Spinner
    private val usuariosDepto = mutableListOf<UsuarioCondominio>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!UserSession.esAdministrador()) {
            AlertaHelper.mostrarError(this, "Acceso Denegado", "Solo el Administrador puede registrar nuevos sensores.")
            finish()
            return
        }

        setContentView(R.layout.activity_registrar_sensor)
        queue = Volley.newRequestQueue(this)

        findViewById<TextView>(R.id.tvDeptoNuevoSensor).text =
            "Departamento asociado: ${UserSession.descripcionDepartamento()}"

        val etCodigo = findViewById<EditText>(R.id.etCodigoSensor)
        val spTipo = findViewById<Spinner>(R.id.spTipoSensor)
        val spEstado = findViewById<Spinner>(R.id.spEstadoSensor)
        spUsuario = findViewById(R.id.spUsuarioSensor)
        val btnGuardar = findViewById<Button>(R.id.btnGuardarSensor)

        val tipos = arrayOf("Tarjeta", "Llavero")
        spTipo.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tipos)

        val estados = arrayOf("ACTIVO", "INACTIVO", "PERDIDO", "BLOQUEADO")
        spEstado.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, estados)

        cargarUsuariosDelDepartamento()

        btnGuardar.setOnClickListener {
            val codigo = etCodigo.text.toString().trim().uppercase()
            val tipo = spTipo.selectedItem.toString()
            val estado = spEstado.selectedItem.toString()

            if (codigo.isEmpty()) {
                AlertaHelper.mostrarAdvertencia(this, "Código Vacío", "Ingrese el código único MAC / UID del sensor RFID.")
                return@setOnClickListener
            }
            if (!Validaciones.esCodigoSensorValido(codigo)) {
                AlertaHelper.mostrarError(this, "Formato Inválido", "El código UID/MAC debe tener entre 4 y 32 caracteres alfanuméricos (puede incluir ':' o '-').")
                return@setOnClickListener
            }
            if (!NetworkUtils.hayInternet(this)) {
                AlertaHelper.mostrarError(this, "Sin Conexión", "Se requiere acceso a Internet para registrar el sensor en AWS.")
                return@setOnClickListener
            }

            val idUsuarioAsignado = if (usuariosDepto.isNotEmpty() && spUsuario.selectedItemPosition in usuariosDepto.indices) {
                usuariosDepto[spUsuario.selectedItemPosition].idUsuario
            } else {
                UserSession.idUsuario
            }

            btnGuardar.isEnabled = false
            val url = Uri.parse(ApiConfig.URL_SENSORES_GESTION).buildUpon()
                .appendQueryParameter("accion", "registrar")
                .appendQueryParameter("codigo_sensor", codigo)
                .appendQueryParameter("tipo", tipo)
                .appendQueryParameter("estado", estado)
                .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
                .appendQueryParameter("id_usuario", idUsuarioAsignado.toString())
                .appendQueryParameter("admin_id", UserSession.idUsuario.toString())
                .build().toString()

            val req = JsonObjectRequest(
                Request.Method.GET, url, null,
                { response ->
                    btnGuardar.isEnabled = true
                    when (response.optString("estado").lowercase()) {
                        "ok" -> {
                            AlertaHelper.mostrarExito(
                                this,
                                "Sensor Registrado",
                                "El sensor $tipo ($codigo) quedó registrado y asociado a ${UserSession.descripcionDepartamento()}."
                            ) {
                                finish()
                            }
                        }
                        "duplicado" -> {
                            AlertaHelper.mostrarError(this, "Sensor Duplicado", response.optString("mensaje", "Ese código UID/MAC ya se encuentra registrado."))
                        }
                        else -> {
                            AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo registrar el sensor."))
                        }
                    }
                },
                { _ ->
                    btnGuardar.isEnabled = true
                    AlertaHelper.mostrarError(this, "Error de Red", "No se pudo conectar con la API en AWS.")
                }
            )
            queue.add(req)
        }
    }

    private fun cargarUsuariosDelDepartamento() {
        // Por defecto incluir al admin actual por si falla o demora la carga
        usuariosDepto.clear()
        usuariosDepto.add(
            UsuarioCondominio(
                idUsuario = UserSession.idUsuario,
                nombre = "${UserSession.nombre} (Admin)",
                email = UserSession.email,
                rol = UserSession.rol,
                estado = UserSession.estado,
                idDepartamento = UserSession.idDepartamento
            )
        )
        actualizarSpinnerUsuarios()

        if (!NetworkUtils.hayInternet(this)) return

        val url = Uri.parse(ApiConfig.URL_USUARIOS_LISTAR).buildUpon()
            .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
            .build().toString()

        val req = StringRequest(
            Request.Method.GET, url,
            { response ->
                try {
                    val arr = JSONArray(response)
                    if (arr.length() > 0) {
                        usuariosDepto.clear()
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            usuariosDepto.add(
                                UsuarioCondominio(
                                    idUsuario = obj.optInt("id_usuario", 0),
                                    nombre = obj.optString("nombre", "Usuario"),
                                    email = obj.optString("email", ""),
                                    rol = obj.optString("rol", "OPERADOR"),
                                    estado = obj.optString("estado", "ACTIVO"),
                                    idDepartamento = obj.optInt("id_departamento", UserSession.idDepartamento),
                                    otrosDatos = obj.optString("otros_datos", "")
                                )
                            )
                        }
                        actualizarSpinnerUsuarios()
                    }
                } catch (_: Exception) { }
            },
            { _ -> }
        )
        queue.add(req)
    }

    private fun actualizarSpinnerUsuarios() {
        val etiquetas = usuariosDepto.map { "${it.nombre} (${it.rol})" }
        spUsuario.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, etiquetas)
    }
}
