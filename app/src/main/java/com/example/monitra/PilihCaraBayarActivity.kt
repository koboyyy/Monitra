package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class PilihCaraBayarActivity : AppCompatActivity() {

    private var jumlah = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pilih_bayar)

        val judul = intent.getStringExtra(PembayaranActivity.EXTRA_TAGIHAN_JUDUL)
            .orEmpty().ifBlank { "Tagihan" }
        val santri = intent.getStringExtra(PembayaranActivity.EXTRA_SANTRI_NAMA)
            .orEmpty().ifBlank { "Santri" }
        jumlah = intent.getLongExtra(PembayaranActivity.EXTRA_JUMLAH, 0L)

        findViewById<TextView>(R.id.tvSub).text = "$judul • $santri"
        findViewById<TextView>(R.id.tvNominalPenuh).text = rp(jumlah)
        findViewById<TextView>(R.id.tvTagihan).text = rp(jumlah)
        findViewById<TextView>(R.id.tvInfak).text = rp(0L)
        findViewById<TextView>(R.id.tvTotalBayar).text = rp(jumlah)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        val rbPenuh = findViewById<RadioButton>(R.id.rbPenuh)
        val rbCicil = findViewById<RadioButton>(R.id.rbCicil)
        val cardPenuh = findViewById<View>(R.id.cardPenuh)
        val cardCicil = findViewById<View>(R.id.cardCicil)
        cardPenuh.setOnClickListener {
            rbPenuh.isChecked = true
            rbCicil.isChecked = false
            cardPenuh.setBackgroundResource(R.drawable.bg_card_selected)
            cardCicil.setBackgroundResource(R.drawable.bg_card)
        }
        cardCicil.setOnClickListener { showUnavailable("Fitur cicilan belum tersedia.") }

        val cbInfak = findViewById<CheckBox>(R.id.cbInfak)
        cbInfak.setOnCheckedChangeListener { button, checked ->
            if (checked) {
                button.isChecked = false
                showUnavailable("Fitur infak belum tersedia.")
            }
        }
        listOf(R.id.chip1, R.id.chip5, R.id.chip10).forEach { chipId ->
            findViewById<View>(chipId).setOnClickListener {
                showUnavailable("Pilihan infak belum tersedia.")
            }
        }

        findViewById<Button>(R.id.btnLanjut).setOnClickListener {
            val santriId = intent.getIntExtra(PembayaranActivity.EXTRA_SANTRI_ID, 0)
            val tagihanId = intent.getIntExtra(PembayaranActivity.EXTRA_TAGIHAN_ID, 0)
            if (jumlah <= 0 || santriId <= 0 || tagihanId <= 0) {
                showUnavailable("Data tagihan tidak valid.")
                return@setOnClickListener
            }
            startActivity(
                Intent(this, PembayaranActivity::class.java).apply {
                    putExtras(intent.extras ?: Bundle())
                }
            )
        }
    }

    private fun showUnavailable(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
