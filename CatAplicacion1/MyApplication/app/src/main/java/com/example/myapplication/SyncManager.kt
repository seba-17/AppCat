package com.example.myapplication

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley

object SyncManager {
    private var isSyncing = false
    private var callbackRegistrado = false
    var listenerCambioEstado: ((online: Boolean, pendientes: Int, mensaje: String) -> Unit)? = null

    fun hayInternet(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
               (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }

    fun iniciarMonitoreoRed(context: Context) {
        if (callbackRegistrado) return
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                Handler(Looper.getMainLooper()).post {
                    val db = ConexionDbHelper(appContext)
                    val pendientes = db.contarPendientes()
                    listenerCambioEstado?.invoke(true, pendientes, "Conexión a Internet restablecida")
                    if (pendientes > 0) {
                        Toast.makeText(appContext, "Internet detectado: Sincronizando $pendientes cambio(s) pendiente(s)...", Toast.LENGTH_SHORT).show()
                        sincronizarPendientes(appContext)
                    }
                }
            }

            override fun onLost(network: Network) {
                Handler(Looper.getMainLooper()).post {
                    val db = ConexionDbHelper(appContext)
                    val pendientes = db.contarPendientes()
                    Toast.makeText(appContext, "Sin acceso a Internet: Modo local SQLite activado.", Toast.LENGTH_LONG).show()
                    listenerCambioEstado?.invoke(false, pendientes, "Trabajando sin conexión (Modo Local SQLite)")
                }
            }
        })
        callbackRegistrado = true
    }

    fun sincronizarPendientes(context: Context, alTerminar: ((Boolean) -> Unit)? = null) {
        if (isSyncing || !hayInternet(context)) {
            alTerminar?.invoke(false)
            return
        }

        val db = ConexionDbHelper(context)
        val cola = db.obtenerOperacionesPendientes()
        if (cola.isEmpty()) {
            listenerCambioEstado?.invoke(true, 0, "Conectado a MySQL AWS - Todo sincronizado")
            alTerminar?.invoke(true)
            return
        }

        isSyncing = true
        val queue = Volley.newRequestQueue(context.applicationContext)
        procesarSiguienteOperacion(context.applicationContext, db, queue, cola, 0, alTerminar)
    }

    private fun procesarSiguienteOperacion(
        context: Context,
        db: ConexionDbHelper,
        queue: com.android.volley.RequestQueue,
        cola: List<OperacionPendiente>,
        index: Int,
        alTerminar: ((Boolean) -> Unit)?
    ) {
        if (index >= cola.size) {
            isSyncing = false
            val restantes = db.contarPendientes()
            if (restantes == 0) {
                Toast.makeText(context, "Sincronización automática con MySQL completada con éxito.", Toast.LENGTH_LONG).show()
                listenerCambioEstado?.invoke(true, 0, "Sincronización completada con éxito")
                alTerminar?.invoke(true)
            } else {
                listenerCambioEstado?.invoke(true, restantes, "Quedan $restantes cambios pendientes por sincronizar")
                alTerminar?.invoke(false)
            }
            return
        }

        val op = cola[index]
        val url = when (op.tipoAccion) {
            "INSERT" -> Uri.parse(ApiConfig.URL_REGISTRAR).buildUpon()
                .appendQueryParameter("nombres", op.nombres)
                .appendQueryParameter("apellidos", op.apellidos)
                .appendQueryParameter("email", op.email)
                .appendQueryParameter("clave", op.clave)
                .appendQueryParameter("uuid_op", op.uuidOp)
                .build().toString()

            "UPDATE" -> Uri.parse(ApiConfig.URL_MOD_ELIM).buildUpon()
                .appendQueryParameter("accion", "modificar")
                .appendQueryParameter("id", op.idUsuario.toString())
                .appendQueryParameter("nombres", op.nombres)
                .appendQueryParameter("apellidos", op.apellidos)
                .appendQueryParameter("email", op.email)
                .appendQueryParameter("uuid_op", op.uuidOp)
                .build().toString()

            "DELETE" -> Uri.parse(ApiConfig.URL_MOD_ELIM).buildUpon()
                .appendQueryParameter("accion", "eliminar")
                .appendQueryParameter("id", op.idUsuario.toString())
                .appendQueryParameter("uuid_op", op.uuidOp)
                .build().toString()

            else -> ""
        }

        val req = JsonObjectRequest(Request.Method.GET, url, null,
            { response ->
                val estado = response.optString("estado", "error")
                // Solo se marca como sincronizado tras confirmación del servidor (o si ya fue procesado/duplicado)
                if (estado == "ok" || estado == "duplicado") {
                    db.confirmarOperacionSincronizada(op.idOp, op.idUsuario)
                }
                procesarSiguienteOperacion(context, db, queue, cola, index + 1, alTerminar)
            },
            { _ ->
                // Si el envío falla, se conserva localmente en PENDIENTES_SYNC para reintentar después
                isSyncing = false
                val restantes = db.contarPendientes()
                listenerCambioEstado?.invoke(hayInternet(context), restantes, "Error de red al sincronizar ($restantes pendientes)")
                alTerminar?.invoke(false)
            }
        )
        queue.add(req)
    }
}
