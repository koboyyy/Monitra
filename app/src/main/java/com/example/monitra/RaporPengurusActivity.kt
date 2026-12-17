package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.RaporMingguanItem
import com.example.monitra.api.SessionManager

class RaporPengurusActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager
    private lateinit var tvSubUser: TextView
    private lateinit var btnPengaturanRapor: Button
    private lateinit var etFilterKelasId: EditText
    private lateinit var etFilterStatus: EditText
    private lateinit var etFilterPeriode: EditText
    private lateinit var containerRaporPengurus: LinearLayout

    private var accessToken: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rapor_pengurus)

        sessionManager = SessionManager(this)
        accessToken = sessionManager.getAccessToken().orEmpty()
        if (accessToken.isBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        tvSubUser = findViewById(R.id.tvSubUser)
        btnPengaturanRapor = findViewById(R.id.btnPengaturanRapor)
        etFilterKelasId = findViewById(R.id.etFilterKelasId)
        etFilterStatus = findViewById(R.id.etFilterStatus)
        etFilterPeriode = findViewById(R.id.etFilterPeriode)
        containerRaporPengurus = findViewById(R.id.containerRaporPengurus)

        val user = sessionManager.getUser()
        tvSubUser.text = "${user?.name ?: "Pengurus"} (${user?.role ?: "-"})"

        val role = user?.role?.lowercase().orEmpty()
        btnPengaturanRapor.visibility = if (role == "admin") View.VISIBLE else View.GONE
        btnPengaturanRapor.setOnClickListener {
            startActivity(Intent(this, PengaturanRaporActivity::class.java))
        }

        findViewById<Button>(R.id.btnKeluar).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Keluar")
                .setMessage("Yakin ingin keluar dari akun?")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Keluar") { _, _ ->
                    sessionManager.clearSession()
                    startActivity(
                        Intent(this, AuthActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    )
                }
                .show()
        }

        findViewById<Button>(R.id.btnTerapkanFilter).setOnClickListener {
            loadRaporList()
        }

        loadRaporList()
    }

    override fun onResume() {
        super.onResume()
        if (accessToken.isNotBlank()) {
            loadRaporList()
        }
    }

    private fun loadRaporList() {
        val kelasId = etFilterKelasId.text.toString().trim().toIntOrNull()
        val status = etFilterStatus.text.toString().trim().takeIf { it.isNotEmpty() }
        val periode = etFilterPeriode.text.toString().trim().takeIf { it.isNotEmpty() }

        showMessageCard("Memuat daftar rapor mingguan...")
        ApiClient.getRaporMingguanList(
            accessToken = accessToken,
            kelasId = kelasId,
            status = status,
            periodeSelesai = periode
        ) { result ->
            when (result) {
                is ApiResult.Success -> renderList(result.data.data)
                is ApiResult.Error -> {
                    if (result.error.code == "UNAUTHORIZED" || result.error.code == "HTTP_401") {
                        sessionManager.clearSession()
                        startActivity(Intent(this, AuthActivity::class.java))
                        finish()
                    } else {
                        showMessageCard("Gagal memuat: ${result.error.message}")
                    }
                }
            }
        }
    }

    private fun renderList(items: List<RaporMingguanItem>) {
        containerRaporPengurus.removeAllViews()
        if (items.isEmpty()) {
            showMessageCard("Tidak ada rapor yang sesuai filter.")
            return
        }

        val dp6 = dpToPx(6)
        val dp12 = dpToPx(12)
        val dp16 = dpToPx(16)

        items.forEachIndexed { index, item ->
            val card = LinearLayout(this).apply {
                setBackgroundResource(R.drawable.bg_card)
                setPadding(dp16, dp16, dp16, dp16)
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = dp12
                }
            }

            val tvNama = TextView(this).apply {
                text = "${item.santriNama} (${item.kelasNama ?: "-"})"
                setTextColor(ContextCompat.getColor(context, R.color.text_dark))
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }

            val periode = when {
                !item.periodeMulai.isNullOrBlank() && !item.periodeSelesai.isNullOrBlank() ->
                    "${item.periodeMulai} s/d ${item.periodeSelesai}"
                !item.periodeSelesai.isNullOrBlank() -> "s/d ${item.periodeSelesai}"
                else -> "Rapor #${item.id}"
            }

            val tvMeta = TextView(this).apply {
                text = "$periode • Skor: ${item.skorKarakter.toInt()} • Status: ${item.status.uppercase()}"
                setTextColor(ContextCompat.getColor(context, R.color.green_primary))
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp6 }
            }

            card.addView(tvNama)
            card.addView(tvMeta)

            card.setOnClickListener {
                val intent = Intent(this, RaporDetailActivity::class.java).apply {
                    putExtra(RaporDetailActivity.EXTRA_MODE, RaporDetailActivity.MODE_PENGURUS)
                    putExtra(RaporDetailActivity.EXTRA_SANTRI_ID, item.santriId)
                    putExtra(RaporDetailActivity.EXTRA_RAPOR_ID, item.id)
                }
                startActivity(intent)
            }

            containerRaporPengurus.addView(card)
        }
    }

    private fun showMessageCard(msg: String) {
        containerRaporPengurus.removeAllViews()
        val dp16 = dpToPx(16)
        val card = LinearLayout(this).apply {
            setBackgroundResource(R.drawable.bg_card)
            setPadding(dp16, dp16, dp16, dp16)
            addView(TextView(context).apply {
                text = msg
                setTextColor(ContextCompat.getColor(context, R.color.text_grey))
                textSize = 14f
            })
        }
        containerRaporPengurus.addView(card)
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()
}
