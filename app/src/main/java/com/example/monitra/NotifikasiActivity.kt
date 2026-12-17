package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.NotifikasiItem
import com.example.monitra.api.SantriData
import com.example.monitra.api.SessionManager
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.format.DateTimeFormatter
import java.util.Locale

class NotifikasiActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager
    private lateinit var accessToken: String
    private lateinit var notificationContainer: LinearLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var markAllRead: TextView
    private var notifications: List<NotifikasiItem> = emptyList()
    private var firstResume = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifikasi)

        sessionManager = SessionManager(this)
        accessToken = sessionManager.getAccessToken().orEmpty()
        if (accessToken.isBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        notificationContainer = findViewById(R.id.containerNotifications)
        progressBar = findViewById(R.id.progressNotifications)
        markAllRead = findViewById(R.id.actionMarkAllRead)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        markAllRead.setOnClickListener { markAllNotificationsRead() }
        loadNotifications()
    }

    override fun onResume() {
        super.onResume()
        if (firstResume) {
            firstResume = false
        } else if (::accessToken.isInitialized && accessToken.isNotBlank()) {
            loadNotifications()
        }
    }

    private fun loadNotifications() {
        progressBar.visibility = View.VISIBLE
        notificationContainer.removeAllViews()
        markAllRead.visibility = View.GONE
        loadNotificationPage(1, mutableListOf())
    }

    private fun loadNotificationPage(page: Int, collected: MutableList<NotifikasiItem>) {
        ApiClient.getNotifications(accessToken, page = page, perPage = PAGE_SIZE) { result ->
            when (result) {
                is ApiResult.Success -> {
                    collected.addAll(result.data.data)
                    if (collected.size < result.data.meta.total && result.data.data.isNotEmpty()) {
                        loadNotificationPage(page + 1, collected)
                    } else {
                        progressBar.visibility = View.GONE
                        notifications = collected
                        renderNotifications()
                    }
                }
                is ApiResult.Error -> {
                    progressBar.visibility = View.GONE
                    showMessage(
                        "Gagal memuat notifikasi.\n${result.error.message}",
                        retry = true
                    )
                }
            }
        }
    }

    private fun renderNotifications() {
        notificationContainer.removeAllViews()
        markAllRead.visibility = if (notifications.any { !it.isRead }) View.VISIBLE else View.GONE

        if (notifications.isEmpty()) {
            showMessage("Belum ada notifikasi.")
            return
        }

        val groups = linkedMapOf<String, MutableList<NotifikasiItem>>()
        notifications.forEach { item ->
            val label = groupLabel(item.createdAt)
            groups.getOrPut(label) { mutableListOf() }.add(item)
        }

        groups.forEach { (label, items) ->
            val heading = TextView(this).apply {
                text = label
                setTextColor(ContextCompat.getColor(context, R.color.text_grey))
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (notificationContainer.childCount > 0) topMargin = dp(24)
                }
            }
            notificationContainer.addView(heading)

            items.forEachIndexed { index, item ->
                val card = LayoutInflater.from(this)
                    .inflate(R.layout.item_notification, notificationContainer, false)
                bindNotificationCard(card, item)
                (card.layoutParams as LinearLayout.LayoutParams).apply {
                    topMargin = if (index == 0) dp(10) else dp(8)
                }
                card.setOnClickListener { onNotificationTapped(item) }
                notificationContainer.addView(card)
            }
        }
    }

    private fun bindNotificationCard(card: View, item: NotifikasiItem) {
        val (icon, background, tint) = iconStyle(item)
        card.findViewById<ImageView>(R.id.notificationIcon).apply {
            setImageResource(icon)
            setBackgroundResource(background)
            imageTintList = ContextCompat.getColorStateList(context, tint)
        }
        card.findViewById<TextView>(R.id.tvNotificationTitle).text = item.judul
        card.findViewById<TextView>(R.id.tvNotificationBody).text = item.isi
        card.findViewById<TextView>(R.id.tvNotificationTime).text = formatTimestamp(item.createdAt)
        card.findViewById<View>(R.id.unreadDot).visibility =
            if (item.isRead) View.GONE else View.VISIBLE
    }

    private fun markAllNotificationsRead() {
        markAllRead.isEnabled = false
        ApiClient.markAllNotificationsRead(accessToken) { result ->
            markAllRead.isEnabled = true
            when (result) {
                is ApiResult.Success -> {
                    notifications = notifications.map { it.copy(isRead = true) }
                    renderNotifications()
                }
                is ApiResult.Error -> toast("Gagal menandai notifikasi: ${result.error.message}")
            }
        }
    }

    private fun onNotificationTapped(item: NotifikasiItem) {
        if (!item.isRead) {
            ApiClient.markNotificationRead(accessToken, item.id) { result ->
                when (result) {
                    is ApiResult.Success -> {
                        notifications = notifications.map {
                            if (it.id == item.id) result.data else it
                        }
                        renderNotifications()
                    }
                    is ApiResult.Error -> toast("Gagal menandai notifikasi: ${result.error.message}")
                }
            }
        }
        openRelatedPage(item)
    }

    private fun openRelatedPage(item: NotifikasiItem) {
        val reference = (item.refType?.takeIf(String::isNotBlank) ?: item.tipe)
            .lowercase(Locale.ROOT)
        when {
            reference.contains("perizinan") || reference.contains("izin") ->
                startActivity(Intent(this, PerizinanActivity::class.java))
            reference.contains("rapor") ->
                openChildRelatedPage(isRapor = true)
            reference.contains("kehadiran") ||
                reference.contains("aktivitas") ||
                reference.contains("pelanggaran") ->
                openChildRelatedPage(isRapor = false)
            else -> {
                toast("Halaman terkait belum tersedia.")
                finish()
            }
        }
    }

    private fun openChildRelatedPage(isRapor: Boolean) {
        ApiClient.getAllWaliSantri(accessToken) { result ->
            when (result) {
                is ApiResult.Success -> {
                    val santri = result.data.firstOrNull()
                    if (santri == null) {
                        toast("Belum ada data santri.")
                    } else {
                        startActivity(createChildIntent(santri, isRapor))
                    }
                }
                is ApiResult.Error -> toast("Gagal membuka halaman terkait: ${result.error.message}")
            }
        }
    }

    private fun createChildIntent(santri: SantriData, isRapor: Boolean): Intent {
        return if (isRapor) {
            Intent(this, RaporWaliActivity::class.java).apply {
                putExtra(RaporWaliActivity.EXTRA_SANTRI_ID, santri.id)
                putExtra(RaporWaliActivity.EXTRA_SANTRI_NAMA, santri.nama)
                putExtra(RaporWaliActivity.EXTRA_SANTRI_KELAS, santri.kelas?.nama ?: "-")
            }
        } else {
            Intent(this, SkorKarakterActivity::class.java).apply {
                putExtra(SkorKarakterActivity.EXTRA_SANTRI_ID, santri.id)
                putExtra(SkorKarakterActivity.EXTRA_SANTRI_NAMA, santri.nama)
                putExtra(SkorKarakterActivity.EXTRA_SANTRI_KELAS, santri.kelas?.nama ?: "-")
            }
        }
    }

    private fun showMessage(message: String, retry: Boolean = false) {
        notificationContainer.removeAllViews()
        notificationContainer.addView(TextView(this).apply {
            text = if (retry) "$message\nKetuk untuk mencoba lagi." else message
            gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(context, R.color.text_grey))
            textSize = 14f
            setPadding(dp(16), dp(28), dp(16), dp(28))
            if (retry) {
                setOnClickListener { loadNotifications() }
            }
        })
    }

    private fun groupLabel(createdAt: String?): String {
        val date = parseDate(createdAt) ?: return "Lainnya"
        val today = LocalDate.now(JAKARTA)
        return when (date) {
            today -> "Hari Ini"
            today.minusDays(1) -> "Kemarin"
            else -> date.format(OTHER_DAY_FORMAT)
        }
    }

    private fun formatTimestamp(createdAt: String?): String {
        val value = createdAt ?: return ""
        val zoned = parseZonedDateTime(value) ?: return value
        val time = zoned.format(TIME_FORMAT)
        val today = LocalDate.now(JAKARTA)
        return when (zoned.toLocalDate()) {
            today -> time
            today.minusDays(1) -> "Kemarin, $time"
            else -> time
        }
    }

    private fun parseDate(createdAt: String?): LocalDate? =
        createdAt?.let(::parseZonedDateTime)?.toLocalDate()

    private fun parseZonedDateTime(createdAt: String): java.time.ZonedDateTime? {
        return try {
            OffsetDateTime.parse(createdAt).atZoneSameInstant(JAKARTA)
        } catch (_: DateTimeParseException) {
            try {
                LocalDateTime.parse(createdAt).atZone(JAKARTA)
            } catch (_: DateTimeParseException) {
                try {
                    Instant.parse(createdAt).atZone(JAKARTA)
                } catch (_: DateTimeParseException) {
                    null
                }
            }
        }
    }

    private fun iconStyle(item: NotifikasiItem): Triple<Int, Int, Int> {
        val type = "${item.refType.orEmpty()} ${item.tipe}".lowercase(Locale.ROOT)
        return when {
            type.contains("izin") || type.contains("perizinan") ->
                Triple(R.drawable.ic_event_note, R.drawable.bg_notification_icon_blue, R.color.notification_blue)
            type.contains("pendampingan") || type.contains("pembinaan") ->
                Triple(R.drawable.ic_favorite, R.drawable.bg_notification_icon_orange, R.color.notification_orange)
            type.contains("tagihan") ->
                Triple(R.drawable.ic_notifications, R.drawable.bg_notification_icon_orange, R.color.notification_orange)
            type.contains("rapor") ->
                Triple(R.drawable.ic_description, R.drawable.bg_notification_icon_green, R.color.green_primary)
            type.contains("pembayaran") ->
                Triple(R.drawable.ic_check_circle_outline, R.drawable.bg_notification_icon_green, R.color.green_dark)
            else ->
                Triple(R.drawable.ic_notifications, R.drawable.bg_notification_icon_green, R.color.green_primary)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object {
        private const val PAGE_SIZE = 100
        private val JAKARTA = ZoneId.of("Asia/Jakarta")
        private val INDONESIAN = Locale.forLanguageTag("id-ID")
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm 'WIB'", INDONESIAN)
        private val OTHER_DAY_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, d MMMM", INDONESIAN)
    }
}
