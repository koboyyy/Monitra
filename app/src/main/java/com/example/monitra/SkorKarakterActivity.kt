package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.RaporDetailData
import com.example.monitra.api.RaporMingguanItem
import com.example.monitra.api.SessionManager
import com.google.android.material.bottomnavigation.BottomNavigationView

class SkorKarakterActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SANTRI_ID = "extra_santri_id"
        const val EXTRA_SANTRI_NAMA = "extra_santri_nama"
        const val EXTRA_SANTRI_KELAS = "extra_santri_kelas"
    }

    private lateinit var sessionManager: SessionManager
    private lateinit var tvSub: TextView
    private lateinit var tvSkor: TextView
    private lateinit var tvSkorBadge: TextView
    private lateinit var tvSaranWali: TextView
    private lateinit var radarChart: RadarChartView
    private lateinit var trendChart: TrendChartView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_skor_karakter)

        sessionManager = SessionManager(this)
        val accessToken = sessionManager.getAccessToken()
        if (accessToken.isNullOrBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        tvSub = findViewById(R.id.tvSub)
        tvSkor = findViewById(R.id.tvSkor)
        tvSkorBadge = findViewById(R.id.tvSkorBadge)
        tvSaranWali = findViewById(R.id.tvSaranWali)
        radarChart = findViewById(R.id.radar)
        trendChart = findViewById(R.id.trend)

        val santriId = intent.getIntExtra(EXTRA_SANTRI_ID, -1)
        val santriNama = intent.getStringExtra(EXTRA_SANTRI_NAMA).orEmpty()
        val santriKelas = intent.getStringExtra(EXTRA_SANTRI_KELAS).orEmpty()

        if (santriNama.isNotBlank()) {
            tvSub.text = if (santriKelas.isNotBlank()) "$santriNama • $santriKelas" else santriNama
        } else {
            tvSub.text = "Memuat data santri..."
        }

        if (santriId > 0) {
            loadRaporForSantri(accessToken, santriId)
        } else {
            loadFirstSantriThenRapor(accessToken)
        }

        findViewById<BottomNavigationView>(R.id.bottomNav).apply {
            selectedItemId = R.id.nav_progres
            setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_beranda -> {
                        startActivity(Intent(this@SkorKarakterActivity, BerandaActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_progres -> true
                    R.id.nav_perizinan -> {
                        startActivity(Intent(this@SkorKarakterActivity, PerizinanActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_profil -> {
                        startActivity(Intent(this@SkorKarakterActivity, ProfilActivity::class.java))
                        finish()
                        true
                    }
                    else -> true
                }
            }
        }
    }

    private fun loadFirstSantriThenRapor(accessToken: String) {
        ApiClient.getAllWaliSantri(accessToken) { result ->
            when (result) {
                is ApiResult.Success -> {
                    val santri = result.data.firstOrNull()
                    if (santri == null) {
                        showEmptyState("Belum ada santri terhubung dengan akun ini.")
                        return@getAllWaliSantri
                    }
                    val kelas = santri.kelas?.nama ?: "-"
                    tvSub.text = "${santri.nama} • $kelas"
                    loadRaporForSantri(accessToken, santri.id)
                }
                is ApiResult.Error -> {
                    if (result.error.code == "UNAUTHORIZED" || result.error.code == "HTTP_401") {
                        sessionManager.clearSession()
                        startActivity(Intent(this, AuthActivity::class.java))
                        finish()
                    } else {
                        showEmptyState(result.error.message)
                    }
                }
            }
        }
    }

    private fun loadRaporForSantri(accessToken: String, santriId: Int) {
        tvSkor.text = "-"
        tvSkorBadge.text = "Memuat..."

        ApiClient.getWaliSantriRaporList(accessToken, santriId) { listResult ->
            when (listResult) {
                is ApiResult.Success -> {
                    val raporList = listResult.data.data
                    if (raporList.isEmpty()) {
                        showEmptyState("Belum ada rapor mingguan yang diterbitkan untuk santri ini.")
                        return@getWaliSantriRaporList
                    }

                    val trendValues = raporList
                        .take(4)
                        .reversed()
                        .map { it.skorKarakter.toFloat() }
                        .toFloatArray()
                    trendChart.values = if (trendValues.size >= 2) {
                        trendValues
                    } else {
                        floatArrayOf(trendValues.first(), trendValues.first())
                    }

                    val latest = raporList.first()
                    renderFromItem(latest)

                    ApiClient.getWaliSantriRaporDetail(accessToken, santriId, latest.id) { detailResult ->
                        when (detailResult) {
                            is ApiResult.Success -> renderDetail(detailResult.data)
                            is ApiResult.Error -> {
                                // Tetap tampilkan ringkasan dari list jika detail gagal dimuat
                                Toast.makeText(this, detailResult.error.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                is ApiResult.Error -> {
                    if (listResult.error.code == "UNAUTHORIZED" || listResult.error.code == "HTTP_401") {
                        sessionManager.clearSession()
                        startActivity(Intent(this, AuthActivity::class.java))
                        finish()
                    } else {
                        showEmptyState(listResult.error.message)
                    }
                }
            }
        }
    }

    private fun renderFromItem(item: RaporMingguanItem) {
        val total = item.skorKarakter.toFloat()
        tvSkor.text = total.toInt().toString()
        val labelKategori = item.kategori?.takeIf { it.isNotBlank() } ?: kategori(total)
        applyBadgeStyle(tvSkorBadge, total, labelKategori)

        val kelas = item.kelasNama ?: "-"
        if (item.santriNama.isNotBlank() && item.santriNama != "-") {
            tvSub.text = "${item.santriNama} • $kelas"
        }

        val skorPilar = floatArrayOf(
            (item.skorIbadah ?: item.skorKarakter).toFloat(),
            (item.skorKehadiran ?: item.skorKarakter).toFloat(),
            (item.skorTahfidz ?: item.skorKarakter).toFloat(),
            (item.skorDisiplin ?: item.skorKarakter).toFloat()
        )
        radarChart.values = skorPilar

        isi(R.id.pilarIbadah, "Ibadah Harian (30%)", skorPilar[0], "Penilaian ibadah harian mingguan ananda.")
        isi(R.id.pilarHadir, "Kehadiran (25%)", skorPilar[1], "Rekap kehadiran kelas dan kegiatan asrama.")
        isi(R.id.pilarTahfidz, "Tahfidz (20%)", skorPilar[2], "Capaian setoran dan murajaah Al-Qur'an.")
        isi(R.id.pilarDisiplin, "Kedisiplinan (25%)", skorPilar[3], "Kepatuhan tata tertib dan kedisiplinan harian.")

        tvSaranWali.text = item.catatanUstadz?.takeIf { it.isNotBlank() }
            ?: item.pesanPembuka?.takeIf { it.isNotBlank() }
            ?: "Terus dampingi ananda dengan komunikasi positif setiap pekan."
    }

    private fun renderDetail(detail: RaporDetailData) {
        val r = detail.rapor
        val total = r.skorKarakter.toFloat()
        tvSkor.text = total.toInt().toString()
        val labelKategori = r.kategori?.takeIf { it.isNotBlank() } ?: kategori(total)
        applyBadgeStyle(tvSkorBadge, total, labelKategori)

        val skorPilar = floatArrayOf(
            detail.ibadah.skor.toFloat(),
            detail.kehadiran.skor.toFloat(),
            detail.tahfidz.skor.toFloat(),
            detail.disiplin.skor.toFloat()
        )
        radarChart.values = skorPilar

        isi(
            R.id.pilarIbadah,
            pilarTitle(detail.ibadah.nama, detail.ibadah.bobot ?: 30),
            skorPilar[0],
            detail.ibadah.keterangan ?: "Capaian ibadah harian pada pekan ini: ${kategori(skorPilar[0])}."
        )
        isi(
            R.id.pilarHadir,
            pilarTitle(detail.kehadiran.nama, detail.kehadiran.bobot ?: 25),
            skorPilar[1],
            detail.kehadiran.keterangan ?: buildKehadiranSummary(detail, skorPilar[1])
        )
        isi(
            R.id.pilarTahfidz,
            pilarTitle(detail.tahfidz.nama, detail.tahfidz.bobot ?: 20),
            skorPilar[2],
            detail.tahfidz.keterangan ?: "Capaian tahfidz pada pekan ini: ${kategori(skorPilar[2])}."
        )
        isi(
            R.id.pilarDisiplin,
            pilarTitle(detail.disiplin.nama, detail.disiplin.bobot ?: 25),
            skorPilar[3],
            detail.disiplin.keterangan ?: buildDisiplinSummary(detail, skorPilar[3])
        )

        tvSaranWali.text = detail.saranWali?.takeIf { it.isNotBlank() }
            ?: r.catatanUstadz?.takeIf { it.isNotBlank() }
            ?: r.pesanPembuka?.takeIf { it.isNotBlank() }
            ?: "Terus dampingi ananda dengan komunikasi positif setiap pekan."
    }

    private fun showEmptyState(message: String) {
        tvSkor.text = "-"
        tvSkorBadge.text = "Belum ada"
        radarChart.values = floatArrayOf(0f, 0f, 0f, 0f)
        trendChart.values = floatArrayOf(0f, 0f)
        isi(R.id.pilarIbadah, "Ibadah Harian (30%)", 0f, message)
        isi(R.id.pilarHadir, "Kehadiran (25%)", 0f, message)
        isi(R.id.pilarTahfidz, "Tahfidz (20%)", 0f, message)
        isi(R.id.pilarDisiplin, "Kedisiplinan (25%)", 0f, message)
        tvSaranWali.text = message
    }

    private fun pilarTitle(nama: String, bobot: Int): String = "$nama ($bobot%)"

    private fun buildKehadiranSummary(detail: RaporDetailData, skor: Float): String {
        val hadir = detail.ringkasanHadir
        val izin = detail.ringkasanIzin ?: 0
        val sakit = detail.ringkasanSakit ?: 0
        val alpa = detail.ringkasanAlpa ?: 0
        return if (hadir != null) {
            "Hadir $hadir sesi, izin $izin, sakit $sakit, alpa $alpa."
        } else {
            "Tingkat kehadiran pada pekan ini: ${kategori(skor)}."
        }
    }

    private fun buildDisiplinSummary(detail: RaporDetailData, skor: Float): String {
        val jml = detail.jumlahPelanggaran
        val poin = detail.totalPoinPelanggaran ?: 0
        return if (jml != null) {
            "Tercatat $jml pelanggaran ($poin poin) pada periode ini."
        } else {
            "Kedisiplinan pada pekan ini: ${kategori(skor)}."
        }
    }

    private fun isi(id: Int, judul: String, nilai: Float, arti: String) {
        val v = findViewById<View>(id)
        v.findViewById<TextView>(R.id.tvJudul).text = judul
        val tvBadge = v.findViewById<TextView>(R.id.tvBadge)
        applyBadgeStyle(tvBadge, nilai, "${nilai.toInt()} • ${kategori(nilai)}")
        v.findViewById<TextView>(R.id.tvArti).text = arti
    }

    private fun applyBadgeStyle(tvBadge: TextView, nilai: Float, text: String) {
        tvBadge.text = text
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
