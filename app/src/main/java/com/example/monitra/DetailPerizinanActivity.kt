package com.example.monitra

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.PerizinanItem
import com.example.monitra.api.SessionManager

class DetailPerizinanActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PERIZINAN_ID = "extra_perizinan_id"
        const val EXTRA_SANTRI_ID = "extra_santri_id"
    }

    private lateinit var sessionManager: SessionManager
    private lateinit var tvKodeIzin: TextView
    private lateinit var pillStatus: LinearLayout
    private lateinit var ivStatusIcon: ImageView
    private lateinit var tvStatus: TextView
    private lateinit var tvLoadingState: TextView
    private lateinit var contentContainer: LinearLayout

    private lateinit var tvSantriNama: TextView
    private lateinit var tvSantriMeta: TextView
    private lateinit var tvJenisIzin: TextView
    private lateinit var tvDurasi: TextView
    private lateinit var tvWaktuIzin: TextView
    private lateinit var tvAlasan: TextView
    private lateinit var sectionLampiran: LinearLayout
    private lateinit var boxLampiran: LinearLayout
    private lateinit var tvLampiranNama: TextView

    private lateinit var tvStepDiajukan: TextView
    private lateinit var ivStepDiproses: ImageView
    private lateinit var tvStepDiproses: TextView
    private lateinit var ivStepKeputusan: ImageView
    private lateinit var tvTitleKeputusan: TextView
    private lateinit var tvStepKeputusan: TextView
    private lateinit var tvCatatanUstadz: TextView
    private lateinit var actionButtonsContainer: LinearLayout

    private var accessToken: String = ""
    private var perizinanId: Int = -1
    private var santriId: Int = -1
    private var currentItem: PerizinanItem? = null

    private val editLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            loadDetail()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail_perizinan)

        sessionManager = SessionManager(this)
        accessToken = sessionManager.getAccessToken().orEmpty()
        if (accessToken.isBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        perizinanId = intent.getIntExtra(EXTRA_PERIZINAN_ID, -1)
        santriId = intent.getIntExtra(EXTRA_SANTRI_ID, -1)
        bindViews()

        if (perizinanId <= 0 || santriId <= 0) {
            showErrorState("Data perizinan atau santri tidak valid.")
            return
        }

        loadDetail()
    }

    private fun bindViews() {
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        tvKodeIzin = findViewById(R.id.tvKodeIzin)
        pillStatus = findViewById(R.id.pillStatus)
        ivStatusIcon = findViewById(R.id.ivStatusIcon)
        tvStatus = findViewById(R.id.tvStatus)
        tvLoadingState = findViewById(R.id.tvLoadingState)
        contentContainer = findViewById(R.id.contentContainer)

        tvSantriNama = findViewById(R.id.tvSantriNama)
        tvSantriMeta = findViewById(R.id.tvSantriMeta)
        tvJenisIzin = findViewById(R.id.tvJenisIzin)
        tvDurasi = findViewById(R.id.tvDurasi)
        tvWaktuIzin = findViewById(R.id.tvWaktuIzin)
        tvAlasan = findViewById(R.id.tvAlasan)
        sectionLampiran = findViewById(R.id.sectionLampiran)
        boxLampiran = findViewById(R.id.boxLampiran)
        tvLampiranNama = findViewById(R.id.tvLampiranNama)

        tvStepDiajukan = findViewById(R.id.tvStepDiajukan)
        ivStepDiproses = findViewById(R.id.ivStepDiproses)
        tvStepDiproses = findViewById(R.id.tvStepDiproses)
        ivStepKeputusan = findViewById(R.id.ivStepKeputusan)
        tvTitleKeputusan = findViewById(R.id.tvTitleKeputusan)
        tvStepKeputusan = findViewById(R.id.tvStepKeputusan)
        tvCatatanUstadz = findViewById(R.id.tvCatatanUstadz)
        actionButtonsContainer = findViewById(R.id.actionButtonsContainer)

        findViewById<View>(R.id.btnUbah).setOnClickListener {
            currentItem?.let { openEdit(it) }
        }
        findViewById<View>(R.id.btnHapus).setOnClickListener {
            currentItem?.let { confirmDelete(it) }
        }
    }

    private fun loadDetail() {
        tvLoadingState.visibility = View.VISIBLE
        tvLoadingState.text = "Memuat detail perizinan..."
        contentContainer.visibility = View.GONE

        ApiClient.getWaliPerizinanDetail(accessToken, santriId, perizinanId) { result ->
            when (result) {
                is ApiResult.Success -> {
                    tvLoadingState.visibility = View.GONE
                    contentContainer.visibility = View.VISIBLE
                    currentItem = result.data
                    renderDetail(result.data)
                }
                is ApiResult.Error -> {
                    showErrorState("Gagal memuat detail perizinan: ${result.error.message}")
                }
            }
        }
    }

    private fun showErrorState(message: String) {
        tvLoadingState.visibility = View.VISIBLE
        tvLoadingState.text = message
        contentContainer.visibility = View.GONE
    }

    private fun renderDetail(item: PerizinanItem) {
        tvKodeIzin.text = "ID #${item.kodeIzin}"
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

        tvSantriNama.text = item.santriNama
        val metaParts = mutableListOf<String>()
        item.kelasNama?.takeIf { it.isNotBlank() }?.let { metaParts.add(it) }
        item.asramaNama?.takeIf { it.isNotBlank() }?.let { metaParts.add("Asrama $it") }
        item.santriNis?.takeIf { it.isNotBlank() }?.let { metaParts.add("NIS $it") }
        tvSantriMeta.text = if (metaParts.isNotEmpty()) metaParts.joinToString(" • ") else "-"

        tvJenisIzin.text = PerizinanFormatters.formatJenisTitle(item.jenisIzin)
        tvDurasi.text = PerizinanFormatters.formatDuration(item.waktuMulai, item.waktuSelesai, item.durasiLabel)
        tvWaktuIzin.text = PerizinanFormatters.formatDetailRange(item.waktuMulai, item.waktuSelesai)
        tvAlasan.text = item.alasan.ifBlank { "-" }

        val lampiranLabel = item.lampiranNama ?: item.lampiranUrl?.substringAfterLast('/')
        if (!lampiranLabel.isNullOrBlank()) {
            sectionLampiran.visibility = View.VISIBLE
            tvLampiranNama.text = lampiranLabel
            boxLampiran.setOnClickListener {
                val url = item.lampiranUrl
                if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } else {
                    Toast.makeText(this, "Lampiran: $lampiranLabel", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            sectionLampiran.visibility = View.GONE
        }

        // Timeline Step 1: Diajukan
        val diajukanTime = item.diajukanAt?.let { PerizinanFormatters.formatFullDateTime(it) } ?: "Baru diajukan"
        val diajukanBy = item.diajukanOleh ?: sessionManager.getUser()?.name ?: "Wali Santri"
        tvStepDiajukan.text = "$diajukanTime • Oleh $diajukanBy"

        // Timeline Step 2 & 3
        val peninjau = item.diprosesOleh?.takeIf { it.isNotBlank() } ?: "pengasuh asrama"
        when (normalizedStatus) {
            "disetujui" -> {
                ivStepDiproses.setBackgroundResource(R.drawable.bg_pill_approved)
                ivStepDiproses.setImageResource(R.drawable.ic_check_circle_outline)
                ivStepDiproses.setColorFilter(ContextCompat.getColor(this, R.color.green_primary))
                tvStepDiproses.text = "Ditinjau oleh $peninjau"

                ivStepKeputusan.setBackgroundResource(R.drawable.bg_pill_approved)
                ivStepKeputusan.setImageResource(R.drawable.ic_check_circle_outline)
                ivStepKeputusan.setColorFilter(ContextCompat.getColor(this, R.color.green_primary))
                tvTitleKeputusan.text = "Disetujui"
                val diprosesAtText = item.diprosesAt?.let { PerizinanFormatters.formatFullDateTime(it) }
                tvStepKeputusan.text = if (diprosesAtText != null) {
                    "Disetujui pada $diprosesAtText"
                } else {
                    "Pengajuan izin telah disetujui."
                }
            }
            "ditolak" -> {
                ivStepDiproses.setBackgroundResource(R.drawable.bg_pill_approved)
                ivStepDiproses.setImageResource(R.drawable.ic_check_circle_outline)
                ivStepDiproses.setColorFilter(ContextCompat.getColor(this, R.color.green_primary))
                tvStepDiproses.text = "Ditinjau oleh $peninjau"

                ivStepKeputusan.setBackgroundResource(R.drawable.bg_pill_rejected)
                ivStepKeputusan.setImageResource(R.drawable.ic_close)
                ivStepKeputusan.setColorFilter(ContextCompat.getColor(this, R.color.error_text))
                tvTitleKeputusan.text = "Ditolak"
                val diprosesAtText = item.diprosesAt?.let { PerizinanFormatters.formatFullDateTime(it) }
                tvStepKeputusan.text = if (diprosesAtText != null) {
                    "Ditolak pada $diprosesAtText"
                } else {
                    "Pengajuan izin ditolak."
                }
            }
            "dibatalkan" -> {
                ivStepDiproses.setBackgroundResource(R.drawable.bg_pill_cancelled)
                ivStepDiproses.setImageResource(R.drawable.ic_cancel)
                ivStepDiproses.setColorFilter(ContextCompat.getColor(this, R.color.text_grey))
                tvStepDiproses.text = "Pengajuan dibatalkan sebelum diproses"

                ivStepKeputusan.setBackgroundResource(R.drawable.bg_pill_cancelled)
                ivStepKeputusan.setImageResource(R.drawable.ic_cancel)
                ivStepKeputusan.setColorFilter(ContextCompat.getColor(this, R.color.text_grey))
                tvTitleKeputusan.text = "Dibatalkan"
                tvStepKeputusan.text = "Dibatalkan oleh wali santri"
            }
            else -> {
                ivStepDiproses.setBackgroundResource(R.drawable.bg_pill_pending)
                ivStepDiproses.setImageResource(R.drawable.ic_schedule)
                ivStepDiproses.setColorFilter(ContextCompat.getColor(this, R.color.gold_dark))
                tvStepDiproses.text = "Sedang ditinjau oleh $peninjau"

                ivStepKeputusan.setBackgroundResource(R.drawable.bg_pill_cancelled)
                ivStepKeputusan.setImageResource(R.drawable.ic_hourglass)
                ivStepKeputusan.setColorFilter(ContextCompat.getColor(this, R.color.text_grey))
                tvTitleKeputusan.text = "Disetujui / Ditolak"
                tvStepKeputusan.text = "Menunggu keputusan akhir pengasuh asrama"
            }
        }

        tvCatatanUstadz.text = item.catatanUstadz?.takeIf { it.isNotBlank() }
            ?: "Belum ada catatan keputusan. Pengajuan akan dikonfirmasi paling lambat 1×24 jam."

        actionButtonsContainer.visibility = if (normalizedStatus == "menunggu") View.VISIBLE else View.GONE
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
        editLauncher.launch(intent)
    }

    private fun confirmDelete(item: PerizinanItem) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Pengajuan")
            .setMessage("Yakin ingin menghapus pengajuan ${PerizinanFormatters.formatJenisTitle(item.jenisIzin)} ini?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                ApiClient.deleteWaliPerizinan(accessToken, item.santriId, item.id) { result ->
                    when (result) {
                        is ApiResult.Success -> {
                            Toast.makeText(this, result.data.message, Toast.LENGTH_SHORT).show()
                            finish()
                        }
                        is ApiResult.Error -> {
                            Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            .show()
    }
}
