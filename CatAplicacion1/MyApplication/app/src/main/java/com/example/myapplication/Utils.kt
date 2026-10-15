package com.example.myapplication

import android.content.Context
import cn.pedant.SweetAlert.SweetAlertDialog
import java.text.Normalizer
import java.util.regex.Pattern

object Validaciones {
    private val EMAIL_PATTERN = Pattern.compile(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[a-zA-Z]{2,6}$"
    )
    // Mínimo 8 caracteres, 1 mayúscula, 1 minúscula, 1 número y 1 carácter especial
    private val PASSWORD_PATTERN = Pattern.compile(
        "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!._\\-*])(?=\\S+$).{8,}$"
    )

    fun esEmailValido(email: String): Boolean = EMAIL_PATTERN.matcher(email).matches()
    fun esClaveRobusta(clave: String): Boolean = PASSWORD_PATTERN.matcher(clave).matches()
    fun soloLetras(texto: String): Boolean = texto.matches(Regex("^[a-zA-ZáéíóúÁÉÍÓÚñÑ ]+$"))

    // Elimina tildes/acentos y pasa a minúsculas para búsquedas insensibles (Criterio 4)
    fun normalizarTexto(texto: String): String {
        val normalizado = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
        return Regex("\\p{InCombiningDiacriticalMarks}+").replace(normalizado, "")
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
