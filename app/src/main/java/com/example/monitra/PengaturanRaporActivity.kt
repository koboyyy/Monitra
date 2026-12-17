package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.SessionManager

class PengaturanRaporActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager
    private lateinit var etHari: EditText
    private lateinit var etJam: EditText
    private lateinit var etSiapkanJamSebelum: EditText
    private lateinit var etPesanPembuka: EditText
    private lateinit var btnSimpanPengaturan: Button

    private var accessToken: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pengaturan_rapor)

        sessionManager = SessionManager(this)
        accessToken = sessionManager.getAccessToken().orEmpty()
        if (accessToken.isBlank()) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        etHari = findViewById(R.id.etHari)
        etJam = findViewById(R.id.etJam)
        etSiapkanJamSebelum = findViewById(R.id.etSiapkanJamSebelum)
        etPesanPembuka = findViewById(R.id.etPesanPembuka)
        btnSimpanPengaturan = findViewById(R.id.btnSimpanPengaturan)

        btnSimpanPengaturan.setOnClickListener { simpanPengaturan() }

        loadPengaturan()
    }

    private fun loadPengaturan() {
        btnSimpanPengaturan.isEnabled = false
        ApiClient.getPengaturanRapor(accessToken) { result ->
            btnSimpanPengaturan.isEnabled = true
            when (result) {
                is ApiResult.Success -> {
                    val d = result.data
                    etHari.setText(d.hari.toString())
                    etJam.setText(d.jam)
                    etSiapkanJamSebelum.setText(d.siapkanJamSebelum.toString())
                    etPesanPembuka.setText(d.pesanPembuka)
                }
                is ApiResult.Error -> {
                    Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun simpanPengaturan() {
        val hari = etHari.text.toString().trim().toIntOrNull()
        val jam = etJam.text.toString().trim()
        val siapkan = etSiapkanJamSebelum.text.toString().trim().toIntOrNull()
        val pesan = etPesanPembuka.text.toString().trim()

        if (hari == null || hari !in 1..7) {
            Toast.makeText(this, "Hari harus bernilai 1 sampai 7.", Toast.LENGTH_SHORT).show()
            return
        }
        if (jam.isEmpty()) {
            Toast.makeText(this, "Jam tidak boleh kosong.", Toast.LENGTH_SHORT).show()
            return
        }
        if (siapkan == null || siapkan < 0) {
            Toast.makeText(this, "Siapkan jam sebelum tidak valid.", Toast.LENGTH_SHORT).show()
            return
        }

        btnSimpanPengaturan.isEnabled = false
        btnSimpanPengaturan.text = "Menyimpan..."
        ApiClient.updatePengaturanRapor(accessToken, hari, jam, pesan, siapkan) { result ->
            btnSimpanPengaturan.isEnabled = true
            btnSimpanPengaturan.text = "Simpan Pengaturan"
            when (result) {
                is ApiResult.Success -> {
                    Toast.makeText(this, "Pengaturan rapor berhasil disimpan.", Toast.LENGTH_SHORT).show()
                    finish()
                }
                is ApiResult.Error -> {
                    Toast.makeText(this, result.error.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
