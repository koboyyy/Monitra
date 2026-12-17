package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.RaporDetailData
import com.example.monitra.api.SessionManager

class RaporDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_SANTRI_ID = "extra_santri_id"
        const val EXTRA_RAPOR_ID = "extra_rapor_id"
        const val MODE_WALI = "wali"
        const val MODE_PENGURUS = "pengurus"
    }

    private lateinit var sessionManager: SessionManager
    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvHeaderSub: TextView
    private lateinit var tvStatusBadge: TextView
    private lateinit var tvSantriInfo: TextView
    private lateinit var tvPeriode: TextView
    private lateinit var tvSkorTotal: TextView
    private lateinit var tvKategori: TextView
    private lateinit var tvPesanPembuka: TextView
    private lateinit var tvCatatanUstadz: TextView
    private lateinit var panelPengurus: LinearLayout
    private lateinit var etCatatanUstadz: EditText
    private lateinit var btnSimpanCatatan: Button
    private lateinit var btnTandaiSiap: Button
    private lateinit var btnKirimRapor: Button
    private lateinit var btnKirimUlang: Button
    private lateinit var btnUnduhPdf: Button

    private var mode: String = MODE_WALI
    private var santriId: Int = -1
    private var raporId: Int = -1
    private var accessToken: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rapor_detail)

        sessionManager = SessionManager(this)
        accessToken = sessionManager.getAccessToken().orEmpty()
        if (accessToken.isBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_WALI
        santriId = intent.getIntExtra(EXTRA_SANTRI_ID, -1)
        raporId = intent.getIntExtra(EXTRA_RAPOR_ID, -1)

        bindViews()
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        if (mode == MODE_PENGURUS) {
            tvHeaderTitle.text = "Pratinjau Rapor Pengurus"
            panelPengurus.visibility = View.VISIBLE
            setupPengurusActions()
        } else {
            tvHeaderTitle.text = "Detail Rapor Mingguan"
            panelPengurus.visibility = View.GONE
        }

        btnUnduhPdf.setOnClickListener { downloadPdf() }

        if (raporId <= 0) {
            Toast.makeText(this, "ID rapor tidak valid.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadDetail()
    }

    private fun bindViews() {
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle)
        tvHeaderSub = findViewById(R.id.tvHeaderSub)
        tvStatusBadge = findViewById(R.id.tvStatusBadge)
        tvSantriInfo = findViewById(R.id.tvSantriInfo)
        tvPeriode = findViewById(R.id.tvPeriode)
        tvSkorTotal = findViewById(R.id.tvSkorTotal)
        tvKategori = findViewById(R.id.tvKategori)
        tvPesanPembuka = findViewById(R.id.tvPesanPembuka)
        tvCatatanUstadz = findViewById(R.id.tvCatatanUstadz)
        panelPengurus = findViewById(R.id.panelPengurus)
        etCatatanUstadz = findViewById(R.id.etCatatanUstadz)
        btnSimpanCatatan = findViewById(R.id.btnSimpanCatatan)
        btnTandaiSiap = findViewById(R.id.btnTandaiSiap)
        btnKirimRapor = findViewById(R.id.btnKirimRapor)
        btnKirimUlang = findViewById(R.id.btnKirimUlang)
        btnUnduhPdf = findViewById(R.id.btnUnduhPdf)
    }

    private fun loadDetail() {
        tvHeaderSub.text = "Memuat detail rapor..."
        if (mode == MODE_PENGURUS) {
            ApiClient.getRaporMingguanDetail(accessToken, raporId) { result ->
                when (result) {
                    is ApiResult.Success -> renderDetail(result.data)
                    is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                }
            }
        } else {
            ApiClient.getWaliSantriRaporDetail(accessToken, santriId, raporId) { result ->
                when (result) {
                    is ApiResult.Success -> renderDetail(result.data)
                    is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun renderDetail(detail: RaporDetailData) {
        val r = detail.rapor
        tvSantriInfo.text = r.santriNama
        val kelas = r.kelasNama ?: "-"
        val asrama = r.asramaNama ?: "-"
        tvHeaderSub.text = "$kelas • $asrama"
        tvStatusBadge.text = r.status.uppercase()

        tvPeriode.text = when {
            !r.periodeMulai.isNullOrBlank() && !r.periodeSelesai.isNullOrBlank() ->
                "Periode: ${r.periodeMulai} s/d ${r.periodeSelesai}"
            !r.periodeSelesai.isNullOrBlank() -> "Periode s/d ${r.periodeSelesai}"
            else -> "Rapor #${r.id}"
        }

        val skor = r.skorKarakter.toFloat()
        tvSkorTotal.text = "${skor.toInt()}/100"
        val kat = r.kategori?.takeIf { it.isNotBlank() } ?: kategori(skor)
        tvKategori.text = kat

        if (!r.pesanPembuka.isNullOrBlank()) {
            tvPesanPembuka.visibility = View.VISIBLE
            tvPesanPembuka.text = r.pesanPembuka
        } else {
            tvPesanPembuka.visibility = View.GONE
        }

        val catatan = r.catatanUstadz.orEmpty()
        tvCatatanUstadz.text = if (catatan.isNotBlank()) catatan else "Belum ada catatan ustadz."
        if (mode == MODE_PENGURUS && etCatatanUstadz.text.isNullOrBlank()) {
            etCatatanUstadz.setText(catatan)
        }

        isiPilar(
            R.id.pilarIbadah,
            "${detail.ibadah.nama} (${detail.ibadah.bobot ?: 30}%)",
            detail.ibadah.skor?.toFloat(),
            detail.ibadah.keterangan ?: detail.ibadah.skor?.toFloat()
                ?.let { "Capaian ibadah harian: ${kategori(it)}" } ?: "Nilai ibadah harian belum tersedia."
        )
        isiPilar(
            R.id.pilarHadir,
            "${detail.kehadiran.nama} (${detail.kehadiran.bobot ?: 25}%)",
            detail.kehadiran.skor?.toFloat(),
            detail.kehadiran.keterangan ?: detail.kehadiran.skor?.toFloat()
                ?.let { "Capaian kehadiran: ${kategori(it)}" } ?: "Nilai kehadiran belum tersedia."
        )
        isiPilar(
            R.id.pilarTahfidz,
            "${detail.tahfidz.nama} (${detail.tahfidz.bobot ?: 20}%)",
            detail.tahfidz.skor?.toFloat(),
            detail.tahfidz.keterangan ?: detail.tahfidz.skor?.toFloat()
                ?.let { "Capaian tahfidz: ${kategori(it)}" } ?: "Nilai tahfidz belum tersedia."
        )
        isiPilar(
            R.id.pilarDisiplin,
            "${detail.disiplin.nama} (${detail.disiplin.bobot ?: 25}%)",
            detail.disiplin.skor?.toFloat(),
            detail.disiplin.keterangan ?: detail.disiplin.skor?.toFloat()
                ?.let { "Capaian kedisiplinan: ${kategori(it)}" } ?: "Nilai kedisiplinan belum tersedia."
        )
    }

    private fun setupPengurusActions() {
        btnSimpanCatatan.setOnClickListener {
            val catatan = etCatatanUstadz.text.toString().trim()
            if (catatan.isEmpty()) {
                Toast.makeText(this, "Catatan ustadz tidak boleh kosong.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnSimpanCatatan.isEnabled = false
            ApiClient.simpanCatatanRapor(accessToken, raporId, catatan) { result ->
                btnSimpanCatatan.isEnabled = true
                when (result) {
                    is ApiResult.Success -> {
                        Toast.makeText(this, result.data.message, Toast.LENGTH_SHORT).show()
                        loadDetail()
                    }
                    is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                }
            }
        }

        btnTandaiSiap.setOnClickListener {
            btnTandaiSiap.isEnabled = false
            ApiClient.tandaiRaporSiap(accessToken, raporId) { result ->
                btnTandaiSiap.isEnabled = true
                when (result) {
                    is ApiResult.Success -> {
                        Toast.makeText(this, result.data.message, Toast.LENGTH_SHORT).show()
                        loadDetail()
                    }
                    is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                }
            }
        }

        btnKirimRapor.setOnClickListener {
            btnKirimRapor.isEnabled = false
            ApiClient.kirimRapor(accessToken, raporId) { result ->
                btnKirimRapor.isEnabled = true
                when (result) {
                    is ApiResult.Success -> {
                        Toast.makeText(this, result.data.message, Toast.LENGTH_SHORT).show()
                        loadDetail()
                    }
                    is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                }
            }
        }

        btnKirimUlang.setOnClickListener {
            btnKirimUlang.isEnabled = false
            ApiClient.kirimUlangRapor(accessToken, raporId) { result ->
                btnKirimUlang.isEnabled = true
                when (result) {
                    is ApiResult.Success -> {
                        Toast.makeText(this, result.data.message, Toast.LENGTH_SHORT).show()
                        loadDetail()
                    }
                    is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun downloadPdf() {
        btnUnduhPdf.isEnabled = false
        btnUnduhPdf.text = "Mengunduh PDF..."
        val destFile = PdfHelper.getRaporPdfFile(this, mode, raporId)

        val callback: (ApiResult<java.io.File>) -> Unit = { result ->
            btnUnduhPdf.isEnabled = true
            btnUnduhPdf.text = "Unduh & Buka PDF Rapor"
            when (result) {
                is ApiResult.Success -> PdfHelper.openPdf(this, result.data)
                is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
            }
        }

        if (mode == MODE_PENGURUS) {
            ApiClient.downloadRaporPengurusPdf(accessToken, raporId, destFile, callback)
        } else {
            ApiClient.downloadWaliSantriRaporPdf(accessToken, santriId, raporId, destFile, callback)
        }
    }

    private fun isiPilar(id: Int, judul: String, nilai: Float?, arti: String) {
        val v = findViewById<View>(id)
        v.findViewById<TextView>(R.id.tvJudul).text = judul
        val tvBadge = v.findViewById<TextView>(R.id.tvBadge)
        if (nilai != null) {
            tvBadge.text = "${nilai.toInt()} • ${kategori(nilai)}"
        } else {
            tvBadge.text = "Data belum tersedia"
            tvBadge.setTextColor(ContextCompat.getColor(this, R.color.text_grey))
            tvBadge.setBackgroundResource(R.drawable.bg_badge_gray)
            v.findViewById<TextView>(R.id.tvArti).text = arti
            return
        }
        v.findViewById<TextView>(R.id.tvArti).text = arti

        val (colorRes, bgRes) = when {
            nilai >= 70 -> R.color.green_primary to R.drawable.bg_badge_soft
            nilai >= 55 -> R.color.gold_dark to R.drawable.bg_warning
            else -> R.color.orange to R.drawable.bg_warning
        }
        val color = ContextCompat.getColor(this, colorRes)
        tvBadge.setTextColor(color)
        tvBadge.setBackgroundResource(bgRes)
        tvBadge.compoundDrawablesRelative.forEach { it?.setTint(color) }
    }

    private fun kategori(n: Float) = when {
        n >= 85 -> "Sangat Baik"
        n >= 70 -> "Baik"
        n >= 55 -> "Cukup"
        else -> "Pendampingan"
    }
}
