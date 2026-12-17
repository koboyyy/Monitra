package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class PilihCaraBayarActivity : AppCompatActivity() {

    private var nominal = 0
    private var infak = 5000
    private var cicil = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pilih_bayar)

        val judul = intent.getStringExtra("judul") ?: "SPP Desember 2026"
        nominal = intent.getIntExtra("nominal", 347500)

        findViewById<TextView>(R.id.tvSub).text = "$judul • Ahmad Fauzan"
        findViewById<TextView>(R.id.tvNominalPenuh).text = rp(nominal)
        findViewById<TextView>(R.id.tvTagihan).text = rp(nominal)
        findViewById<android.view.View>(R.id.btnBack).setOnClickListener { finish() }

        val rbPenuh = findViewById<RadioButton>(R.id.rbPenuh)
        val rbCicil = findViewById<RadioButton>(R.id.rbCicil)
        val cardPenuh = findViewById<android.view.View>(R.id.cardPenuh)
        val cardCicil = findViewById<android.view.View>(R.id.cardCicil)

        fun pilihMetode(penuh: Boolean) {
            cicil = !penuh
            rbPenuh.isChecked = penuh
            rbCicil.isChecked = !penuh
            cardPenuh.setBackgroundResource(if (penuh) R.drawable.bg_card_selected else R.drawable.bg_card)
            cardCicil.setBackgroundResource(if (penuh) R.drawable.bg_card else R.drawable.bg_card_selected)
        }
        cardPenuh.setOnClickListener { pilihMetode(true) }
        cardCicil.setOnClickListener { pilihMetode(false) }

        val cb = findViewById<CheckBox>(R.id.cbInfak)
        val chips = mapOf(
            findViewById<TextView>(R.id.chip1) to 1000,
            findViewById<TextView>(R.id.chip5) to 5000,
            findViewById<TextView>(R.id.chip10) to 10000
        )
        fun hitung() {
            val i = if (cb.isChecked) infak else 0
            findViewById<TextView>(R.id.tvInfak).text = rp(i)
            findViewById<TextView>(R.id.tvTotalBayar).text = rp(nominal + i)
        }
        chips.forEach { (chip, nilai) ->
            chip.isSelected = nilai == infak
            chip.setOnClickListener {
                infak = nilai
                chips.keys.forEach { it.isSelected = it == chip }
                hitung()
            }
        }
        cb.setOnCheckedChangeListener { _, _ -> hitung() }
        hitung()

        findViewById<Button>(R.id.btnLanjut).setOnClickListener {
            val total = nominal + if (cb.isChecked) infak else 0
            // TODO: kirim ke API (judul, cicil, infak) lalu terima nomor VA
            startActivity(
                Intent(this, PembayaranActivity::class.java)
                    .putExtra("judul", judul).putExtra("nominal", total)
            )
        }
    }
}