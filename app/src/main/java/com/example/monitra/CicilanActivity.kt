package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

enum class StatusTermin { LUNAS, BERJALAN, AKAN_DATANG }
data class Termin(val nama: String, val tanggal: String, val nominal: Int, val status: StatusTermin)

class CicilanActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cicilan)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        // TODO: ganti dengan data dari API
        val data = listOf(
            Termin("Termin 1", "20 Nov 2026", 116667, StatusTermin.LUNAS),
            Termin("Termin 2", "20 Des 2026", 116667, StatusTermin.BERJALAN),
            Termin("Termin 3", "20 Jan 2027", 116666, StatusTermin.AKAN_DATANG)
        )

        val lunas = data.count { it.status == StatusTermin.LUNAS }
        val persen = lunas * 100 / data.size
        val sisa = data.filter { it.status != StatusTermin.LUNAS }
        findViewById<TextView>(R.id.tvProgresJudul).text = "$lunas dari ${data.size} Termin Lunas"
        findViewById<TextView>(R.id.tvPersen).text = "$persen%"
        findViewById<ProgressBar>(R.id.progress).progress = persen
        findViewById<TextView>(R.id.tvProgresInfo).text =
            "Total cicilan ${rp(data.sumOf { it.nominal })} • Sisa ${sisa.size} termin sebesar ${rp(sisa.sumOf { it.nominal })}"

        val ll = findViewById<LinearLayout>(R.id.llTermin)
        data.forEach { t ->
            val v = layoutInflater.inflate(R.layout.item_termin, ll, false)
            val judul = v.findViewById<TextView>(R.id.tvJudul)
            val sub = v.findViewById<TextView>(R.id.tvSub)
            val badge = v.findViewById<TextView>(R.id.tvBadge)

            judul.text = t.nama
            when (t.status) {
                StatusTermin.LUNAS -> {
                    sub.text = "${t.tanggal} • ${rp(t.nominal)}"
                    badge.badge("Lunas", R.drawable.bg_badge_lunas, R.color.lunas_text, R.drawable.ic_check_circle)
                }
                StatusTermin.BERJALAN -> {
                    v.setBackgroundResource(R.drawable.bg_card_selected)
                    judul.text = "${t.nama} (Terdekat)"
                    sub.text = "Jatuh tempo: ${t.tanggal}"
                    badge.badge("Berjalan", R.drawable.bg_badge_warn, R.color.brown, R.drawable.ic_schedule)
                    v.findViewById<TextView>(R.id.tvNominal).apply {
                        text = rp(t.nominal); visibility = View.VISIBLE
                    }
                    v.findViewById<Button>(R.id.btnBayar).apply {
                        visibility = View.VISIBLE
                        setOnClickListener {
                            startActivity(
                                Intent(this@CicilanActivity, PembayaranActivity::class.java)
                                    .putExtra("nominal", t.nominal)
                            )
                        }
                    }
                }
                StatusTermin.AKAN_DATANG -> {
                    sub.text = "${t.tanggal} • ${rp(t.nominal)}"
                    badge.badge("Akan Datang", R.drawable.bg_badge_gray, R.color.text_grey, R.drawable.ic_calendar)
                }
            }
            ll.addView(v)
        }

        findViewById<android.widget.CheckBox>(R.id.cbPengingat)
            .setOnCheckedChangeListener { _, aktif -> /* TODO: PUT pengingat ke API / WorkManager */ }
    }
}