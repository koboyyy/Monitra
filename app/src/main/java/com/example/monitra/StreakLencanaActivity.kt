package com.example.monitra

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiError
import com.example.monitra.api.ApiResult
import com.example.monitra.api.LencanaItem
import com.example.monitra.api.SessionManager
import com.example.monitra.api.StreakKalenderItem
import com.example.monitra.api.StreakLencanaData
import com.example.monitra.api.StreakLencanaParser
import com.google.android.material.bottomnavigation.BottomNavigationView
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class StreakLencanaActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SANTRI_ID = "extra_santri_id"
        const val EXTRA_SANTRI_NAMA = "extra_santri_nama"
    }

    private lateinit var sessionManager: SessionManager
    private lateinit var tvSub: TextView
    private lateinit var tvStreakSekarang: TextView
    private lateinit var tvStreakTerpanjang: TextView
    private lateinit var tvStreakPesan: TextView
    private lateinit var tvKalenderTitle: TextView
    private lateinit var tvKalenderStatus: TextView
    private lateinit var calendarWeeksContainer: LinearLayout

    private var currentSantriNama: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_streak_lencana)

        sessionManager = SessionManager(this)
        val accessToken = sessionManager.getAccessToken()
        if (accessToken.isNullOrBlank()) {
            redirectToAuth()
            return
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        tvSub = findViewById(R.id.tvSub)
        tvStreakSekarang = findViewById(R.id.tvStreakSekarang)
        tvStreakTerpanjang = findViewById(R.id.tvStreakTerpanjang)
        tvStreakPesan = findViewById(R.id.tvStreakPesan)
        tvKalenderTitle = findViewById(R.id.tvKalenderTitle)
        tvKalenderStatus = findViewById(R.id.tvKalenderStatus)
        calendarWeeksContainer = findViewById(R.id.calendarWeeksContainer)

        val santriId = intent.getIntExtra(EXTRA_SANTRI_ID, -1)
        currentSantriNama = intent.getStringExtra(EXTRA_SANTRI_NAMA).orEmpty()

        tvSub.text = if (currentSantriNama.isNotBlank()) {
            "$currentSantriNama • Subuh Berjamaah"
        } else {
            "Memuat data santri..."
        }

        if (santriId > 0) {
            loadStreakData(accessToken, santriId)
        } else {
            loadFirstSantriThenStreak(accessToken)
        }

        findViewById<BottomNavigationView>(R.id.bottomNav).apply {
            selectedItemId = R.id.nav_beranda
            setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_beranda -> {
                        startActivity(Intent(this@StreakLencanaActivity, BerandaActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_progres -> {
                        startActivity(Intent(this@StreakLencanaActivity, SkorKarakterActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_tagihan -> {
                        startActivity(Intent(this@StreakLencanaActivity, TagihanActivity::class.java).apply {
                            if (santriId > 0) putExtra(TagihanActivity.EXTRA_SANTRI_ID, santriId)
                            putExtra(TagihanActivity.EXTRA_SANTRI_NAMA, currentSantriNama)
                        })
                        finish()
                        true
                    }
                    R.id.nav_profil -> {
                        startActivity(Intent(this@StreakLencanaActivity, ProfilActivity::class.java))
                        finish()
                        true
                    }
                    else -> true
                }
            }
        }
    }

    private fun loadFirstSantriThenStreak(accessToken: String) {
        ApiClient.getAllWaliSantri(accessToken) { result ->
            when (result) {
                is ApiResult.Success -> {
                    val santri = result.data.firstOrNull()
                    if (santri == null) {
                        tvSub.text = "Belum ada santri terhubung"
                        Toast.makeText(this, "Belum ada santri terhubung dengan akun ini.", Toast.LENGTH_SHORT).show()
                        return@getAllWaliSantri
                    }
                    currentSantriNama = santri.nama
                    tvSub.text = "${santri.nama} • Subuh Berjamaah"
                    loadStreakData(accessToken, santri.id)
                }
                is ApiResult.Error -> handleApiError(result.error)
            }
        }
    }

    private fun loadStreakData(accessToken: String, santriId: Int) {
        ApiClient.getWaliSantriStreak(accessToken, santriId) { result ->
            when (result) {
                is ApiResult.Success -> bindStreakData(result.data)
                is ApiResult.Error -> {
                    if (result.error.code == "UNAUTHORIZED") {
                        handleApiError(result.error)
                        return@getWaliSantriStreak
                    }
                    // Fallback ke endpoint ringkasan santri yang sudah tersedia di API Monitra
                    ApiClient.getWaliSantriRingkasan(accessToken, santriId) { ringkasanResult ->
                        when (ringkasanResult) {
                            is ApiResult.Success -> {
                                bindStreakData(StreakLencanaParser.fromRingkasan(ringkasanResult.data))
                            }
                            is ApiResult.Error -> handleApiError(ringkasanResult.error)
                        }
                    }
                }
            }
        }
    }

    private fun bindStreakData(data: StreakLencanaData) {
        val nama = data.profil?.nama?.takeIf { it.isNotBlank() } ?: currentSantriNama
        if (nama.isNotBlank()) {
            currentSantriNama = nama
            tvSub.text = "$nama • Subuh Berjamaah"
        }

        val sekarang = data.streak.streakSekarang
        val terpanjang = data.streak.streakTerpanjang
        tvStreakSekarang.text = "$sekarang Hari"
        tvStreakTerpanjang.text = "$terpanjang Hari"

        val namaPanggilan = nama.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Ananda" }
        val nextTarget = listOf(7, 14, 30, 60, 100).firstOrNull { it > sekarang }
        tvStreakPesan.text = data.streak.pesan?.takeIf { it.isNotBlank() }
            ?: data.streak.keterangan?.takeIf { it.isNotBlank() }
            ?: if (sekarang > 0 && nextTarget != null) {
                "MasyaAllah, ananda $namaPanggilan sudah menjaga shalat Subuh berjamaah selama $sekarang hari berturut-turut. Sedikit lagi menuju lencana $nextTarget Hari!"
            } else if (sekarang > 0) {
                "MasyaAllah, ananda $namaPanggilan sudah menjaga shalat Subuh berjamaah selama $sekarang hari berturut-turut!"
            } else {
                "Yuk semangati ananda $namaPanggilan untuk memulai kembali streak shalat Subuh berjamaah hari ini."
            }

        data.bulanLabel?.takeIf { it.isNotBlank() }?.let { tvKalenderTitle.text = it }
        data.statusKalender?.takeIf { it.isNotBlank() }?.let { tvKalenderStatus.text = it }

        if (data.kalender.isNotEmpty()) {
            renderCalendar(data.kalender)
        }

        bindBadges(data.lencana)
    }

    private fun renderCalendar(items: List<StreakKalenderItem>) {
        calendarWeeksContainer.removeAllViews()

        val sorted = items.sortedBy { it.hari }
        val firstDate = sorted.firstOrNull()?.tanggal?.let { raw ->
            runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()
        }
        val ym = firstDate?.let { YearMonth.from(it) } ?: YearMonth.now()
        val firstDayOfMonth = ym.atDay(1)
        val leadingEmpty = when (firstDayOfMonth.dayOfWeek) {
            DayOfWeek.MONDAY -> 0
            DayOfWeek.TUESDAY -> 1
            DayOfWeek.WEDNESDAY -> 2
            DayOfWeek.THURSDAY -> 3
            DayOfWeek.FRIDAY -> 4
            DayOfWeek.SATURDAY -> 5
            DayOfWeek.SUNDAY -> 6
        }

        val cells = mutableListOf<StreakKalenderItem?>()
        repeat(leadingEmpty) { cells.add(null) }
        cells.addAll(sorted)
        while (cells.size % 7 != 0) {
            cells.add(null)
        }

        val rowHeight = dp(36)
        val margin = dp(2)
        val topGap = dp(6)

        cells.chunked(7).forEachIndexed { rowIndex, week ->
            val row = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = if (rowIndex == 0) dp(10) else topGap
                }
                orientation = LinearLayout.HORIZONTAL
            }

            week.forEach { dayItem ->
                if (dayItem == null) {
                    val space = Space(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, rowHeight, 1f).apply {
                            setMargins(margin, margin, margin, margin)
                        }
                    }
                    row.addView(space)
                } else {
                    row.addView(buildCalendarCell(dayItem, rowHeight, margin))
                }
            }

            calendarWeeksContainer.addView(row)
        }
    }

    private fun buildCalendarCell(item: StreakKalenderItem, heightPx: Int, marginPx: Int): View {
        val status = item.status.lowercase(Locale.ROOT)
        val lp = LinearLayout.LayoutParams(0, heightPx, 1f).apply {
            setMargins(marginPx, marginPx, marginPx, marginPx)
        }

        if (status == "beku" || status == "frozen" || status == "izin" || status == "sakit") {
            return LinearLayout(this).apply {
                layoutParams = lp
                setBackgroundResource(R.drawable.bg_day_blue)
                gravity = Gravity.CENTER
                orientation = LinearLayout.HORIZONTAL

                addView(TextView(this@StreakLencanaActivity).apply {
                    text = item.hari.toString()
                    setTextColor(0xFF1D4ED8.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTypeface(null, Typeface.BOLD)
                })
                addView(ImageView(this@StreakLencanaActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply {
                        marginStart = dp(2)
                    }
                    setImageResource(R.drawable.ic_snowflake)
                    setColorFilter(0xFF2563EB.toInt())
                    contentDescription = "Streak beku"
                })
            }
        }

        val (bgRes, textColor) = when (status) {
            "aktif", "hari_ini", "today" -> R.drawable.bg_day_green_active to ContextCompat.getColor(this, R.color.white)
            "terpenuhi", "hadir", "done" -> R.drawable.bg_day_green to ContextCompat.getColor(this, R.color.green_dark)
            else -> R.drawable.bg_day_gray to ContextCompat.getColor(this, R.color.text_dark)
        }

        return TextView(this).apply {
            layoutParams = lp
            setBackgroundResource(bgRes)
            gravity = Gravity.CENTER
            text = item.hari.toString()
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(null, Typeface.BOLD)
        }
    }

    private fun bindBadges(lencanaList: List<LencanaItem>) {
        val cardIds = listOf(
            7 to R.id.cardBadge7,
            14 to R.id.cardBadge14,
            30 to R.id.cardBadge30,
            60 to R.id.cardBadge60,
            100 to R.id.cardBadge100
        )

        cardIds.forEachIndexed { index, (target, cardId) ->
            val badge = lencanaList.firstOrNull { it.targetHari == target }
                ?: lencanaList.getOrNull(index)
                ?: return@forEachIndexed

            val card = findViewById<LinearLayout>(cardId)
            val isFullWidth = cardId == R.id.cardBadge100
            updateBadgeCard(card, badge, target, isFullWidth)

            card.setOnClickListener {
                val msg = if (badge.terbuka) {
                    val tgl = badge.tanggalDiraih?.let { " pada $it" }.orEmpty()
                    "Lencana ${badge.nama}: Terbuka$tgl"
                } else {
                    "Syarat ${badge.nama}: ${badge.deskripsi}"
                }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateBadgeCard(card: LinearLayout, badge: LencanaItem, target: Int, isFullWidth: Boolean) {
        if (isFullWidth) {
            card.setBackgroundResource(if (badge.terbuka) R.drawable.bg_card else R.drawable.bg_card_locked)
            val iconView = card.getChildAt(0) as? ImageView
            val textContainer = card.getChildAt(1) as? LinearLayout
            val titleView = textContainer?.getChildAt(0) as? TextView
            val descView = textContainer?.getChildAt(1) as? TextView

            if (badge.terbuka) {
                iconView?.setBackgroundResource(R.drawable.bg_icon_green)
                iconView?.setImageResource(R.drawable.ic_trophy)
                iconView?.setColorFilter(ContextCompat.getColor(this, R.color.green_primary))
                titleView?.setTextColor(ContextCompat.getColor(this, R.color.text_dark))
                descView?.setTextColor(ContextCompat.getColor(this, R.color.green_primary))
                descView?.text = "Terbuka • ${badge.nama}"
            } else {
                iconView?.setBackgroundResource(R.drawable.bg_icon_white)
                iconView?.setImageResource(R.drawable.ic_lock)
                iconView?.setColorFilter(ContextCompat.getColor(this, R.color.text_grey))
                titleView?.setTextColor(ContextCompat.getColor(this, R.color.text_grey))
                descView?.setTextColor(ContextCompat.getColor(this, R.color.text_grey))
                descView?.text = badge.deskripsi.ifBlank { "Capai $target hari Subuh berjamaah berturut-turut untuk membuka lencana ini." }
            }
            titleView?.text = badge.nama
            return
        }

        card.setBackgroundResource(if (badge.terbuka) R.drawable.bg_card else R.drawable.bg_card_locked)
        val iconView = card.getChildAt(0) as? ImageView
        val titleView = card.getChildAt(1) as? TextView
        val thirdView = card.getChildAt(2)

        titleView?.text = badge.nama
        if (badge.terbuka) {
            titleView?.setTextColor(ContextCompat.getColor(this, R.color.text_dark))
            val (bgIcon, icRes, tintColor) = when (target) {
                14 -> Triple(R.drawable.bg_icon_green, R.drawable.ic_award, R.color.green_primary)
                30, 60 -> Triple(R.drawable.bg_icon_orange, R.drawable.ic_trophy, R.color.gold)
                else -> Triple(R.drawable.bg_icon_orange, R.drawable.ic_medal, R.color.gold)
            }
            iconView?.setBackgroundResource(bgIcon)
            iconView?.setImageResource(icRes)
            iconView?.setColorFilter(ContextCompat.getColor(this, tintColor))

            if (thirdView is TextView) {
                thirdView.text = "Terbuka"
                thirdView.setTextColor(ContextCompat.getColor(this, R.color.green_primary))
            } else if (thirdView is LinearLayout) {
                thirdView.visibility = View.VISIBLE
            }
        } else {
            titleView?.setTextColor(ContextCompat.getColor(this, R.color.text_grey))
            iconView?.setBackgroundResource(R.drawable.bg_icon_white)
            iconView?.setImageResource(R.drawable.ic_lock)
            iconView?.setColorFilter(ContextCompat.getColor(this, R.color.text_grey))

            if (thirdView is TextView) {
                thirdView.text = badge.deskripsi.ifBlank { "Capai $target hari Subuh berjamaah" }
                thirdView.setTextColor(ContextCompat.getColor(this, R.color.text_grey))
            } else if (thirdView is LinearLayout) {
                // Ganti pill "Terbuka" menjadi teks syarat terkunci
                card.removeView(thirdView)
                card.addView(TextView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(4) }
                    gravity = Gravity.CENTER
                    text = badge.deskripsi.ifBlank { "Capai $target hari Subuh berjamaah" }
                    setTextColor(ContextCompat.getColor(this@StreakLencanaActivity, R.color.text_grey))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                })
            }
        }
    }

    private fun handleApiError(error: ApiError) {
        if (error.code == "UNAUTHORIZED") {
            sessionManager.clearSession()
            redirectToAuth()
            return
        }
        Toast.makeText(this, error.message, Toast.LENGTH_LONG).show()
    }

    private fun redirectToAuth() {
        startActivity(Intent(this, AuthActivity::class.java))
        finish()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
