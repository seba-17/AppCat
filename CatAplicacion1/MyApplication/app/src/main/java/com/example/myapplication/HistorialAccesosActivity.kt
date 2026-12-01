package com.example.myapplication

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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

class HistorialAccesosActivity : AppCompatActivity() {

    private lateinit var queue: RequestQueue
    private lateinit var etBuscar: EditText
    private lateinit var tvEstadoCarga: TextView
    private lateinit var lvHistorial: ListView
    private lateinit var adapter: EventosAdapter

    private val listaCompleta = mutableListOf<EventoAcceso>()
    private val listaFiltrada = mutableListOf<EventoAcceso>()
    private var filtroResultado: String = "TODOS"

    private val handler = Handler(Looper.getMainLooper())
    private val autoRefreshRunnable = object : Runnable {
        override fun run() {
            cargarEventosAWS()
            handler.postDelayed(this, 5000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_historial_accesos)

        queue = Volley.newRequestQueue(this)

        findViewById<TextView>(R.id.tvInfoDeptoHistorial).text =
            "Accesos registrados • ${UserSession.descripcionDepartamento()}"

        etBuscar = findViewById(R.id.etBuscarEvento)
        tvEstadoCarga = findViewById(R.id.tvEstadoCargaHistorial)
        lvHistorial = findViewById(R.id.lvHistorialEventos)

        adapter = EventosAdapter(listaFiltrada)
        lvHistorial.adapter = adapter

        etBuscar.addTextChangedListener { aplicarFiltros() }

        findViewById<Button>(R.id.btnFiltroTodos).setOnClickListener {
            filtroResultado = "TODOS"
            aplicarFiltros()
        }
        findViewById<Button>(R.id.btnFiltroPermitidos).setOnClickListener {
            filtroResultado = "PERMITIDO"
            aplicarFiltros()
        }
        findViewById<Button>(R.id.btnFiltroDenegados).setOnClickListener {
            filtroResultado = "DENEGADO"
            aplicarFiltros()
        }
        findViewById<Button>(R.id.btnRefrescarHistorial).setOnClickListener {
            cargarEventosAWS()
        }
    }

    private fun cargarEventosAWS() {
        if (!NetworkUtils.hayInternet(this)) {
            tvEstadoCarga.text = "🔴 Sin conexión a Internet"
            return
        }

        val url = Uri.parse(ApiConfig.URL_EVENTOS_LISTAR).buildUpon()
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
                                EventoAcceso(
                                    idEvento = obj.optInt("id_evento", 0),
                                    idSensor = obj.optInt("id_sensor", 0),
                                    codigoSensor = obj.optString("codigo_sensor", "App Móvil"),
                                    tipoSensor = obj.optString("tipo_sensor", "Sistema"),
                                    idUsuario = obj.optInt("id_usuario", 0),
                                    nombreUsuario = obj.optString("nombre_usuario", "Desconocido"),
                                    tipoEvento = obj.optString("tipo_evento", "EVENTO"),
                                    fechaHora = obj.optString("fecha_hora", "--"),
                                    resultado = obj.optString("resultado", "DENEGADO").uppercase()
                                )
                            )
                        }
                        aplicarFiltros()
                        tvEstadoCarga.text = "🟢 ${listaCompleta.size} evento(s) sincronizado(s) desde AWS"
                    } catch (e: Exception) {
                        tvEstadoCarga.text = "⚠️ No se pudo interpretar la lista de eventos"
                    }
                }
            },
            { _ ->
                if (!isFinishing && !isDestroyed) {
                    tvEstadoCarga.text = "🔴 Error al consultar historial en AWS"
                }
            }
        )
        queue.add(req)
    }

    private fun aplicarFiltros() {
        val q = Validaciones.normalizarTexto(etBuscar.text.toString().trim())
        listaFiltrada.clear()

        for (ev in listaCompleta) {
            val coincideResultado = (filtroResultado == "TODOS" || ev.resultado == filtroResultado)
            val textoBuscable = Validaciones.normalizarTexto(
                "${ev.nombreUsuario} ${ev.codigoSensor} ${ev.tipoEvento} ${ev.fechaHora} ${ev.resultado}"
            )
            val coincideTexto = q.isEmpty() || textoBuscable.contains(q)
            if (coincideResultado && coincideTexto) {
                listaFiltrada.add(ev)
            }
        }
        adapter.notifyDataSetChanged()
    }

    override fun onResume() {
        super.onResume()
        handler.post(autoRefreshRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(autoRefreshRunnable)
    }

    private inner class EventosAdapter(private val items: List<EventoAcceso>) : BaseAdapter() {
        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = items[position].idEvento.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: LayoutInflater.from(this@HistorialAccesosActivity)
                .inflate(R.layout.item_evento_acceso, parent, false)
            val ev = items[position]

            val tvTipo = view.findViewById<TextView>(R.id.tvItemTipoEvento)
            val tvResultado = view.findViewById<TextView>(R.id.tvItemResultado)
            val tvUsuario = view.findViewById<TextView>(R.id.tvItemUsuarioEvento)
            val tvSensor = view.findViewById<TextView>(R.id.tvItemSensorEvento)
            val tvFecha = view.findViewById<TextView>(R.id.tvItemFechaEvento)

            tvTipo.text = ev.tipoEvento
            tvResultado.text = ev.resultado
            if (ev.resultado == "PERMITIDO") {
                tvResultado.setBackgroundColor(Color.parseColor("#2E7D32"))
            } else {
                tvResultado.setBackgroundColor(Color.parseColor("#C62828"))
            }

            tvUsuario.text = "Usuario: ${ev.nombreUsuario}"
            tvSensor.text = "Dispositivo: ${ev.tipoSensor} (${ev.codigoSensor})"
            tvFecha.text = "Fecha/Hora: ${ev.fechaHora}"

            return view
        }
    }
}
