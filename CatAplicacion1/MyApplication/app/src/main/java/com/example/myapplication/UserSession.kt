package com.example.myapplication

object ApiConfig {
    // CAMBIA ESTA IP POR LA IP ELÁSTICA PÚBLICA DE TU INSTANCIA AWS EC2
    const val AWS_IP = "52.200.246.105"
    const val BASE_URL = "http://$AWS_IP"

    const val URL_LOGIN = "$BASE_URL/login.php"
    const val URL_REGISTRAR = "$BASE_URL/registrar.php"
    const val URL_LISTAR = "$BASE_URL/listar.php"
    const val URL_MOD_ELIM = "$BASE_URL/modificar_eliminar.php"
    const val URL_RECUPERAR_ENVIAR = "$BASE_URL/recuperar_enviar.php"
    const val URL_RECUPERAR_CONFIRMAR = "$BASE_URL/recuperar_confirmar.php"

    // API de sensores requerida por la pauta
    const val URL_SENSORES_PNK = "https://www.pnk.cl/muestra_datos.php"
}

data class Usuario(
    var id: Int,
    var nombres: String,
    var apellidos: String,
    var email: String,
    var clave: String,
    var estado: Int = 1,
    var sincronizado: Int = 1 // 1 = Sincronizado con MySQL, 0 = Pendiente en SQLite
)

data class OperacionPendiente(
    val idOp: Int,
    val uuidOp: String,
    val tipoAccion: String, // "INSERT", "UPDATE", "DELETE"
    val idUsuario: Int,
    val nombres: String,
    val apellidos: String,
    val email: String,
    val clave: String
)

object RepositorioUsuarios {
    var usuarioSeleccionado: Usuario? = null
}
