package com.example.monitra

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class PembayaranActivity : AppCompatActivity() {

    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pembayaran)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.tvTotal).text = rp(intent.getIntExtra("nominal", 350000))

        // Metode
        val metode = listOf<TextView>(
            findViewById(R.id.mVa), findViewById(R.id.mQris), findViewById(R.id.mEwallet)
        )
        val label = listOf("Nomor Virtual Account Bank Syariah", "Kode QRIS", "Nomor E-Wallet")
        metode.forEachIndexed { i, m ->
            m.isSelected = i == 0
            m.setOnClickListener {
                metode.forEach { it.isSelected = it == m }
                findViewById<TextView>(R.id.tvLabelVa).text = label[i]
                // TODO: minta data pembayaran sesuai metode dari API
            }
        }

        // Salin VA
        findViewById<View>(R.id.btnSalin).setOnClickListener {
            val va = findViewById<TextView>(R.id.tvVa).text.toString().replace(" ", "")
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("VA", va))
            Toast.makeText(this, "Nomor disalin", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btnCek).setOnClickListener {
            Toast.makeText(this, "Memeriksa status…", Toast.LENGTH_SHORT).show() // TODO: GET status
        }

        // Tab
        val tabs = listOf<TextView>(
            findViewById(R.id.tabInstruksi), findViewById(R.id.tabSukses), findViewById(R.id.tabGagal)
        )
        tabs.forEachIndexed { i, t -> t.setOnClickListener { pilihTab(tabs, i) } }
        pilihTab(tabs, 0)

        // Hitung mundur 24 jam
        timer = object : CountDownTimer(24 * 3600 * 1000L - 1000, 1000) {
            override fun onTick(ms: Long) {
                val s = ms / 1000
                findViewById<TextView>(R.id.tvTimer).text =
                    "Selesaikan dalam %02d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
            }
            override fun onFinish() {}
        }.start()
    }

    private fun pilihTab(tabs: List<TextView>, aktif: Int) {
        tabs.forEachIndexed { i, t ->
            t.setBackgroundResource(if (i == aktif) R.drawable.bg_tab_selected else 0)
            t.setTextColor(ContextCompat.getColor(this, if (i == aktif) R.color.green_primary else R.color.text_grey))
        }
        val status = findViewById<TextView>(R.id.tvStatus)
        when (aktif) {
            0 -> status.badge("Menunggu Pembayaran", R.drawable.bg_badge_warn, R.color.brown, R.drawable.ic_schedule)
            1 -> status.badge("Pembayaran Berhasil", R.drawable.bg_badge_lunas, R.color.lunas_text, R.drawable.ic_check_circle)
            else -> status.badge("Gagal / Kedaluwarsa", R.drawable.bg_badge_red, R.color.error_text, R.drawable.ic_error)
        }
        val menunggu = if (aktif == 0) View.VISIBLE else View.GONE
        findViewById<View>(R.id.tvTimer).visibility = menunggu
        findViewById<View>(R.id.btnCek).visibility = menunggu
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }
}