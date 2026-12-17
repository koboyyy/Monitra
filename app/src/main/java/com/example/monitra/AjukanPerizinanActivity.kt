package com.example.monitra

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.SantriData
import com.example.monitra.api.SessionManager
import java.io.File
import java.util.Calendar

class AjukanPerizinanActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MODE_EDIT = "extra_mode_edit"
        const val EXTRA_PERIZINAN_ID = "extra_perizinan_id"
        const val EXTRA_SANTRI_ID = "extra_santri_id"
        const val EXTRA_JENIS_IZIN = "extra_jenis_izin"
        const val EXTRA_WAKTU_MULAI = "extra_waktu_mulai"
        const val EXTRA_WAKTU_SELESAI = "extra_waktu_selesai"
        const val EXTRA_ALASAN = "extra_alasan"
        const val EXTRA_LAMPIRAN_NAMA = "extra_lampiran_nama"
        private const val MAX_FILE_BYTES = 5L * 1024L * 1024L
    }

    private lateinit var sessionManager: SessionManager
    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvModeBadge: TextView
    private lateinit var spinnerSantri: Spinner
    private lateinit var chipKeluar: TextView
    private lateinit var chipPulang: TextView
    private lateinit var chipSakit: TextView
    private lateinit var tvWaktuMulai: TextView
    private lateinit var tvWaktuSelesai: TextView
    private lateinit var tvValidationHint: TextView
    private lateinit var etAlasan: EditText
    private lateinit var tvUploadTitle: TextView
    private lateinit var tvUploadSub: TextView
    private lateinit var btnSubmit: Button

    private var accessToken: String = ""
    private var isEditMode: Boolean = false
    private var perizinanId: Int = -1
    private var preselectedSantriId: Int = -1

    private var santriList: List<SantriData> = emptyList()
    private var selectedJenis: String = "pulang"
    private val calMulai: Calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 8)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    private val calSelesai: Calendar = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 17)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private var selectedFile: File? = null
    private var selectedMimeType: String? = null

    private val pickFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            handleSelectedUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajukan_perizinan)

        sessionManager = SessionManager(this)
        accessToken = sessionManager.getAccessToken().orEmpty()
        if (accessToken.isBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        isEditMode = intent.getBooleanExtra(EXTRA_MODE_EDIT, false)
        perizinanId = intent.getIntExtra(EXTRA_PERIZINAN_ID, -1)
        preselectedSantriId = intent.getIntExtra(EXTRA_SANTRI_ID, -1)

        bindViews()
        styleRequiredLabels()
        applyInitialValues()
        setupListeners()
        loadSantriList()
    }

    private fun bindViews() {
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle)
        tvModeBadge = findViewById(R.id.tvModeBadge)
        spinnerSantri = findViewById(R.id.spinnerSantri)
        chipKeluar = findViewById(R.id.chipKeluar)
        chipPulang = findViewById(R.id.chipPulang)
        chipSakit = findViewById(R.id.chipSakit)
        tvWaktuMulai = findViewById(R.id.tvWaktuMulai)
        tvWaktuSelesai = findViewById(R.id.tvWaktuSelesai)
        tvValidationHint = findViewById(R.id.tvValidationHint)
        etAlasan = findViewById(R.id.etAlasan)
        tvUploadTitle = findViewById(R.id.tvUploadTitle)
        tvUploadSub = findViewById(R.id.tvUploadSub)
        btnSubmit = findViewById(R.id.btnSubmit)
    }

    private fun styleRequiredLabels() {
        val red = ContextCompat.getColor(this, R.color.red_logout)
        listOf(
            R.id.lblPilihAnak,
            R.id.lblJenisIzin,
            R.id.lblMulai,
            R.id.lblSelesai,
            R.id.lblAlasan
        ).forEach { id ->
            val tv = findViewById<TextView>(id)
            val text = tv.text.toString()
            val starIndex = text.indexOf('*')
            if (starIndex >= 0) {
                val spannable = SpannableString(text)
                spannable.setSpan(
                    ForegroundColorSpan(red),
                    starIndex,
                    starIndex + 1,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                tv.text = spannable
            }
        }
    }

    private fun applyInitialValues() {
        if (isEditMode) {
            tvHeaderTitle.text = "Ubah Perizinan"
            tvModeBadge.text = "Mode: Ubah"
            btnSubmit.text = "Simpan Perubahan"

            val jenis = intent.getStringExtra(EXTRA_JENIS_IZIN)?.lowercase().orEmpty()
            if (jenis in listOf("keluar", "pulang", "sakit")) {
                selectedJenis = jenis
            }
            PerizinanFormatters.parseDate(intent.getStringExtra(EXTRA_WAKTU_MULAI))?.let {
                calMulai.time = it
            }
            PerizinanFormatters.parseDate(intent.getStringExtra(EXTRA_WAKTU_SELESAI))?.let {
                calSelesai.time = it
            }
            etAlasan.setText(intent.getStringExtra(EXTRA_ALASAN).orEmpty())

            val existingLampiran = intent.getStringExtra(EXTRA_LAMPIRAN_NAMA)
            if (!existingLampiran.isNullOrBlank()) {
                tvUploadTitle.text = existingLampiran
                tvUploadSub.text = "Ketuk untuk mengganti lampiran (maks. 5 MB)"
            }
        } else {
            tvHeaderTitle.text = "Ajukan Perizinan"
            tvModeBadge.text = "Mode: Ajukan"
            btnSubmit.text = "Kirim Pengajuan"
        }

        updateJenisChips()
        updateDateTexts()
    }

    private fun setupListeners() {
        chipKeluar.setOnClickListener {
            selectedJenis = "keluar"
            updateJenisChips()
        }
        chipPulang.setOnClickListener {
            selectedJenis = "pulang"
            updateJenisChips()
        }
        chipSakit.setOnClickListener {
            selectedJenis = "sakit"
            updateJenisChips()
        }

        tvWaktuMulai.setOnClickListener {
            pickDateTime(calMulai) {
                updateDateTexts()
                validateTimeRange()
            }
        }

        tvWaktuSelesai.setOnClickListener {
            pickDateTime(calSelesai) {
                updateDateTexts()
                validateTimeRange()
            }
        }

        findViewById<View>(R.id.boxUpload).setOnClickListener {
            pickFileLauncher.launch(arrayOf("image/*", "application/pdf"))
        }

        btnSubmit.setOnClickListener { submitForm() }
    }

    private fun updateJenisChips() {
        val chips = mapOf(
            "keluar" to chipKeluar,
            "pulang" to chipPulang,
            "sakit" to chipSakit
        )
        chips.forEach { (key, view) ->
            if (key == selectedJenis) {
                view.setBackgroundResource(R.drawable.bg_button)
                view.setTextColor(ContextCompat.getColor(this, R.color.white))
            } else {
                view.setBackgroundResource(R.drawable.bg_input_box)
                view.setTextColor(ContextCompat.getColor(this, R.color.text_dark))
            }
        }
    }

    private fun updateDateTexts() {
        tvWaktuMulai.text = PerizinanFormatters.formatPickerDisplay(calMulai)
        tvWaktuSelesai.text = PerizinanFormatters.formatPickerDisplay(calSelesai)
    }

    private fun validateTimeRange(): Boolean {
        val valid = calSelesai.timeInMillis > calMulai.timeInMillis
        tvValidationHint.setTextColor(
            ContextCompat.getColor(this, if (valid) R.color.text_grey else R.color.error_text)
        )
        return valid
    }

    private fun pickDateTime(target: Calendar, onPicked: () -> Unit) {
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                target.set(Calendar.YEAR, year)
                target.set(Calendar.MONTH, month)
                target.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                TimePickerDialog(
                    this,
                    { _, hourOfDay, minute ->
                        target.set(Calendar.HOUR_OF_DAY, hourOfDay)
                        target.set(Calendar.MINUTE, minute)
                        target.set(Calendar.SECOND, 0)
                        onPicked()
                    },
                    target.get(Calendar.HOUR_OF_DAY),
                    target.get(Calendar.MINUTE),
                    true
                ).show()
            },
            target.get(Calendar.YEAR),
            target.get(Calendar.MONTH),
            target.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun loadSantriList() {
        ApiClient.getAllWaliSantri(accessToken) { result ->
            when (result) {
                is ApiResult.Success -> {
                    santriList = result.data
                    if (santriList.isEmpty()) {
                        Toast.makeText(this, "Belum ada santri terhubung dengan akun ini.", Toast.LENGTH_LONG).show()
                        return@getAllWaliSantri
                    }
                    val labels = santriList.map { s ->
                        val kelas = s.kelas?.nama ?: "-"
                        val asrama = s.asrama?.nama ?: "-"
                        "${s.nama} ($kelas • $asrama)"
                    }
                    val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
                        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    }
                    spinnerSantri.adapter = adapter
                    if (preselectedSantriId > 0) {
                        val idx = santriList.indexOfFirst { it.id == preselectedSantriId }
                        if (idx >= 0) spinnerSantri.setSelection(idx)
                    }
                }
                is ApiResult.Error -> {
                    Toast.makeText(this, "Gagal memuat daftar anak: ${result.error.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun handleSelectedUri(uri: Uri) {
        val resolver = contentResolver
        val mime = resolver.getType(uri)
        var fileName = "lampiran_${System.currentTimeMillis()}"
        var fileSize = -1L

        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { fileName = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    fileSize = cursor.getLong(sizeIdx)
                }
            }
        }

        if (fileSize > MAX_FILE_BYTES) {
            Toast.makeText(this, "Ukuran file maksimal 5 MB.", Toast.LENGTH_LONG).show()
            return
        }

        try {
            val destFile = File(cacheDir, fileName)
            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.length() > MAX_FILE_BYTES) {
                destFile.delete()
                Toast.makeText(this, "Ukuran file maksimal 5 MB.", Toast.LENGTH_LONG).show()
                return
            }
            selectedFile = destFile
            selectedMimeType = mime
            tvUploadTitle.text = fileName
            tvUploadSub.text = "File siap diunggah • Ketuk untuk mengganti"
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal membaca file lampiran.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun submitForm() {
        val selectedPos = spinnerSantri.selectedItemPosition
        val santri = santriList.getOrNull(selectedPos)
        if (santri == null) {
            Toast.makeText(this, "Silakan pilih anak terlebih dahulu.", Toast.LENGTH_SHORT).show()
            return
        }

        if (!validateTimeRange()) {
            Toast.makeText(this, "Waktu selesai harus setelah waktu mulai.", Toast.LENGTH_SHORT).show()
            return
        }

        val alasan = etAlasan.text.toString().trim()
        if (alasan.isBlank()) {
            etAlasan.error = "Alasan wajib diisi"
            etAlasan.requestFocus()
            return
        }

        val mulaiPada = PerizinanFormatters.toApiDateTimeString(calMulai)
        val selesaiPada = PerizinanFormatters.toApiDateTimeString(calSelesai)

        setSubmitting(true)

        if (isEditMode && perizinanId > 0) {
            ApiClient.updateWaliPerizinan(
                accessToken = accessToken,
                santriId = santri.id,
                perizinanId = perizinanId,
                jenis = selectedJenis,
                mulaiPada = mulaiPada,
                selesaiPada = selesaiPada,
                alasan = alasan,
                lampiranFile = selectedFile,
                lampiranMimeType = selectedMimeType
            ) { result ->
                setSubmitting(false)
                when (result) {
                    is ApiResult.Success -> {
                        Toast.makeText(this, result.data.message, Toast.LENGTH_SHORT).show()
                        setResult(RESULT_OK)
                        finish()
                    }
                    is ApiResult.Error -> {
                        val detailMsg = result.error.details.firstOrNull()?.message
                        Toast.makeText(this, detailMsg ?: result.error.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        } else {
            ApiClient.createWaliPerizinan(
                accessToken = accessToken,
                santriId = santri.id,
                jenis = selectedJenis,
                mulaiPada = mulaiPada,
                selesaiPada = selesaiPada,
                alasan = alasan,
                lampiranFile = selectedFile,
                lampiranMimeType = selectedMimeType
            ) { result ->
                setSubmitting(false)
                when (result) {
                    is ApiResult.Success -> {
                        Toast.makeText(this, result.data.message, Toast.LENGTH_SHORT).show()
                        setResult(RESULT_OK)
                        finish()
                    }
                    is ApiResult.Error -> {
                        val detailMsg = result.error.details.firstOrNull()?.message
                        Toast.makeText(this, detailMsg ?: result.error.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun setSubmitting(loading: Boolean) {
        btnSubmit.isEnabled = !loading
        btnSubmit.text = if (loading) {
            "Mengirim..."
        } else if (isEditMode) {
            "Simpan Perubahan"
        } else {
            "Kirim Pengajuan"
        }
    }
}
