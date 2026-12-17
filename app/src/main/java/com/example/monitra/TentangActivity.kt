package com.example.monitra

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class TentangActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tentang)

        findViewById<android.view.View>(R.id.btnBack).setOnClickListener { finish() }

        val email = findViewById<TextView>(R.id.tvEmailTim).text.toString()
        val ig = findViewById<TextView>(R.id.tvInstagram).text.toString()

        findViewById<android.view.View>(R.id.btnBukaEmail).setOnClickListener {
            buka(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
        }
        findViewById<android.view.View>(R.id.btnBukaIg).setOnClickListener {
            buka(Intent(Intent.ACTION_VIEW, Uri.parse("https://instagram.com/$ig")))
        }
        findViewById<android.view.View>(R.id.btnSalinEmail).setOnClickListener { salin("Email", email) }
        findViewById<android.view.View>(R.id.btnSalinIg).setOnClickListener { salin("Instagram", ig) }
    }

    private fun buka(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Tidak ada aplikasi yang dapat membuka", Toast.LENGTH_SHORT).show()
        }
    }

    private fun salin(label: String, teks: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, teks))
        Toast.makeText(this, "$label disalin", Toast.LENGTH_SHORT).show()
    }
}