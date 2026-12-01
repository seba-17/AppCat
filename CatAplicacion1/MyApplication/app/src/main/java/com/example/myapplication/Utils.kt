package com.example.myapplication

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import cn.pedant.SweetAlert.SweetAlertDialog
import java.text.Normalizer
import java.util.regex.Pattern

object Validaciones {
    private val EMAIL_PATTERN = Pattern.compile(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[a-zA-Z]{2,6}$"
    )
    private val CODIGO_RFID_PATTERN = Pattern.compile("^[A-Za-z0-9:\\-_]{4,32}$")

    fun esEmailValido(email: String): Boolean = EMAIL_PATTERN.matcher(email).matches()

    fun esClaveValida(clave: String): Boolean = clave.length >= 6

    fun esCodigoSensorValido(codigo: String): Boolean = CODIGO_RFID_PATTERN.matcher(codigo.trim()).matches()

    fun normalizarTexto(texto: String): String {
        val normalizado = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
        return Regex("\\p{InCombiningDiacriticalMarks}+").replace(normalizado, "")
    }
}

object NetworkUtils {
    fun hayInternet(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }
}

object AlertaHelper {
    fun mostrarError(context: Context, titulo: String, mensaje: String) {
        SweetAlertDialog(context, SweetAlertDialog.ERROR_TYPE)
            .setTitleText(titulo)
            .setContentText(mensaje)
            .setConfirmText("Cerrar")
            .show()
    }

    fun mostrarExito(context: Context, titulo: String, mensaje: String, onAceptar: (() -> Unit)? = null) {
        val dialog = SweetAlertDialog(context, SweetAlertDialog.SUCCESS_TYPE)
            .setTitleText(titulo)
            .setContentText(mensaje)
            .setConfirmText("Aceptar")
        dialog.setConfirmClickListener {
            it.dismissWithAnimation()
            onAceptar?.invoke()
        }
        dialog.show()
    }

    fun mostrarAdvertencia(context: Context, titulo: String, mensaje: String) {
        SweetAlertDialog(context, SweetAlertDialog.WARNING_TYPE)
            .setTitleText(titulo)
            .setContentText(mensaje)
            .setConfirmText("Entiendo")
            .show()
    }
}
