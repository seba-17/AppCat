package com.example.myapplication

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

class ConexionDbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        val sqlUsuarios = """
            CREATE TABLE USUARIOS (
                ID INTEGER PRIMARY KEY AUTOINCREMENT,
                NOMBRE TEXT,
                APELLIDO TEXT,
                EMAIL TEXT UNIQUE,
                CLAVE TEXT,
                ESTADO INTEGER DEFAULT 1,
                SINCRONIZADO INTEGER DEFAULT 1
            )
        """.trimIndent()

        val sqlPendientes = """
            CREATE TABLE PENDIENTES_SYNC (
                ID_OP INTEGER PRIMARY KEY AUTOINCREMENT,
                UUID_OP TEXT UNIQUE,
                TIPO_ACCION TEXT,
                ID_USUARIO INTEGER,
                NOMBRE TEXT,
                APELLIDO TEXT,
                EMAIL TEXT,
                CLAVE TEXT
            )
        """.trimIndent()

        db.execSQL(sqlUsuarios)
        db.execSQL(sqlPendientes)

        // Usuario local por defecto para pruebas sin conexión inicial
        db.execSQL("INSERT INTO USUARIOS (ID, NOMBRE, APELLIDO, EMAIL, CLAVE, ESTADO, SINCRONIZADO) VALUES (1, 'Jorge Luis', 'Cortés Gallardo', 'jorge@inacap.cl', 'Admin123*', 1, 1)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS USUARIOS")
        db.execSQL("DROP TABLE IF EXISTS PENDIENTES_SYNC")
        onCreate(db)
    }

    // Reemplaza el espejo local cuando descargamos datos frescos desde MySQL AWS (si no hay pendientes)
    fun actualizarEspejoDesdeMySQL(listaRemota: List<Usuario>) {
        if (contarPendientes() > 0) return // No sobrescribir si aún hay cambios locales sin subir
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("USUARIOS", null, null)
            for (u in listaRemota) {
                val cv = ContentValues().apply {
                    put("ID", u.id)
                    put("NOMBRE", u.nombres)
                    put("APELLIDO", u.apellidos)
                    put("EMAIL", u.email)
                    put("CLAVE", u.clave)
                    put("ESTADO", u.estado)
                    put("SINCRONIZADO", 1)
                }
                db.insertWithOnConflict("USUARIOS", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
            db.close()
        }
    }

    fun obtenerUsuariosLocales(): ArrayList<Usuario> {
        val lista = ArrayList<Usuario>()
        val db = readableDatabase
        val c = db.rawQuery("SELECT ID, NOMBRE, APELLIDO, EMAIL, CLAVE, ESTADO, SINCRONIZADO FROM USUARIOS ORDER BY ID ASC", null)
        if (c.moveToFirst()) {
            do {
                lista.add(
                    Usuario(
                        id = c.getInt(0),
                        nombres = c.getString(1) ?: "",
                        apellidos = c.getString(2) ?: "",
                        email = c.getString(3) ?: "",
                        clave = c.getString(4) ?: "",
                        estado = c.getInt(5),
                        sincronizado = c.getInt(6)
                    )
                )
            } while (c.moveToNext())
        }
        c.close()
        db.close()
        return lista
    }

    fun existeUsuarioDuplicadoLocal(nombres: String, apellidos: String, email: String, excluirId: Int = -1): Boolean {
        val db = readableDatabase
        val nomCompleto = "${nombres.trim()} ${apellidos.trim()}".lowercase()
        val c = db.rawQuery(
            "SELECT ID FROM USUARIOS WHERE (LOWER(EMAIL) = ? OR LOWER(NOMBRE || ' ' || APELLIDO) = ?) AND ID != ?",
            arrayOf(email.trim().lowercase(), nomCompleto, excluirId.toString())
        )
        val existe = c.count > 0
        c.close()
        db.close()
        return existe
    }

    fun insertarLocal(nom: String, ape: String, mai: String, cla: String, sincronizado: Int, encolarSync: Boolean): Long {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("NOMBRE", nom)
            put("APELLIDO", ape)
            put("EMAIL", mai)
            put("CLAVE", cla)
            put("ESTADO", 1)
            put("SINCRONIZADO", sincronizado)
        }
        val idInsertado = db.insert("USUARIOS", null, cv)
        if (encolarSync && idInsertado != -1L) {
            registrarOperacionPendiente(db, "INSERT", idInsertado.toInt(), nom, ape, mai, cla)
        }
        db.close()
        return idInsertado
    }

    fun modificarLocal(id: Int, nom: String, ape: String, mai: String, sincronizado: Int, encolarSync: Boolean) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("NOMBRE", nom)
            put("APELLIDO", ape)
            put("EMAIL", mai)
            put("SINCRONIZADO", sincronizado)
        }
        db.update("USUARIOS", cv, "ID = ?", arrayOf(id.toString()))
        if (encolarSync) {
            registrarOperacionPendiente(db, "UPDATE", id, nom, ape, mai, "")
        }
        db.close()
    }

    fun eliminarLocal(id: Int, encolarSync: Boolean) {
        val db = writableDatabase
        db.delete("USUARIOS", "ID = ?", arrayOf(id.toString()))
        if (encolarSync) {
            registrarOperacionPendiente(db, "DELETE", id, "", "", "", "")
        }
        db.close()
    }

    private fun registrarOperacionPendiente(
        db: SQLiteDatabase,
        tipo: String,
        idUsu: Int,
        nom: String,
        ape: String,
        mail: String,
        clave: String
    ) {
        val cv = ContentValues().apply {
            put("UUID_OP", UUID.randomUUID().toString())
            put("TIPO_ACCION", tipo)
            put("ID_USUARIO", idUsu)
            put("NOMBRE", nom)
            put("APELLIDO", ape)
            put("EMAIL", mail)
            put("CLAVE", clave)
        }
        db.insert("PENDIENTES_SYNC", null, cv)
    }

    fun obtenerOperacionesPendientes(): List<OperacionPendiente> {
        val lista = mutableListOf<OperacionPendiente>()
        val db = readableDatabase
        val c = db.rawQuery("SELECT ID_OP, UUID_OP, TIPO_ACCION, ID_USUARIO, NOMBRE, APELLIDO, EMAIL, CLAVE FROM PENDIENTES_SYNC ORDER BY ID_OP ASC", null)
        if (c.moveToFirst()) {
            do {
                lista.add(
                    OperacionPendiente(
                        idOp = c.getInt(0),
                        uuidOp = c.getString(1),
                        tipoAccion = c.getString(2),
                        idUsuario = c.getInt(3),
                        nombres = c.getString(4) ?: "",
                        apellidos = c.getString(5) ?: "",
                        email = c.getString(6) ?: "",
                        clave = c.getString(7) ?: ""
                    )
                )
            } while (c.moveToNext())
        }
        c.close()
        db.close()
        return lista
    }

    fun confirmarOperacionSincronizada(idOp: Int, idUsuarioLocal: Int) {
        val db = writableDatabase
        db.delete("PENDIENTES_SYNC", "ID_OP = ?", arrayOf(idOp.toString()))
        val cv = ContentValues().apply { put("SINCRONIZADO", 1) }
        db.update("USUARIOS", cv, "ID = ?", arrayOf(idUsuarioLocal.toString()))
        db.close()
    }

    fun contarPendientes(): Int {
        val db = readableDatabase
        val c = db.rawQuery("SELECT COUNT(*) FROM PENDIENTES_SYNC", null)
        var total = 0
        if (c.moveToFirst()) total = c.getInt(0)
        c.close()
        db.close()
        return total
    }

    companion object {
        private const val DATABASE_NAME = "CRUD_IOT.db"
        private const val DATABASE_VERSION = 2
    }
}
