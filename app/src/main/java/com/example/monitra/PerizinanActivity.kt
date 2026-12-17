package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.PerizinanItem
import com.example.monitra.api.SessionManager
import com.google.android.material.bottomnavigation.BottomNavigationView

class PerizinanActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager
    private lateinit var tvWaliSub: TextView
    private lateinit var containerPerizinan: LinearLayout
    private lateinit var tabSemua: TextView
    private lateinit var tabMenunggu: TextView
    private lateinit var tabDisetujui: TextView
    private lateinit var tabDitolak: TextView

    private var accessToken: String = ""
    private var allItems: List<PerizinanItem> = emptyList()
    private var selectedFilter: String = FILTER_SEMUA
    private var isFirstLoad = true

    companion object {
        private const val FILTER_SEMUA = "semua"
        private const val FILTER_MENUNGGU = "menunggu"
        private const val FILTER_DISETUJUI = "disetujui"
        private const val FILTER_DITOLAK = "ditolak"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perizinan)

        sessionManager = SessionManager(this)
        accessToken = sessionManager.getAccessToken().orEmpty()
        if (accessToken.isBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        bindViews()
        setupTabs()
        setupBottomNav()
        loadHeaderInfo()
        loadPerizinanList()
    }

    override fun onResume() {
        super.onResume()
        if (isFirstLoad) {
            isFirstLoad = false
        } else if (accessToken.isNotBlank()) {
            loadPerizinanList()
        }
    }

    private fun bindViews() {
        tvWaliSub = findViewById(R.id.tvWaliSub)
        containerPerizinan = findViewById(R.id.containerPerizinan)
        tabSemua = findViewById(R.id.tabSemua)
        tabMenunggu = findViewById(R.id.tabMenunggu)
        tabDisetujui = findViewById(R.id.tabDisetujui)
        tabDitolak = findViewById(R.id.tabDitolak)

        findViewById<View>(R.id.fabAjukan).setOnClickListener {
            startActivity(Intent(this, AjukanPerizinanActivity::class.java))
        }
    }

    private fun loadHeaderInfo() {
        val userName = sessionManager.getUser()?.name?.takeIf { it.isNotBlank() } ?: "Wali Santri"
        tvWaliSub.text = userName

        ApiClient.getAllWaliSantri(accessToken) { result ->
            if (result is ApiResult.Success) {
                val count = result.data.size
                tvWaliSub.text = if (count > 0) "$userName • $count Anak" else userName
            }
        }
    }

    private fun setupTabs() {
        val tabs = mapOf(
            FILTER_SEMUA to tabSemua,
            FILTER_MENUNGGU to tabMenunggu,
            FILTER_DISETUJUI to tabDisetujui,
            FILTER_DITOLAK to tabDitolak
        )

        tabs.forEach { (filterKey, view) ->
            view.setOnClickListener {
                if (selectedFilter != filterKey) {
                    selectedFilter = filterKey
                    updateTabStyles(tabs)
                    renderFilteredList()
                }
            }
        }
        updateTabStyles(tabs)
    }

    private fun updateTabStyles(tabs: Map<String, TextView>) {
        tabs.forEach { (key, view) ->
            if (key == selectedFilter) {
                view.setBackgroundResource(R.drawable.bg_tab_selected)
                view.setTextColor(ContextCompat.getColor(this, R.color.green_primary))
            } else {
                view.background = null
                view.setTextColor(ContextCompat.getColor(this, R.color.text_grey))
            }
        }
    }

    private fun loadPerizinanList() {
        if (allItems.isEmpty()) {
            showMessageCard("Memuat data perizinan...")
        }
        ApiClient.getAllWaliPerizinan(accessToken) { result ->
            when (result) {
                is ApiResult.Success -> {
                    allItems = result.data
                    renderFilteredList()
                }
                is ApiResult.Error -> {
                    if (allItems.isEmpty()) {
                        showMessageCard("Gagal memuat perizinan: ${result.error.message}")
                    } else {
                        Toast.makeText(this, result.error.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun renderFilteredList() {
        containerPerizinan.removeAllViews()
        val filtered = when (selectedFilter) {
            FILTER_MENUNGGU -> allItems.filter { PerizinanFormatters.normalizeStatus(it.status) == "menunggu" }
            FILTER_DISETUJUI -> allItems.filter { PerizinanFormatters.normalizeStatus(it.status) == "disetujui" }
            FILTER_DITOLAK -> allItems.filter { PerizinanFormatters.normalizeStatus(it.status) == "ditolak" }
            else -> allItems
        }

        if (filtered.isEmpty()) {
            val emptyText = when (selectedFilter) {
                FILTER_MENUNGGU -> "Tidak ada pengajuan izin yang sedang menunggu."
                FILTER_DISETUJUI -> "Belum ada pengajuan izin yang disetujui."
                FILTER_DITOLAK -> "Tidak ada pengajuan izin yang ditolak."
                else -> "Belum ada pengajuan perizinan.\nTekan tombol + Ajukan Izin untuk membuat pengajuan baru."
            }
            showMessageCard(emptyText)
            return
        }

        val inflater = LayoutInflater.from(this)
        filtered.forEach { item ->
            val card = inflater.inflate(R.layout.item_perizinan, containerPerizinan, false)
            bindCard(card, item)
            containerPerizinan.addView(card)
        }
    }

    private fun bindCard(card: View, item: PerizinanItem) {
        val pillStatus = card.findViewById<LinearLayout>(R.id.pillStatus)
        val ivStatusIcon = card.findViewById<ImageView>(R.id.ivStatusIcon)
        val tvStatus = card.findViewById<TextView>(R.id.tvStatus)
        val btnMore = card.findViewById<ImageButton>(R.id.btnMore)
        val tvTitle = card.findViewById<TextView>(R.id.tvTitle)
        val tvWaktu = card.findViewById<TextView>(R.id.tvWaktu)
        val tvAlasan = card.findViewById<TextView>(R.id.tvAlasan)

        val normalizedStatus = PerizinanFormatters.normalizeStatus(item.status)
        tvStatus.text = PerizinanFormatters.formatStatusLabel(normalizedStatus)

        when (normalizedStatus) {
            "disetujui" -> {
                pillStatus.setBackgroundResource(R.drawable.bg_pill_approved)
                ivStatusIcon.setImageResource(R.drawable.ic_check_circle_outline)
                ivStatusIcon.setColorFilter(ContextCompat.getColor(this, R.color.green_primary))
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.green_primary))
            }
            "ditolak" -> {
                pillStatus.setBackgroundResource(R.drawable.bg_pill_rejected)
                ivStatusIcon.setImageResource(R.drawable.ic_close)
                ivStatusIcon.setColorFilter(ContextCompat.getColor(this, R.color.error_text))
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.error_text))
            }
            "dibatalkan" -> {
                pillStatus.setBackgroundResource(R.drawable.bg_pill_cancelled)
                ivStatusIcon.setImageResource(R.drawable.ic_cancel)
                ivStatusIcon.setColorFilter(ContextCompat.getColor(this, R.color.text_grey))
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.text_grey))
            }
            else -> {
                pillStatus.setBackgroundResource(R.drawable.bg_pill_pending)
                ivStatusIcon.setImageResource(R.drawable.ic_schedule)
                ivStatusIcon.setColorFilter(ContextCompat.getColor(this, R.color.gold_dark))
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.gold_dark))
            }
        }

        val jenisTitle = PerizinanFormatters.formatJenisTitle(item.jenisIzin)
        tvTitle.text = "$jenisTitle • ${item.santriNama}"
        tvWaktu.text = PerizinanFormatters.formatListRange(item.waktuMulai, item.waktuSelesai)
        tvAlasan.text = if (normalizedStatus == "dibatalkan" && item.alasan.isBlank()) {
            "Dibatalkan oleh wali santri"
        } else {
            item.alasan.ifBlank { "-" }
        }

        if (normalizedStatus == "menunggu") {
            btnMore.visibility = View.VISIBLE
            btnMore.setOnClickListener { anchor -> showItemMenu(anchor, item) }
        } else {
            btnMore.visibility = View.GONE
        }

        card.setOnClickListener { openDetail(item) }
    }

    private fun showItemMenu(anchor: View, item: PerizinanItem) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, "Ubah")
        popup.menu.add(0, 2, 1, "Hapus Pengajuan")
        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                1 -> {
                    openEdit(item)
                    true
                }
                2 -> {
                    confirmDelete(item)
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun openDetail(item: PerizinanItem) {
        val intent = Intent(this, DetailPerizinanActivity::class.java).apply {
            putExtra(DetailPerizinanActivity.EXTRA_PERIZINAN_ID, item.id)
            putExtra(DetailPerizinanActivity.EXTRA_SANTRI_ID, item.santriId)
        }
        startActivity(intent)
    }

    private fun openEdit(item: PerizinanItem) {
        val intent = Intent(this, AjukanPerizinanActivity::class.java).apply {
            putExtra(AjukanPerizinanActivity.EXTRA_MODE_EDIT, true)
            putExtra(AjukanPerizinanActivity.EXTRA_PERIZINAN_ID, item.id)
            putExtra(AjukanPerizinanActivity.EXTRA_SANTRI_ID, item.santriId)
            putExtra(AjukanPerizinanActivity.EXTRA_JENIS_IZIN, item.jenisIzin)
            putExtra(AjukanPerizinanActivity.EXTRA_WAKTU_MULAI, item.waktuMulai)
            putExtra(AjukanPerizinanActivity.EXTRA_WAKTU_SELESAI, item.waktuSelesai)
            putExtra(AjukanPerizinanActivity.EXTRA_ALASAN, item.alasan)
            putExtra(AjukanPerizinanActivity.EXTRA_LAMPIRAN_NAMA, item.lampiranNama)
        }
        startActivity(intent)
    }

    private fun confirmDelete(item: PerizinanItem) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Pengajuan")
            .setMessage("Yakin ingin menghapus pengajuan ${PerizinanFormatters.formatJenisTitle(item.jenisIzin)} untuk ${item.santriNama}?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                ApiClient.deleteWaliPerizinan(accessToken, item.santriId, item.id) { result ->
                    when (result) {
                        is ApiResult.Success -> {
                            Toast.makeText(this, result.data.message, Toast.LENGTH_SHORT).show()
                            loadPerizinanList()
                        }
                        is ApiResult.Error -> {
                            Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            .show()
    }

    private fun showMessageCard(message: String) {
        containerPerizinan.removeAllViews()
        val pad = (16 * resources.displayMetrics.density).toInt()
        val tv = TextView(this).apply {
            setBackgroundResource(R.drawable.bg_card)
            setPadding(pad, pad, pad, pad)
            text = message
            textSize = 14f
            setTextColor(ContextCompat.getColor(this@PerizinanActivity, R.color.text_grey))
        }
        containerPerizinan.addView(tv)
    }

    private fun setupBottomNav() {
        findViewById<BottomNavigationView>(R.id.bottomNav).apply {
            selectedItemId = R.id.nav_perizinan
            setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_beranda -> {
                        startActivity(Intent(this@PerizinanActivity, BerandaActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_progres -> {
                        startActivity(Intent(this@PerizinanActivity, SkorKarakterActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_tagihan -> {
                        startActivity(Intent(this@PerizinanActivity, TagihanActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_perizinan -> true
                    R.id.nav_profil -> {
                        startActivity(Intent(this@PerizinanActivity, ProfilActivity::class.java))
                        finish()
                        true
                    }
                    else -> true
                }
            }
        }
    }
}
