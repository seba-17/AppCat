package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import org.json.JSONArray

class ListarUsuariosActivity : AppCompatActivity() {
    private lateinit var adapter: ArrayAdapter<String>
    private lateinit var listView: ListView
    private lateinit var etBuscar: EditText
    private lateinit var queue: RequestQueue
    private lateinit var dbHelper: ConexionDbHelper

    private var listaCompleta = mutableListOf<Usuario>()
    private var usuariosFiltrados = mutableListOf<Usuario>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_listar_usuarios)

        queue = Volley.newRequestQueue(this)
        dbHelper = ConexionDbHelper(this)

        etBuscar = findViewById(R.id.etBuscar)
        listView = findViewById(R.id.lvUsuarios)

        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        listView.adapter = adapter

        etBuscar.addTextChangedListener { text ->
            filtrarUsuarios(text.toString())
        }

        listView.setOnItemClickListener { _, _, position, _ ->
            RepositorioUsuarios.usuarioSeleccionado = usuariosFiltrados[position]
            startActivity(Intent(this, ModificarUsuarioActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (SyncManager.hayInternet(this)) {
            if (dbHelper.contarPendientes() > 0) {
                SyncManager.sincronizarPendientes(this) {
                    cargarDesdeMySQL()
                }
            } else {
                cargarDesdeMySQL()
            }
        } else {
            Toast.makeText(this, "Modo Sin Conexión: Mostrando registros locales de SQLite", Toast.LENGTH_SHORT).show()
            cargarDesdeSQLite()
        }
    }

    private fun cargarDesdeMySQL() {
        val request = StringRequest(Request.Method.GET, ApiConfig.URL_LISTAR,
            { response ->
                try {
                    val jsonArray = JSONArray(response)
                    val tempLista = mutableListOf<Usuario>()
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        tempLista.add(
                            Usuario(
                                id = obj.optInt("IdUsu", 0),
                                nombres = obj.optString("Nombres", ""),
                                apellidos = obj.optString("Apellidos", ""),
                                email = obj.optString("Email", ""),
                                clave = obj.optString("Clave", ""),
                                estado = obj.optInt("Estado", 1),
                                sincronizado = 1
                            )
                        )
                    }
                    dbHelper.actualizarEspejoDesdeMySQL(tempLista)
                    listaCompleta.clear()
                    listaCompleta.addAll(tempLista)
                    filtrarUsuarios(etBuscar.text.toString())
                } catch (e: Exception) {
                    cargarDesdeSQLite()
                }
            },
            { _ ->
                cargarDesdeSQLite()
            }
        )
        queue.add(request)
    }

    private fun cargarDesdeSQLite() {
        listaCompleta.clear()
        listaCompleta.addAll(dbHelper.obtenerUsuariosLocales())
        filtrarUsuarios(etBuscar.text.toString())
    }

    private fun filtrarUsuarios(query: String) {
        val qNormalizada = Validaciones.normalizarTexto(query.trim())
        usuariosFiltrados.clear()

        if (qNormalizada.isEmpty()) {
            usuariosFiltrados.addAll(listaCompleta)
        } else {
            usuariosFiltrados.addAll(
                listaCompleta.filter { u ->
                    val nomNorm = Validaciones.normalizarTexto(u.nombres)
                    val apeNorm = Validaciones.normalizarTexto(u.apellidos)
                    val completoNorm = "$nomNorm $apeNorm"
                    nomNorm.contains(qNormalizada) || apeNorm.contains(qNormalizada) || completoNorm.contains(qNormalizada)
                }
            )
        }

        adapter.clear()
        adapter.addAll(
            usuariosFiltrados.map { u ->
                val badge = if (u.sincronizado == 0) " [Pendiente Sync]" else ""
                "${u.id} ${u.nombres} ${u.apellidos}\n${u.email}$badge"
            }
        )
        adapter.notifyDataSetChanged()
    }
}
