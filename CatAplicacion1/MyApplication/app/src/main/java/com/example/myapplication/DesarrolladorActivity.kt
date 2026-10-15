package com.example.myapplication

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class DesarrolladorActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_desarrollador)

        val urlGithub = "https://github.com/seba-17"

        val btnGithub = findViewById<Button>(R.id.btnGithub)
        val tvGithubLink = findViewById<TextView>(R.id.tvGithubLink)
        val tvCorreoDev = findViewById<TextView>(R.id.tvCorreoDev)
        val btnVolverMenu = findViewById<Button>(R.id.btnVolverMenu)

        val abrirGithub = {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(urlGithub))
            startActivity(browserIntent)
        }

        btnGithub.setOnClickListener { abrirGithub() }
        tvGithubLink.setOnClickListener { abrirGithub() }

        tvCorreoDev.setOnClickListener {
            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:sebastian.ibaceta@inacapmail.cl")
                putExtra(Intent.EXTRA_SUBJECT, "Contacto App IoT - P1-C1")
            }
            startActivity(Intent.createChooser(emailIntent, "Enviar correo con:"))
        }

        btnVolverMenu.setOnClickListener {
            finish()
        }
    }
}
