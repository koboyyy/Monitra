package com.example.monitra

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.QrisRequest
import com.example.monitra.api.SessionManager
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.Locale
import java.util.UUID

class PembayaranActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TAGIHAN_ID = "extra_tagihan_id"
        const val EXTRA_SANTRI_ID = "extra_qris_santri_id"
        const val EXTRA_SANTRI_NAMA = "extra_qris_santri_nama"
        const val EXTRA_TAGIHAN_JUDUL = "extra_qris_tagihan_judul"
        const val EXTRA_JUMLAH = "extra_qris_jumlah"
    }

    private var accessToken = ""
    private var santriId = 0
    private var tagihanId = 0
    private var qrisRequest: QrisRequest? = null
    private val createIdempotencyKey = UUID.randomUUID().toString()
    private val paymentIdempotencyKey = UUID.randomUUID().toString()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pembayaran)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        val session = SessionManager(this)
        accessToken = session.getAccessToken().orEmpty()
        santriId = intent.getIntExtra(EXTRA_SANTRI_ID, 0)
        tagihanId = intent.getIntExtra(EXTRA_TAGIHAN_ID, 0)
        val jumlah = intent.getLongExtra(EXTRA_JUMLAH, 0L)
        val userRole = session.getUser()?.role?.lowercase(Locale.ROOT)

        if (accessToken.isBlank() || userRole != "wali" || santriId <= 0 || tagihanId <= 0 || jumlah <= 0) {
            Toast.makeText(this, "Data tagihan atau akses wali tidak valid.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        findViewById<TextView>(R.id.tvTagihan).text =
            intent.getStringExtra(EXTRA_TAGIHAN_JUDUL).orEmpty().ifBlank { "Tagihan" }
        findViewById<TextView>(R.id.tvSantri).text =
            intent.getStringExtra(EXTRA_SANTRI_NAMA).orEmpty().ifBlank { "Santri" }
        findViewById<TextView>(R.id.tvJumlah).text = rp(jumlah)

        val metode = listOf(
            findViewById<TextView>(R.id.mVa),
            findViewById<TextView>(R.id.mQris),
            findViewById<TextView>(R.id.mEwallet)
        )
        metode.forEachIndexed { index, option ->
            option.setBackgroundResource(
                if (index == 1) R.drawable.bg_card_selected else R.drawable.bg_option
            )
            option.setOnClickListener {
                if (index != 1) {
                    Toast.makeText(this, "Metode pembayaran ini belum tersedia.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        findViewById<Button>(R.id.btnBuatQris).setOnClickListener { createQris(jumlah) }
        findViewById<Button>(R.id.btnCekStatus).setOnClickListener { checkQrisStatus() }
        findViewById<Button>(R.id.btnSimulasiBayar).setOnClickListener { simulatePayment() }
    }

    private fun createQris(jumlah: Long) {
        val button = findViewById<Button>(R.id.btnBuatQris)
        button.isEnabled = false
        button.text = "Membuat permintaan..."
        ApiClient.createWaliQrisRequest(
            accessToken = accessToken,
            santriId = santriId,
            tagihanId = tagihanId,
            jumlah = jumlah,
            idempotencyKey = createIdempotencyKey
        ) { result ->
            when (result) {
                is ApiResult.Success -> showRequest(result.data)
                is ApiResult.Error -> {
                    button.isEnabled = true
                    button.text = "Buat permintaan QRIS"
                    Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun checkQrisStatus() {
        val request = qrisRequest ?: return
        setStatusActionsEnabled(false)
        ApiClient.getWaliQrisRequest(accessToken, santriId, request.id) { result ->
            setStatusActionsEnabled(true)
            when (result) {
                is ApiResult.Success -> {
                    showRequest(result.data)
                    val message = when (result.data.status.lowercase(Locale.ROOT)) {
                        "pending" -> "Status terbaru: masih menunggu pembayaran."
                        "paid" -> "Pembayaran QRIS berhasil."
                        "expired" -> "Permintaan QRIS sudah kedaluwarsa."
                        "failed" -> "Pembayaran QRIS gagal."
                        else -> "Status pembayaran: ${result.data.status}"
                    }
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                }
                is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun simulatePayment() {
        val request = qrisRequest ?: return
        setStatusActionsEnabled(false)
        ApiClient.simulateWaliQrisPayment(
            accessToken = accessToken,
            santriId = santriId,
            qrisId = request.id,
            idempotencyKey = paymentIdempotencyKey
        ) { result ->
            setStatusActionsEnabled(true)
            when (result) {
                is ApiResult.Success -> showRequest(result.data)
                is ApiResult.Error -> Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showRequest(request: QrisRequest) {
        qrisRequest = request
        findViewById<View>(R.id.layoutQris).visibility = View.VISIBLE
        findViewById<Button>(R.id.btnBuatQris).visibility = View.GONE
        findViewById<TextView>(R.id.tvReference).text = request.reference
        findViewById<TextView>(R.id.tvQrPayload).text = request.qrPayload
        renderQrCode(request.qrPayload)
        findViewById<TextView>(R.id.tvExpiry).text =
            request.expiresAt?.let { "Berlaku sampai: $it" } ?: "Waktu kedaluwarsa tidak tersedia"
        findViewById<TextView>(R.id.tvMode).text = "Mode ${request.mode}"
        findViewById<TextView>(R.id.tvStatus).apply {
            text = when (request.status.lowercase(Locale.ROOT)) {
                "pending" -> "Menunggu pembayaran"
                "paid" -> "Pembayaran berhasil"
                "expired" -> "Permintaan kedaluwarsa"
                "failed" -> "Pembayaran gagal"
                else -> request.status
            }
        }
        findViewById<TextView>(R.id.tvPaymentInfo).text = request.pembayaranId?.let {
            "ID pembayaran: $it${request.paidAt?.let { paidAt -> "\nDibayar: $paidAt" }.orEmpty()}"
        }.orEmpty()
        findViewById<Button>(R.id.btnSimulasiBayar).visibility =
            if (request.status.equals("pending", ignoreCase = true)) View.VISIBLE else View.GONE
        setStatusActionsEnabled(true)
    }

    private fun renderQrCode(payload: String) {
        try {
            val matrix = QRCodeWriter().encode(
                payload,
                BarcodeFormat.QR_CODE,
                640,
                640,
                mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
            )
            val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.RGB_565)
            for (x in 0 until matrix.width) {
                for (y in 0 until matrix.height) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            findViewById<ImageView>(R.id.ivQrCode).setImageBitmap(bitmap)
        } catch (e: WriterException) {
            Log.e("PembayaranActivity", "Gagal membuat gambar QRIS", e)
            Toast.makeText(this, "Kode QR tidak dapat ditampilkan.", Toast.LENGTH_LONG).show()
        }
    }

    private fun setStatusActionsEnabled(enabled: Boolean) {
        findViewById<Button>(R.id.btnCekStatus).isEnabled = enabled
        findViewById<Button>(R.id.btnSimulasiBayar).isEnabled = enabled
    }
}
