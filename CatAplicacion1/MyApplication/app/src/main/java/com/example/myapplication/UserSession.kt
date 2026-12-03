package com.example.myapplication

object ApiConfig {
    // IP pública de tu instancia AWS EC2
    const val AWS_IP = "34.231.226.146"
    const val BASE_URL = "http://$AWS_IP"

    // Endpoints de la API REST en AWS para el Control de Acceso Condominio IoT
    const val URL_LOGIN = "$BASE_URL/login.php"
    const val URL_USUARIOS_LISTAR = "$BASE_URL/usuarios_listar.php"
    const val URL_USUARIOS_GESTION = "$BASE_URL/usuarios_gestion.php"
    const val URL_SENSORES_LISTAR = "$BASE_URL/sensores_listar.php"
    const val URL_SENSORES_GESTION = "$BASE_URL/sensores_gestion.php"
    const val URL_BARRERA_ESTADO = "$BASE_URL/barrera_estado.php"
    const val URL_BARRERA_CONTROL = "$BASE_URL/barrera_control.php"
    const val URL_EVENTOS_LISTAR = "$BASE_URL/eventos_listar.php"
}

object UserSession {
    var idUsuario: Int = 0
    var nombre: String = ""
    var email: String = ""
    var rol: String = "OPERADOR" // "ADMIN" o "OPERADOR"
    var estado: String = "ACTIVO" // "ACTIVO", "INACTIVO", "BLOQUEADO"
    var idDepartamento: Int = 0
    var numeroDepto: String = ""
    var torre: String = ""
    var otrosDatos: String = ""

    fun esAdministrador(): Boolean {
        val r = rol.trim().uppercase()
        return r == "ADMIN" || r == "ADMINISTRADOR"
    }

    fun descripcionDepartamento(): String {
        val t = if (torre.isNotBlank()) "Torre $torre" else "Condominio"
        val n = if (numeroDepto.isNotBlank()) "Depto $numeroDepto" else "Depto #$idDepartamento"
        return "$t - $n"
    }

    fun cerrarSesion() {
        idUsuario = 0
        nombre = ""
        email = ""
        rol = "OPERADOR"
        estado = "ACTIVO"
        idDepartamento = 0
        numeroDepto = ""
        torre = ""
        otrosDatos = ""
    }
}

data class UsuarioCondominio(
    val idUsuario: Int,
    var nombre: String,
    var email: String,
    var rol: String, // "ADMIN" o "OPERADOR"
    var estado: String, // "ACTIVO", "INACTIVO", "BLOQUEADO"
    var idDepartamento: Int,
    var otrosDatos: String = ""
)

data class SensorRfid(
    val idSensor: Int,
    var codigoSensor: String, // UID / MAC RFID
    var estado: String, // "ACTIVO", "INACTIVO", "PERDIDO", "BLOQUEADO"
    var tipo: String, // "Tarjeta" o "Llavero"
    var idDepartamento: Int,
    var idUsuario: Int,
    var nombreUsuario: String,
    var fechaAlta: String,
    var fechaBaja: String = ""
)

data class EventoAcceso(
    val idEvento: Int,
    val idSensor: Int,
    val codigoSensor: String,
    val tipoSensor: String,
    val idUsuario: Int,
    val nombreUsuario: String,
    val tipoEvento: String, // ACCESO_VALIDO, ACCESO_RECHAZADO, APERTURA_MANUAL (APP), CIERRE_MANUAL (APP)
    val fechaHora: String,
    val resultado: String // PERMITIDO / DENEGADO
)

object RepositorioApp {
    var usuarioSeleccionado: UsuarioCondominio? = null
}
