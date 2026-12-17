package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.RaporMingguanItem
import com.example.monitra.api.SessionManager

class RaporWaliActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SANTRI_ID = "extra_santri_id"
        const val EXTRA_SANTRI_NAMA = "extra_santri_nama"
        const val EXTRA_SANTRI_KELAS = "extra_santri_kelas"
    }

    private lateinit var sessionManager: SessionManager
    private lateinit var tvSubSantri: TextView
    private lateinit var containerRaporList: LinearLayout

    private var santriId: Int = -1
    private var accessToken: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rapor_wali)

        sessionManager = SessionManager(this)
        accessToken = sessionManager.getAccessToken().orEmpty()
        if (accessToken.isBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        tvSubSantri = findViewById(R.id.tvSubSantri)
        containerRaporList = findViewById(R.id.containerRaporList)

        santriId = intent.getIntExtra(EXTRA_SANTRI_ID, -1)
        val santriNama = intent.getStringExtra(EXTRA_SANTRI_NAMA).orEmpty()
        val santriKelas = intent.getStringExtra(EXTRA_SANTRI_KELAS).orEmpty()
        tvSubSantri.text = if (santriNama.isNotBlank()) {
            if (santriKelas.isNotBlank()) "$santriNama • $santriKelas" else santriNama
        } else {
            "Daftar rapor mingguan"
        }

        if (santriId <= 0) {
            showMessageCard("Santri belum dipilih.")
            return
        }

        loadArsipRapor()
    }

    private fun loadArsipRapor() {
        showMessageCard("Memuat arsip rapor...")
        ApiClient.getWaliSantriRaporList(accessToken, santriId) { result ->
            when (result) {
                is ApiResult.Success -> renderRaporList(result.data.data)
                is ApiResult.Error -> showMessageCard("Gagal memuat rapor: ${result.error.message}")
            }
        }
    }

    private fun renderRaporList(items: List<RaporMingguanItem>) {
        containerRaporList.removeAllViews()
        if (items.isEmpty()) {
            showMessageCard("Belum ada rapor mingguan yang tersedia.")
            return
        }

        val dp8 = dpToPx(8)
        val dp12 = dpToPx(12)
        val dp16 = dpToPx(16)

        items.forEachIndexed { index, item ->
            val card = LinearLayout(this).apply {
                setBackgroundResource(R.drawable.bg_card)
                setPadding(dp16, dp16, dp16, dp16)
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = dp12
                }
            }

            val periodeText = when {
                !item.periodeMulai.isNullOrBlank() && !item.periodeSelesai.isNullOrBlank() ->
                    "Periode ${item.periodeMulai} s/d ${item.periodeSelesai}"
                !item.periodeSelesai.isNullOrBlank() -> "Periode s/d ${item.periodeSelesai}"
                else -> "Rapor Mingguan #${item.id}"
            }

            val tvPeriode = TextView(this).apply {
                text = periodeText
                setTextColor(ContextCompat.getColor(context, R.color.text_dark))
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }

            val kategori = item.kategori ?: when {
                item.skorKarakter >= 85 -> "Sangat Baik"
                item.skorKarakter >= 70 -> "Baik"
                item.skorKarakter >= 55 -> "Cukup"
                else -> "Pendampingan"
            }

            val tvSkor = TextView(this).apply {
                text = "Skor Karakter: ${item.skorKarakter.toInt()} ($kategori) • Status: ${item.status}"
                setTextColor(ContextCompat.getColor(context, R.color.green_primary))
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp8 / 2 }
            }

            card.addView(tvPeriode)
            card.addView(tvSkor)

            if (!item.catatanUstadz.isNullOrBlank()) {
                val tvCatatan = TextView(this).apply {
                    text = item.catatanUstadz
                    setTextColor(ContextCompat.getColor(context, R.color.text_grey))
                    textSize = 14f
                    maxLines = 2
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp8 }
                }
                card.addView(tvCatatan)
            }

            val actionsRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp12 }
            }

            val btnDetail = Button(this).apply {
                text = "Lihat Detail"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp8
                }
                setOnClickListener {
                    val intent = Intent(this@RaporWaliActivity, RaporDetailActivity::class.java).apply {
                        putExtra(RaporDetailActivity.EXTRA_MODE, RaporDetailActivity.MODE_WALI)
                        putExtra(RaporDetailActivity.EXTRA_SANTRI_ID, santriId)
                        putExtra(RaporDetailActivity.EXTRA_RAPOR_ID, item.id)
                    }
                    startActivity(intent)
                }
            }

            val btnPdf = Button(this).apply {
                text = "Unduh PDF"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    downloadPdf(item.id)
                }
            }

            actionsRow.addView(btnDetail)
            actionsRow.addView(btnPdf)
            card.addView(actionsRow)

            card.setOnClickListener {
                val intent = Intent(this@RaporWaliActivity, RaporDetailActivity::class.java).apply {
                    putExtra(RaporDetailActivity.EXTRA_MODE, RaporDetailActivity.MODE_WALI)
                    putExtra(RaporDetailActivity.EXTRA_SANTRI_ID, santriId)
                    putExtra(RaporDetailActivity.EXTRA_RAPOR_ID, item.id)
                }
                startActivity(intent)
            }

            containerRaporList.addView(card)
        }
    }

    private fun downloadPdf(raporId: Int) {
        Toast.makeText(this, "Mengunduh PDF rapor...", Toast.LENGTH_SHORT).show()
        val destFile = PdfHelper.getRaporPdfFile(this, "wali_$santriId", raporId)
        ApiClient.downloadWaliSantriRaporPdf(accessToken, santriId, raporId, destFile) { result ->
            when (result) {
                is ApiResult.Success -> PdfHelper.openPdf(this, result.data)
                is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showMessageCard(msg: String) {
        containerRaporList.removeAllViews()
        val dp16 = dpToPx(16)
        val card = LinearLayout(this).apply {
            setBackgroundResource(R.drawable.bg_card)
            setPadding(dp16, dp16, dp16, dp16)
            addView(TextView(context).apply {
                text = msg
                setTextColor(ContextCompat.getColor(context, R.color.text_grey))
                textSize = 14f
            })
        }
        containerRaporList.addView(card)
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()
}
