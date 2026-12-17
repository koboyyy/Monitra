package com.example.monitra

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiError
import com.example.monitra.api.ApiResult
import com.example.monitra.api.NotifikasiItem
import com.example.monitra.api.RaporMingguanItem
import com.example.monitra.api.SantriData
import com.example.monitra.api.SessionManager
import com.example.monitra.api.WaliDashboardData
import com.example.monitra.api.WaliSantriRingkasanData
import com.example.monitra.notifications.FcmDeviceTokenRegistrar
import com.google.android.material.bottomnavigation.BottomNavigationView
import java.text.NumberFormat
import java.util.Locale

class BerandaActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(
                    this,
                    "Izin notifikasi diperlukan untuk menerima push.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    private lateinit var tvGreeting: TextView
    private lateinit var tvNotifBadge: TextView
    private lateinit var containerChips: LinearLayout
    private lateinit var tvNamaSantri: TextView
    private lateinit var tvKelasAsrama: TextView
    private lateinit var tvSkorKarakter: TextView
    private lateinit var tvSkorKategori: TextView
    private lateinit var tvStreakHari: TextView
    private lateinit var boxWarning: LinearLayout
    private lateinit var tvWarningText: TextView
    private lateinit var tvKehadiranPersen: TextView
    private lateinit var tvPoinDisiplin: TextView
    private lateinit var tvTagihan: TextView
    private lateinit var containerNotifikasi: LinearLayout

    private var santriList: List<SantriData> = emptyList()
    private val ringkasanCache = mutableMapOf<Int, WaliSantriRingkasanData>()
    private val raporListCache = mutableMapOf<Int, List<RaporMingguanItem>>()
    private var selectedSantriId: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_beranda)

        sessionManager = SessionManager(this)
        val accessToken = sessionManager.getAccessToken()
        if (accessToken.isNullOrBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        val role = sessionManager.getUser()?.role?.lowercase(Locale.ROOT) ?: "wali"
        if (role == "wali") {
            FcmDeviceTokenRegistrar.registerCurrentToken(this)
            requestNotificationPermissionIfNeeded()
        }
        if (role in listOf("admin", "pengurus", "ustadz")) {
            startActivity(Intent(this, RaporPengurusActivity::class.java))
            finish()
            return
        }

        bindViews()
        setupStaticListeners()
        setupGreeting()
        loadWaliDashboard(accessToken)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun bindViews() {
        tvGreeting = findViewById(R.id.tvGreeting)
        tvNotifBadge = findViewById(R.id.tvNotifBadge)
        containerChips = findViewById(R.id.containerChips)
        tvNamaSantri = findViewById(R.id.tvNamaSantri)
        tvKelasAsrama = findViewById(R.id.tvKelasAsrama)
        tvSkorKarakter = findViewById(R.id.tvSkorKarakter)
        tvSkorKategori = findViewById(R.id.tvSkorKategori)
        tvStreakHari = findViewById(R.id.tvStreakHari)
        boxWarning = findViewById(R.id.boxWarning)
        tvWarningText = findViewById(R.id.tvWarningText)
        tvKehadiranPersen = findViewById(R.id.tvKehadiranPersen)
        tvPoinDisiplin = findViewById(R.id.tvPoinDisiplin)
        tvTagihan = findViewById(R.id.tvTagihan)
        containerNotifikasi = findViewById(R.id.containerNotifikasi)
    }

    private fun setupGreeting() {
        val userName = sessionManager.getUser()?.name?.takeIf { it.isNotBlank() } ?: "Wali Santri"
        tvGreeting.text = "Assalamualaikum,\n$userName"
    }

    private fun setupStaticListeners() {
        findViewById<View>(R.id.cardSkor).setOnClickListener {
            openSkorKarakter()
        }

        findViewById<View>(R.id.aksiRapor).setOnClickListener {
            openRaporWali()
        }

        findViewById<View>(R.id.cardStreak).setOnClickListener {
            val santri = santriList.firstOrNull { it.id == selectedSantriId }
            val intent = Intent(this, StreakLencanaActivity::class.java).apply {
                if (santri != null) {
                    putExtra(StreakLencanaActivity.EXTRA_SANTRI_ID, santri.id)
                    putExtra(StreakLencanaActivity.EXTRA_SANTRI_NAMA, santri.nama)
                }
            }
            startActivity(intent)
        }

        findViewById<View>(R.id.aksiIzin).setOnClickListener {
            val intent = Intent(this, AjukanPerizinanActivity::class.java).apply {
                selectedSantriId?.let { putExtra(AjukanPerizinanActivity.EXTRA_SANTRI_ID, it) }
            }
            startActivity(intent)
        }

        findViewById<View>(R.id.btnNotif).setOnClickListener {
            startActivity(Intent(this, NotifikasiActivity::class.java))
        }

        findViewById<View>(R.id.aksiSpp).setOnClickListener {
            val santri = santriList.firstOrNull { it.id == selectedSantriId }
            startActivity(Intent(this, TagihanActivity::class.java).apply {
                putExtra(TagihanActivity.EXTRA_FILTER_SPP, true)
                santri?.let {
                    putExtra(TagihanActivity.EXTRA_SANTRI_ID, it.id)
                    putExtra(TagihanActivity.EXTRA_SANTRI_NAMA, it.nama)
                    putExtra(TagihanActivity.EXTRA_SANTRI_KELAS, it.kelas?.nama ?: "-")
                    putExtra(TagihanActivity.EXTRA_SANTRI_NIS, it.nis)
                }
            })
        }

        findViewById<BottomNavigationView>(R.id.bottomNav).apply {
            selectedItemId = R.id.nav_beranda
            setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_beranda -> true
                    R.id.nav_progres -> {
                        openSkorKarakter()
                        true
                    }
                    R.id.nav_perizinan -> {
                        startActivity(Intent(this@BerandaActivity, PerizinanActivity::class.java))
                        true
                    }
                    R.id.nav_tagihan -> {
                        val santri = santriList.firstOrNull { it.id == selectedSantriId }
                        startActivity(Intent(this@BerandaActivity, TagihanActivity::class.java).apply {
                            santri?.let {
                                putExtra(TagihanActivity.EXTRA_SANTRI_ID, it.id)
                                putExtra(TagihanActivity.EXTRA_SANTRI_NAMA, it.nama)
                                putExtra(TagihanActivity.EXTRA_SANTRI_KELAS, it.kelas?.nama ?: "-")
                                putExtra(TagihanActivity.EXTRA_SANTRI_NIS, it.nis)
                            }
                        })
                        true
                    }
                    R.id.nav_profil -> {
                        startActivity(Intent(this@BerandaActivity, ProfilActivity::class.java))
                        true
                    }
                    else -> true
                }
            }
        }
    }

    private fun openSkorKarakter() {
        val santri = santriList.firstOrNull { it.id == selectedSantriId }
        val intent = Intent(this, SkorKarakterActivity::class.java).apply {
            selectedSantriId?.let { putExtra(SkorKarakterActivity.EXTRA_SANTRI_ID, it) }
            santri?.let {
                putExtra(SkorKarakterActivity.EXTRA_SANTRI_NAMA, it.nama)
                putExtra(SkorKarakterActivity.EXTRA_SANTRI_KELAS, it.kelas?.nama ?: "-")
            }
        }
        startActivity(intent)
    }

    private fun openRaporWali() {
        val santriId = selectedSantriId
        if (santriId == null) {
            Toast.makeText(this, "Belum ada santri terpilih.", Toast.LENGTH_SHORT).show()
            return
        }
        val santri = santriList.firstOrNull { it.id == santriId }
        val intent = Intent(this, RaporWaliActivity::class.java).apply {
            putExtra(RaporWaliActivity.EXTRA_SANTRI_ID, santriId)
            putExtra(RaporWaliActivity.EXTRA_SANTRI_NAMA, santri?.nama ?: "")
            putExtra(RaporWaliActivity.EXTRA_SANTRI_KELAS, santri?.kelas?.nama ?: "-")
        }
        startActivity(intent)
    }

    private fun loadWaliDashboard(accessToken: String) {
        tvNamaSantri.text = "Memuat data..."
        tvKelasAsrama.text = "Mengambil daftar santri"
        tvNotifBadge.visibility = View.GONE

        ApiClient.getWaliDashboard(accessToken) { result ->
            when (result) {
                is ApiResult.Success -> handleDashboardLoaded(accessToken, result.data)
                is ApiResult.Error -> handleDashboardError(accessToken, result.error)
            }
        }
    }

    private fun handleDashboardLoaded(accessToken: String, dashboard: WaliDashboardData) {
        santriList = dashboard.santriList
        ringkasanCache.clear()
        ringkasanCache.putAll(dashboard.ringkasanBySantriId)

        if (santriList.isEmpty()) {
            containerChips.removeAllViews()
            tvNamaSantri.text = "Belum ada santri"
            tvKelasAsrama.text = "Tidak ada santri terhubung dengan akun ini"
            tvStreakHari.text = "0 Hari"
            tvKehadiranPersen.text = "-"
            tvPoinDisiplin.text = "0"
            tvTagihan.text = "Rp 0"
            boxWarning.visibility = View.GONE
            renderNotifikasi(emptyList())
            return
        }

        val initialId = selectedSantriId?.takeIf { id -> santriList.any { it.id == id } }
            ?: santriList.first().id
        selectSantri(accessToken, initialId)
    }

    private fun handleDashboardError(accessToken: String, error: ApiError) {
        if (error.code == "UNAUTHORIZED" || error.code == "HTTP_401") {
            sessionManager.clearSession()
            Toast.makeText(this, "Sesi berakhir, silakan masuk kembali.", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        tvNamaSantri.text = "Gagal memuat data"
        tvKelasAsrama.text = error.message
        boxWarning.visibility = View.VISIBLE
        tvWarningText.text = "${error.message} Ketuk untuk coba lagi."
        boxWarning.setOnClickListener { loadWaliDashboard(accessToken) }
        Toast.makeText(this, error.message, Toast.LENGTH_LONG).show()
    }

    private fun selectSantri(accessToken: String, santriId: Int) {
        selectedSantriId = santriId
        renderChips(accessToken)

        val santri = santriList.firstOrNull { it.id == santriId } ?: return
        loadSantriRaporScore(accessToken, santriId)
        val cachedRingkasan = ringkasanCache[santriId]
        if (cachedRingkasan != null) {
            renderSantriDetail(santri, cachedRingkasan)
        } else {
            renderSantriBasic(santri)
            ApiClient.getWaliSantriRingkasan(accessToken, santriId) { result ->
                when (result) {
                    is ApiResult.Success -> {
                        ringkasanCache[santriId] = result.data
                        if (selectedSantriId == santriId) {
                            renderSantriDetail(santri, result.data)
                        }
                    }
                    is ApiResult.Error -> {
                        if (selectedSantriId == santriId) {
                            Toast.makeText(this, result.error.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    private fun loadSantriRaporScore(accessToken: String, santriId: Int) {
        val cached = raporListCache[santriId]
        if (cached != null) {
            renderSkorKarakter(cached.firstOrNull())
            return
        }

        tvSkorKarakter.text = "-"
        tvSkorKategori.text = "Memuat"
        ApiClient.getWaliSantriRaporList(accessToken, santriId) { result ->
            when (result) {
                is ApiResult.Success -> {
                    val items = result.data.data
                    raporListCache[santriId] = items
                    if (selectedSantriId == santriId) {
                        renderSkorKarakter(items.firstOrNull())
                    }
                }
                is ApiResult.Error -> {
                    if (selectedSantriId == santriId) {
                        tvSkorKarakter.text = "-"
                        tvSkorKategori.text = "Belum ada"
                    }
                }
            }
        }
    }

    private fun renderSkorKarakter(latestRapor: RaporMingguanItem?) {
        if (latestRapor == null) {
            tvSkorKarakter.text = "-"
            tvSkorKategori.text = "Belum ada"
            return
        }
        val nilai = latestRapor.skorKarakter
        tvSkorKarakter.text = nilai.toInt().toString()
        val kategori = latestRapor.kategori?.takeIf { it.isNotBlank() } ?: when {
            nilai >= 85 -> "Sangat Baik"
            nilai >= 70 -> "Baik"
            nilai >= 55 -> "Cukup"
            else -> "Pendampingan"
        }
        tvSkorKategori.text = kategori
    }

    private fun renderChips(accessToken: String) {
        containerChips.removeAllViews()
        val dp4 = dpToPx(4)
        val dp6 = dpToPx(6)
        val dp8 = dpToPx(8)
        val dp14 = dpToPx(14)
        val dp16 = dpToPx(16)
        val dp40 = dpToPx(40)

        santriList.forEachIndexed { index, santri ->
            val isSelected = santri.id == selectedSantriId
            val chip = TextView(this).apply {
                text = santri.nama
                gravity = Gravity.CENTER
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp40
                ).apply {
                    if (index > 0) marginStart = dp8
                }
                if (isSelected) {
                    setBackgroundResource(R.drawable.bg_chip_selected)
                    setTextColor(ContextCompat.getColor(context, R.color.white))
                    setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_check_circle, 0, 0, 0)
                    compoundDrawablePadding = dp6
                    compoundDrawablesRelative[0]?.setTint(ContextCompat.getColor(context, R.color.white))
                    setPadding(dp14, 0, dp16, 0)
                } else {
                    setBackgroundResource(R.drawable.bg_chip)
                    setTextColor(ContextCompat.getColor(context, R.color.text_dark))
                    setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0)
                    setPadding(dp16, 0, dp16, dp4 / 4)
                }
                setOnClickListener {
                    if (selectedSantriId != santri.id) {
                        selectSantri(accessToken, santri.id)
                    }
                }
            }
            containerChips.addView(chip)
        }
    }

    private fun renderSantriBasic(santri: SantriData) {
        tvNamaSantri.text = santri.nama
        val kelas = santri.kelas?.nama ?: "-"
        val asrama = santri.asrama?.nama ?: "-"
        tvKelasAsrama.text = "$kelas • $asrama"
    }

    private fun renderSantriDetail(santri: SantriData, data: WaliSantriRingkasanData) {
        val profil = data.profil
        val ringkasan = data.ringkasan

        tvNamaSantri.text = profil.nama.ifBlank { santri.nama }
        val kelasNama = profil.kelas?.nama ?: santri.kelas?.nama ?: "-"
        val asramaNama = profil.asrama?.nama ?: santri.asrama?.nama ?: "-"
        tvKelasAsrama.text = "$kelasNama • $asramaNama"

        tvStreakHari.text = "${ringkasan.streak.streakSekarang} Hari"
        tvKehadiranPersen.text = formatPersen(ringkasan.kehadiran.persenHadir30Hari)
        tvPoinDisiplin.text = ringkasan.pelanggaran.totalPoin.toString()

        val sisaTagihan = ringkasan.keuangan.tagihanBelumLunas?.totalSisa
            ?: ringkasan.keuangan.sisaTagihan
        tvTagihan.text = formatRupiah(sisaTagihan)

        val unreadCount = ringkasan.notifikasiTerbaru.count { !it.isRead }
        if (unreadCount > 0) {
            tvNotifBadge.visibility = View.VISIBLE
            tvNotifBadge.text = unreadCount.toString()
        } else {
            tvNotifBadge.visibility = View.GONE
        }

        val warningMessage = when {
            ringkasan.perizinan.terlambatKembali > 0 ->
                "Terdapat ${ringkasan.perizinan.terlambatKembali} izin terlambat kembali. Yuk cek perkembangannya >"
            ringkasan.pelanggaran.perluPembinaan ->
                "Ananda memerlukan perhatian pembinaan (${ringkasan.pelanggaran.totalPoin} poin). Yuk cek detailnya >"
            ringkasan.kehadiran.alpa > 0 ->
                "Ada ${ringkasan.kehadiran.alpa} catatan kehadiran alpa. Yuk cek perkembangannya >"
            else -> null
        }

        if (warningMessage != null) {
            boxWarning.visibility = View.VISIBLE
            tvWarningText.text = warningMessage
            boxWarning.setOnClickListener {
                when {
                    ringkasan.perizinan.terlambatKembali > 0 ->
                        startActivity(Intent(this, PerizinanActivity::class.java))
                    ringkasan.pelanggaran.perluPembinaan ->
                        openRaporWali()
                    ringkasan.kehadiran.alpa > 0 ->
                        openRaporWali()
                }
            }
        } else {
            boxWarning.visibility = View.GONE
            boxWarning.setOnClickListener(null)
        }

        renderNotifikasi(ringkasan.notifikasiTerbaru.take(3))
    }

    private fun renderNotifikasi(items: List<NotifikasiItem>) {
        containerNotifikasi.removeAllViews()
        val dp12 = dpToPx(12)
        val dp14 = dpToPx(14)
        val dp16 = dpToPx(16)
        val dp44 = dpToPx(44)
        val dp10 = dpToPx(10)

        if (items.isEmpty()) {
            val emptyCard = LinearLayout(this).apply {
                setBackgroundResource(R.drawable.bg_card)
                setPadding(dp16, dp16, dp16, dp16)
                orientation = LinearLayout.VERTICAL
                addView(TextView(context).apply {
                    text = "Belum ada kabar terbaru"
                    setTextColor(ContextCompat.getColor(context, R.color.text_grey))
                    textSize = 14f
                })
            }
            containerNotifikasi.addView(emptyCard)
            return
        }

        items.forEachIndexed { index, item ->
            val card = LinearLayout(this).apply {
                setBackgroundResource(R.drawable.bg_card)
                setPadding(dp16, dp16, dp16, dp16)
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = dp14
                }
            }

            val iconRes = when (item.tipe) {
                "pembayaran_diterima", "tagihan" -> R.drawable.ic_payments
                "pelanggaran", "perizinan" -> R.drawable.ic_campaign
                else -> R.drawable.ic_menu_book
            }

            val icon = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp44, dp44)
                setBackgroundResource(R.drawable.bg_icon_green)
                setPadding(dp10, dp10, dp10, dp10)
                setImageResource(iconRes)
                setColorFilter(ContextCompat.getColor(context, R.color.green_primary))
            }

            val textContainer = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp12
                }
                orientation = LinearLayout.VERTICAL
            }

            val tvJudul = TextView(this).apply {
                text = item.judul
                setTextColor(ContextCompat.getColor(context, R.color.text_dark))
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }

            val tvIsi = TextView(this).apply {
                text = item.isi
                setTextColor(ContextCompat.getColor(context, R.color.text_grey))
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dpToPx(4) }
            }

            textContainer.addView(tvJudul)
            textContainer.addView(tvIsi)

            if (!item.createdAt.isNullOrBlank()) {
                val tvWaktu = TextView(this).apply {
                    text = item.createdAt
                    setTextColor(ContextCompat.getColor(context, R.color.text_dark))
                    textSize = 12f
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dpToPx(8) }
                }
                textContainer.addView(tvWaktu)
            }

            card.addView(icon)
            card.addView(textContainer)
            card.setOnClickListener {
                startActivity(Intent(this, NotifikasiActivity::class.java))
            }
            containerNotifikasi.addView(card)
        }
    }

    private fun formatRupiah(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
        return "Rp ${formatter.format(amount)}"
    }

    private fun formatPersen(value: Double): String {
        return if (value % 1.0 == 0.0) {
            "${value.toInt()}%"
        } else {
            String.format(Locale.US, "%.1f%%", value)
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
