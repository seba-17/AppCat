package com.example.myapplication

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import cn.pedant.SweetAlert.SweetAlertDialog
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import org.json.JSONArray

class GestionSensoresActivity : AppCompatActivity() {

    private lateinit var queue: RequestQueue
    private lateinit var etBuscar: EditText
    private lateinit var lvSensores: ListView
    private lateinit var adapter: SensoresAdapter

    private val listaCompleta = mutableListOf<SensorRfid>()
    private val listaFiltrada = mutableListOf<SensorRfid>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!UserSession.esAdministrador()) {
            AlertaHelper.mostrarError(this, "Acceso Denegado", "Solo el Administrador del departamento puede gestionar sensores RFID.")
            finish()
            return
        }

        setContentView(R.layout.activity_gestion_sensores)
        queue = Volley.newRequestQueue(this)

        findViewById<TextView>(R.id.tvSubtituloSensoresDepto).text =
            "Tarjetas y Llaveros • ${UserSession.descripcionDepartamento()}"

        etBuscar = findViewById(R.id.etBuscarSensor)
        lvSensores = findViewById(R.id.lvSensoresRfid)

        adapter = SensoresAdapter(listaFiltrada)
        lvSensores.adapter = adapter

        findViewById<Button>(R.id.btnAbrirRegistrarSensor).setOnClickListener {
            startActivity(Intent(this, RegistrarSensorActivity::class.java))
        }

        etBuscar.addTextChangedListener { filtrarSensores() }

        lvSensores.setOnItemClickListener { _, _, position, _ ->
            mostrarOpcionesSensor(listaFiltrada[position])
        }
    }

    override fun onResume() {
        super.onResume()
        cargarSensoresAWS()
    }

    private fun cargarSensoresAWS() {
        if (!NetworkUtils.hayInternet(this)) {
            AlertaHelper.mostrarAdvertencia(this, "Sin Conexión", "Conecte a Internet para ver y administrar los sensores en AWS.")
            return
        }

        val url = Uri.parse(ApiConfig.URL_SENSORES_LISTAR).buildUpon()
            .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
            .build().toString()

        val req = StringRequest(
            Request.Method.GET, url,
            { response ->
                if (!isFinishing && !isDestroyed) {
                    try {
                        val arr = JSONArray(response)
                        listaCompleta.clear()
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            listaCompleta.add(
                                SensorRfid(
                                    idSensor = obj.optInt("id_sensor", 0),
                                    codigoSensor = obj.optString("codigo_sensor", ""),
                                    estado = obj.optString("estado", "INACTIVO").uppercase(),
                                    tipo = obj.optString("tipo", "Tarjeta"),
                                    idDepartamento = obj.optInt("id_departamento", UserSession.idDepartamento),
                                    idUsuario = obj.optInt("id_usuario", 0),
                                    nombreUsuario = obj.optString("nombre_usuario", "Residente"),
                                    fechaAlta = obj.optString("fecha_alta", "--"),
                                    fechaBaja = obj.optString("fecha_baja", "")
                                )
                            )
                        }
                        filtrarSensores()
                    } catch (e: Exception) {
                        AlertaHelper.mostrarError(this, "Error de Datos", "No se pudo leer la lista de sensores desde AWS.")
                    }
                }
            },
            { _ ->
                if (!isFinishing && !isDestroyed) {
                    AlertaHelper.mostrarError(this, "Error de Red", "No se pudo conectar con AWS para listar sensores.")
                }
            }
        )
        queue.add(req)
    }

    private fun filtrarSensores() {
        val q = Validaciones.normalizarTexto(etBuscar.text.toString().trim())
        listaFiltrada.clear()
        for (s in listaCompleta) {
            val texto = Validaciones.normalizarTexto("${s.codigoSensor} ${s.tipo} ${s.estado} ${s.nombreUsuario}")
            if (q.isEmpty() || texto.contains(q)) {
                listaFiltrada.add(s)
            }
        }
        adapter.notifyDataSetChanged()
    }

    private fun mostrarOpcionesSensor(sensor: SensorRfid) {
        val opciones = arrayOf(
            "✅ Activar sensor (ACTIVO)",
            "⏸ Desactivar sensor (INACTIVO)",
            "⚠️ Marcar como PERDIDO",
            "⛔ Marcar como BLOQUEADO",
            "🗑️ Eliminar sensor"
        )

        AlertDialog.Builder(this)
            .setTitle("${sensor.tipo}: ${sensor.codigoSensor}")
            .setItems(opciones) { _, which ->
                when (which) {
                    0 -> cambiarEstadoSensor(sensor, "ACTIVO")
                    1 -> cambiarEstadoSensor(sensor, "INACTIVO")
                    2 -> cambiarEstadoSensor(sensor, "PERDIDO")
                    3 -> cambiarEstadoSensor(sensor, "BLOQUEADO")
                    4 -> confirmarEliminarSensor(sensor)
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun cambiarEstadoSensor(sensor: SensorRfid, nuevoEstado: String) {
        val url = Uri.parse(ApiConfig.URL_SENSORES_GESTION).buildUpon()
            .appendQueryParameter("accion", "cambiar_estado")
            .appendQueryParameter("id_sensor", sensor.idSensor.toString())
            .appendQueryParameter("estado", nuevoEstado)
            .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
            .appendQueryParameter("admin_id", UserSession.idUsuario.toString())
            .build().toString()

        val req = JsonObjectRequest(
            Request.Method.GET, url, null,
            { response ->
                if (response.optString("estado").equals("ok", ignoreCase = true)) {
                    AlertaHelper.mostrarExito(
                        this,
                        "Estado Actualizado",
                        "El sensor ${sensor.codigoSensor} ahora está en estado $nuevoEstado en AWS."
                    ) {
                        cargarSensoresAWS()
                    }
                } else {
                    AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo actualizar el sensor."))
                }
            },
            { _ ->
                AlertaHelper.mostrarError(this, "Error de Conexión", "No se pudo comunicar el cambio al servidor AWS.")
            }
        )
        queue.add(req)
    }

    private fun confirmarEliminarSensor(sensor: SensorRfid) {
        SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
            .setTitleText("¿Eliminar sensor?")
            .setContentText("Se eliminará el dispositivo ${sensor.codigoSensor} (${sensor.tipo}) de la base de datos.")
            .setConfirmText("Sí, eliminar")
            .setCancelText("Cancelar")
            .setConfirmClickListener { dialog ->
                dialog.dismissWithAnimation()
                val url = Uri.parse(ApiConfig.URL_SENSORES_GESTION).buildUpon()
                    .appendQueryParameter("accion", "eliminar")
                    .appendQueryParameter("id_sensor", sensor.idSensor.toString())
                    .appendQueryParameter("id_departamento", UserSession.idDepartamento.toString())
                    .appendQueryParameter("admin_id", UserSession.idUsuario.toString())
                    .build().toString()

                val req = JsonObjectRequest(
                    Request.Method.GET, url, null,
                    { response ->
                        if (response.optString("estado").equals("ok", ignoreCase = true)) {
                            AlertaHelper.mostrarExito(this, "Sensor Eliminado", "El sensor fue eliminado correctamente.") {
                                cargarSensoresAWS()
                            }
                        } else {
                            AlertaHelper.mostrarError(this, "Error", response.optString("mensaje", "No se pudo eliminar el sensor."))
                        }
                    },
                    { _ ->
                        AlertaHelper.mostrarError(this, "Error de Red", "Error al intentar eliminar en AWS.")
                    }
                )
                queue.add(req)
            }
            .show()
    }

    private inner class SensoresAdapter(private val items: List<SensorRfid>) : BaseAdapter() {
        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = items[position].idSensor.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: LayoutInflater.from(this@GestionSensoresActivity)
                .inflate(R.layout.item_sensor_rfid, parent, false)
            val s = items[position]

            val tvCodigo = view.findViewById<TextView>(R.id.tvItemCodigoSensor)
            val tvEstado = view.findViewById<TextView>(R.id.tvItemEstadoSensor)
            val tvTipoUsu = view.findViewById<TextView>(R.id.tvItemTipoUsuarioSensor)
            val tvFechas = view.findViewById<TextView>(R.id.tvItemFechasSensor)

            tvCodigo.text = "UID/MAC: ${s.codigoSensor}"
            tvEstado.text = s.estado
            val colorEstado = when (s.estado) {
                "ACTIVO" -> "#2E7D32"
                "PERDIDO" -> "#EF6C00"
                "BLOQUEADO" -> "#C62828"
                else -> "#607D8B"
            }
            tvEstado.setBackgroundColor(Color.parseColor(colorEstado))

            tvTipoUsu.text = "Tipo: ${s.tipo}  |  Usuario: ${s.nombreUsuario}"
            tvFechas.text = if (s.fechaBaja.isNotBlank() && s.fechaBaja != "null") {
                "Alta: ${s.fechaAlta}  |  Baja: ${s.fechaBaja}"
            } else {
                "Fecha de alta: ${s.fechaAlta}"
            }

            return view
        }
    }
}
