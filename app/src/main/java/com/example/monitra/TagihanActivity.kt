package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.SessionManager
import com.example.monitra.api.TagihanItem
import com.google.android.material.bottomnavigation.BottomNavigationView
import java.text.SimpleDateFormat
import java.util.Locale

class TagihanActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SANTRI_ID = "extra_santri_id"
        const val EXTRA_SANTRI_NAMA = "extra_santri_nama"
        const val EXTRA_SANTRI_KELAS = "extra_santri_kelas"
        const val EXTRA_SANTRI_NIS = "extra_santri_nis"
        const val EXTRA_FILTER_SPP = "extra_filter_spp"
    }

    private lateinit var ll: LinearLayout
    private lateinit var tvKosong: TextView
    private var santriId: Int = -1
    private var santriName = ""
    private var accessToken: String? = null
    private var refreshOnResume = false
    private var filterSppOnly = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tagihan)
        ll = findViewById(R.id.llTagihan)
        tvKosong = findViewById(R.id.tvKosong)
        santriId = intent.getIntExtra(EXTRA_SANTRI_ID, -1)
        santriName = intent.getStringExtra(EXTRA_SANTRI_NAMA).orEmpty()
        filterSppOnly = intent.getBooleanExtra(EXTRA_FILTER_SPP, false)
        val kelas = intent.getStringExtra(EXTRA_SANTRI_KELAS).orEmpty()
        val nis = intent.getStringExtra(EXTRA_SANTRI_NIS).orEmpty()

        findViewById<TextView>(R.id.tvJudulTagihan).text =
            if (filterSppOnly) "Tagihan SPP" else "Tagihan"
        findViewById<TextView>(R.id.tvJudulDaftar).text =
            if (filterSppOnly) "Daftar Tagihan SPP" else "Daftar Tagihan"
        findViewById<TextView>(R.id.tvNamaSantri).text =
            listOf(santriName, if (nis.isNotBlank()) "NIS $nis" else "", kelas)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { "Data santri" }

        findViewById<View>(R.id.btnCicilanAktif).setOnClickListener {
            startActivity(Intent(this, CicilanActivity::class.java).apply {
                putExtra(TagihanActivity.EXTRA_SANTRI_NAMA, santriName)
            })
        }
        findViewById<BottomNavigationView>(R.id.bottomNav).apply {
            selectedItemId = R.id.nav_tagihan
            setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_beranda -> {
                        startActivity(Intent(this@TagihanActivity, BerandaActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_perizinan -> {
                        startActivity(Intent(this@TagihanActivity, PerizinanActivity::class.java))
                        true
                    }
                    R.id.nav_progres -> {
                        startActivity(Intent(this@TagihanActivity, SkorKarakterActivity::class.java)
                            .apply { if (santriId > 0) putExtra(SkorKarakterActivity.EXTRA_SANTRI_ID, santriId) })
                        true
                    }
                    R.id.nav_profil -> {
                        startActivity(Intent(this@TagihanActivity, ProfilActivity::class.java))
                        true
                    }
                    else -> true
                }
            }
        }

        val session = SessionManager(this)
        val token = session.getAccessToken()
        if (token.isNullOrBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }
        accessToken = token
        loadSantri(token)
    }

    override fun onResume() {
        super.onResume()
        if (refreshOnResume) {
            refreshOnResume = false
            accessToken?.let(::loadTagihan)
        }
    }

    private fun loadSantri(accessToken: String) {
        if (santriId > 0) {
            loadTagihan(accessToken)
            return
        }
        ApiClient.getAllWaliSantri(accessToken) { result ->
            when (result) {
                is ApiResult.Success -> {
                    val santri = result.data.firstOrNull()
                    if (santri == null) {
                        showEmpty("Belum ada santri yang terdaftar.")
                    } else {
                        santriId = santri.id
                        santriName = santri.nama
                        findViewById<TextView>(R.id.tvNamaSantri).text =
                            "${santri.nama}${if (santri.nis.isNotBlank()) " • NIS ${santri.nis}" else ""}"
                        loadTagihan(accessToken)
                    }
                }
                is ApiResult.Error -> showEmpty(result.error.message)
            }
        }
    }

    private fun loadTagihan(accessToken: String) {
        showLoading()
        val role = SessionManager(this).getUser()?.role?.lowercase(Locale.ROOT)
        val callback: (ApiResult<com.example.monitra.api.TagihanListResponse>) -> Unit = { result ->
            when (result) {
                is ApiResult.Success -> render(result.data.data)
                is ApiResult.Error -> showEmpty(result.error.message)
            }
        }
        if (role == "wali") {
            ApiClient.getWaliSantriTagihan(accessToken, santriId, callback = callback)
        } else {
            ApiClient.getStaffTagihan(accessToken, santriId, callback = callback)
        }
    }

    private fun render(data: List<TagihanItem>) {
        ll.removeAllViews()
        val displayedData = if (filterSppOnly) {
            data.filter { it.jenisTagihanNama?.trim().equals("SPP", ignoreCase = true) }
        } else {
            data
        }
        val unpaid = displayedData.filter { it.status != "lunas" && it.status != "dibatalkan" }
        val total = unpaid.sumOf { it.sisa }
        findViewById<TextView>(R.id.tvTotal).text = rp(total)
        findViewById<TextView>(R.id.tvRingkasan).text =
            "${unpaid.size} tagihan belum lunas • ${rp(total)}"

        tvKosong.visibility = if (displayedData.isEmpty() || unpaid.isEmpty()) View.VISIBLE else View.GONE
        tvKosong.text = when {
            displayedData.isEmpty() && filterSppOnly -> "Belum ada tagihan SPP"
            displayedData.isEmpty() -> "Belum ada tagihan"
            else -> "Semua tagihan lunas"
        }
        displayedData.forEach { tambah(it) }
    }

    private fun tambah(t: TagihanItem) {
        val v = layoutInflater.inflate(R.layout.item_tagihan, ll, false)
        val badge = v.findViewById<TextView>(R.id.tvBadge)
        val btn = v.findViewById<Button>(R.id.btnBayar)
        val nominal = v.findViewById<TextView>(R.id.tvNominal)
        val title = t.jenisTagihanNama?.takeIf { it.isNotBlank() } ?: "Tagihan"
        val period = t.periode?.let { " • $it" }.orEmpty()
        v.findViewById<TextView>(R.id.tvJudul).text = "$title$period"
        v.findViewById<TextView>(R.id.tvSub).text =
            t.jatuhTempo?.let { "Jatuh tempo: ${formatDate(it)}" } ?: "Belum ada jatuh tempo"
        nominal.text = rp(if (t.sisa > 0) t.sisa else t.nominal)

        when (t.status.lowercase(Locale.ROOT)) {
            "lunas" -> badge.badge("Lunas", R.drawable.bg_badge_lunas, R.color.lunas_text, R.drawable.ic_check_circle)
            "dibatalkan" -> badge.badge("Dibatalkan", R.drawable.bg_badge_gray, R.color.text_grey, R.drawable.ic_cancel)
            "sebagian" -> badge.badge("Dibayar sebagian", R.drawable.bg_badge_blue, R.color.blue, R.drawable.ic_sync)
            else -> {
                if (isOverdue(t.jatuhTempo)) {
                    badge.badge("Terlambat", R.drawable.bg_badge_red, R.color.error_text, R.drawable.ic_error)
                    v.setBackgroundResource(R.drawable.bg_card_error)
                } else {
                    badge.badge("Belum Lunas", R.drawable.bg_badge_warn, R.color.brown, R.drawable.ic_schedule)
                }
            }
        }

        val isWali = SessionManager(this).getUser()?.role?.lowercase(Locale.ROOT) == "wali"
        if (!isWali || t.status.lowercase(Locale.ROOT) in listOf("lunas", "dibatalkan") || t.sisa <= 0) {
            btn.visibility = View.GONE
        } else {
            btn.text = "Bayar dengan QRIS"
            btn.setOnClickListener {
                refreshOnResume = true
                startActivity(Intent(this, PilihCaraBayarActivity::class.java).apply {
                    putExtra(PembayaranActivity.EXTRA_TAGIHAN_ID, t.id)
                    putExtra(PembayaranActivity.EXTRA_SANTRI_ID, t.santriId.takeIf { it > 0 } ?: santriId)
                    putExtra(PembayaranActivity.EXTRA_SANTRI_NAMA, santriName)
                    putExtra(PembayaranActivity.EXTRA_TAGIHAN_JUDUL, title + period)
                    putExtra(PembayaranActivity.EXTRA_JUMLAH, t.sisa)
                })
            }
        }
        ll.addView(v)
    }

    private fun showLoading() {
        ll.removeAllViews()
        tvKosong.visibility = View.VISIBLE
        tvKosong.text = "Memuat tagihan..."
        tvKosong.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_sync, 0, 0, 0)
        findViewById<TextView>(R.id.tvTotal).text = rp(0L)
        findViewById<TextView>(R.id.tvRingkasan).text = "Memuat ringkasan tagihan..."
    }

    private fun showEmpty(message: String) {
        ll.removeAllViews()
        tvKosong.visibility = View.VISIBLE
        tvKosong.text = message
        tvKosong.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_error, 0, 0, 0)
        findViewById<TextView>(R.id.tvTotal).text = rp(0L)
        findViewById<TextView>(R.id.tvRingkasan).text = "Tidak dapat memuat ringkasan"
    }

    private fun isOverdue(date: String?): Boolean {
        if (date.isNullOrBlank()) return false
        val due = try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)?.time ?: return false
        } catch (_: Exception) { return false }
        return due < System.currentTimeMillis()
    }

    private fun formatDate(date: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)
            if (parsed != null) SimpleDateFormat("d MMM yyyy", Locale("id", "ID")).format(parsed) else date
        } catch (_: Exception) { date }
    }
}