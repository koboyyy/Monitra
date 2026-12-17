package com.example.monitra

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class CicilanActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cicilan)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        val santriNama = intent.getStringExtra(TagihanActivity.EXTRA_SANTRI_NAMA).orEmpty()
        findViewById<TextView>(R.id.tvSantri).text =
            santriNama.ifBlank { "Jadwal cicilan belum tersedia" }
        findViewById<TextView>(R.id.tvProgresJudul).text = "Jadwal cicilan belum tersedia"
        findViewById<TextView>(R.id.tvPersen).text = "—"
        findViewById<ProgressBar>(R.id.progress).progress = 0
        findViewById<TextView>(R.id.tvProgresInfo).text =
            "Rincian cicilan akan ditampilkan setelah fitur ini tersedia."

        val row = layoutInflater.inflate(R.layout.item_termin, findViewById(R.id.llTermin), false)
        row.findViewById<TextView>(R.id.tvJudul).text = "Jadwal termin"
        row.findViewById<TextView>(R.id.tvSub).text = "Informasi termin belum tersedia."
        row.findViewById<TextView>(R.id.tvBadge)
            .badge("Belum tersedia", R.drawable.bg_badge_gray, R.color.text_grey, R.drawable.ic_schedule)
        row.findViewById<TextView>(R.id.tvNominal).visibility = View.GONE
        row.findViewById<Button>(R.id.btnBayar).apply {
            visibility = View.VISIBLE
            setOnClickListener { showUnavailable() }
        }
        findViewById<LinearLayout>(R.id.llTermin).addView(row)

        findViewById<CheckBox>(R.id.cbPengingat).setOnCheckedChangeListener { button, checked ->
            if (checked) {
                button.isChecked = false
                showUnavailable()
            }
        }
        showUnavailable()
    }

    private fun showUnavailable() {
        Toast.makeText(this, "Fitur cicilan belum tersedia.", Toast.LENGTH_SHORT).show()
    }
}
