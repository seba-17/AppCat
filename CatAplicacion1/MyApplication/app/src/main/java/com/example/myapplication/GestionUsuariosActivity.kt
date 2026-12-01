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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import org.json.JSONArray

class GestionUsuariosActivity : AppCompatActivity() {

    private lateinit var queue: RequestQueue
    private lateinit var etBuscar: EditText
    private lateinit var lvUsuarios: ListView
    private lateinit var adapter: UsuariosAdapter

    private val listaCompleta = mutableListOf<UsuarioCondominio>()
    private val listaFiltrada = mutableListOf<UsuarioCondominio>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!UserSession.esAdministrador()) {
            AlertaHelper.mostrarError(this, "Acceso Denegado", "Solo el Administrador del departamento puede gestionar usuarios.")
            finish()
            return
        }

        setContentView(R.layout.activity_gestion_usuarios)
        queue = Volley.newRequestQueue(this)

        findViewById<TextView>(R.id.tvSubtituloUsuariosDepto).text =
            "Residentes • ${UserSession.descripcionDepartamento()}"

        etBuscar = findViewById(R.id.etBuscarUsuario)
        lvUsuarios = findViewById(R.id.lvUsuariosDepto)

        adapter = UsuariosAdapter(listaFiltrada)
        lvUsuarios.adapter = adapter

        findViewById<Button>(R.id.btnAgregarUsuario).setOnClickListener {
            startActivity(Intent(this, RegistroUsuarioActivity::class.java))
        }

        etBuscar.addTextChangedListener { filtrarUsuarios() }

        lvUsuarios.setOnItemClickListener { _, _, position, _ ->
            RepositorioApp.usuarioSeleccionado = listaFiltrada[position]
            startActivity(Intent(this, ModificarUsuarioActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        cargarUsuariosAWS()
    }

    private fun cargarUsuariosAWS() {
        if (!NetworkUtils.hayInternet(this)) {
            AlertaHelper.mostrarAdvertencia(this, "Sin Conexión", "Conecte a Internet para listar usuarios desde AWS.")
            return
        }

        val url = Uri.parse(ApiConfig.URL_USUARIOS_LISTAR).buildUpon()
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
                                UsuarioCondominio(
                                    idUsuario = obj.optInt("id_usuario", 0),
                                    nombre = obj.optString("nombre", ""),
                                    email = obj.optString("email", ""),
                                    rol = obj.optString("rol", "OPERADOR").uppercase(),
                                    estado = obj.optString("estado", "ACTIVO").uppercase(),
                                    idDepartamento = obj.optInt("id_departamento", UserSession.idDepartamento),
                                    otrosDatos = obj.optString("otros_datos", "")
                                )
                            )
                        }
                        filtrarUsuarios()
                    } catch (e: Exception) {
                        AlertaHelper.mostrarError(this, "Error de Datos", "No se pudo interpretar el listado de usuarios.")
                    }
                }
            },
            { _ ->
                if (!isFinishing && !isDestroyed) {
                    AlertaHelper.mostrarError(this, "Error de Red", "No se pudo consultar usuarios en AWS.")
                }
            }
        )
        queue.add(req)
    }

    private fun filtrarUsuarios() {
        val q = Validaciones.normalizarTexto(etBuscar.text.toString().trim())
        listaFiltrada.clear()
        for (u in listaCompleta) {
            val texto = Validaciones.normalizarTexto("${u.nombre} ${u.email} ${u.rol} ${u.estado} ${u.otrosDatos}")
            if (q.isEmpty() || texto.contains(q)) {
                listaFiltrada.add(u)
            }
        }
        adapter.notifyDataSetChanged()
    }

    private inner class UsuariosAdapter(private val items: List<UsuarioCondominio>) : BaseAdapter() {
        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = items[position].idUsuario.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: LayoutInflater.from(this@GestionUsuariosActivity)
                .inflate(R.layout.item_usuario, parent, false)
            val u = items[position]

            val tvNombre = view.findViewById<TextView>(R.id.tvItemNombreUsuario)
            val tvEstado = view.findViewById<TextView>(R.id.tvItemEstadoUsuario)
            val tvEmail = view.findViewById<TextView>(R.id.tvItemEmailUsuario)
            val tvRolDatos = view.findViewById<TextView>(R.id.tvItemRolDatosUsuario)

            tvNombre.text = u.nombre
            tvEstado.text = u.estado
            val colorEstado = when (u.estado) {
                "ACTIVO" -> "#2E7D32"
                "BLOQUEADO" -> "#C62828"
                else -> "#607D8B"
            }
            tvEstado.setBackgroundColor(Color.parseColor(colorEstado))

            tvEmail.text = u.email
            val extra = if (u.otrosDatos.isNotBlank() && u.otrosDatos != "null") " | ${u.otrosDatos}" else ""
            tvRolDatos.text = "Rol: ${u.rol}$extra"

            return view
        }
    }
}
