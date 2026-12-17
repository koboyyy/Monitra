package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.SessionManager

class AuthActivity : AppCompatActivity() {

    private lateinit var formMasuk: View
    private lateinit var formDaftar: View
    private lateinit var tabMasuk: TextView
    private lateinit var tabDaftar: TextView
    private lateinit var btnBack: ImageButton

    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_auth)

        sessionManager = SessionManager(this)

        formMasuk = findViewById(R.id.formMasuk)
        formDaftar = findViewById(R.id.formDaftar)
        tabMasuk = findViewById(R.id.tabMasuk)
        tabDaftar = findViewById(R.id.tabDaftar)
        btnBack = findViewById(R.id.btnBack)

        tabMasuk.setOnClickListener { showTab(true) }
        tabDaftar.setOnClickListener { showTab(false) }
        btnBack.setOnClickListener { showTab(true) }
        findViewById<View>(R.id.tvKeMasuk).setOnClickListener { showTab(true) }

        setupLogin()
        setupRegister()
    }

    private fun setupLogin() {
        val boxError = findViewById<LinearLayout>(R.id.boxError)
        val tvErrorTitle = boxError.getChildAt(0) as? TextView
        val tvErrorMessage = boxError.getChildAt(1) as? TextView
        val etEmail = findViewById<EditText>(R.id.etLoginEmail)
        val etPass = findViewById<EditText>(R.id.etLoginPassword)
        val btnMasuk = findViewById<Button>(R.id.btnMasuk)

        btnMasuk.setOnClickListener {
            val usernameOrEmail = etEmail.text.toString().trim()
            val pass = etPass.text.toString()

            if (usernameOrEmail.isEmpty()) {
                showLoginError(boxError, tvErrorTitle, tvErrorMessage, "Email/Username Kosong", "Silakan masukkan username atau email Anda.")
                return@setOnClickListener
            }
            if (pass.isEmpty()) {
                showLoginError(boxError, tvErrorTitle, tvErrorMessage, "Kata Sandi Kosong", "Silakan masukkan kata sandi Anda.")
                return@setOnClickListener
            }

            boxError.visibility = View.GONE
            btnMasuk.isEnabled = false
            btnMasuk.text = "Memproses..."

            ApiClient.login(usernameOrEmail, pass) { result ->
                btnMasuk.isEnabled = true
                btnMasuk.text = "Masuk"

                when (result) {
                    is ApiResult.Success -> {
                        val data = result.data
                        sessionManager.saveSession(
                            accessToken = data.accessToken,
                            refreshToken = data.refreshToken,
                            expiresIn = data.expiresIn,
                            user = data.user
                        )
                        toast("Selamat datang, ${data.user.name}!")
                        startActivity(Intent(this, BerandaActivity::class.java))
                        finish()
                    }
                    is ApiResult.Error -> {
                        val err = result.error
                        val detailMsg = if (err.details.isNotEmpty()) {
                            err.details.joinToString("\n") { "${it.field}: ${it.message}" }
                        } else {
                            err.message
                        }
                        showLoginError(boxError, tvErrorTitle, tvErrorMessage, "Gagal Masuk (${err.code})", detailMsg)
                    }
                }
            }
        }
    }

    private fun showLoginError(
        boxError: LinearLayout,
        titleView: TextView?,
        msgView: TextView?,
        title: String,
        message: String
    ) {
        boxError.visibility = View.VISIBLE
        titleView?.text = title
        msgView?.text = message
    }

    private fun setupRegister() {
        val etNama = findViewById<EditText>(R.id.etNama)
        val etNis = findViewById<EditText>(R.id.etNis)
        val etWa = findViewById<EditText>(R.id.etWa)
        val etDaftarEmail = findViewById<EditText>(R.id.etDaftarEmail)
        val etDaftarPassword = findViewById<EditText>(R.id.etDaftarPassword)
        val cbSetuju = findViewById<CheckBox>(R.id.cbSetuju)
        val btnDaftar = findViewById<Button>(R.id.btnDaftar)

        btnDaftar.setOnClickListener {
            val nama = etNama.text.toString().trim()
            val nis = etNis.text.toString().trim()
            val wa = etWa.text.toString().trim()
            val email = etDaftarEmail.text.toString().trim()
            val pass = etDaftarPassword.text.toString()
            val setuju = cbSetuju.isChecked

            when {
                nama.isEmpty() -> toast("Nama lengkap wali tidak boleh kosong")
                nis.isEmpty() -> toast("Nomor Induk Santri (NIS) tidak boleh kosong")
                wa.isEmpty() -> toast("Nomor WhatsApp tidak boleh kosong")
                email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                    toast("Masukkan alamat email yang valid")
                pass.length < 8 -> toast("Kata sandi minimal 8 karakter")
                !setuju -> toast("Setujui ketentuan layanan terlebih dahulu")
                else -> {
                    btnDaftar.isEnabled = false
                    btnDaftar.text = "Memproses..."

                    ApiClient.register(nama, nis, wa, email, pass) { result ->
                        btnDaftar.isEnabled = true
                        btnDaftar.text = "Daftar Akun"

                        when (result) {
                            is ApiResult.Success -> {
                                toast(result.data.message)
                                showTab(true)
                                findViewById<EditText>(R.id.etLoginEmail).setText(email)
                            }
                            is ApiResult.Error -> {
                                val err = result.error
                                val msg = if (err.details.isNotEmpty()) {
                                    err.details.joinToString("\n") { it.message }
                                } else {
                                    err.message
                                }
                                toast("Gagal pendaftaran: $msg")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showTab(masuk: Boolean) {
        formMasuk.visibility = if (masuk) View.VISIBLE else View.GONE
        formDaftar.visibility = if (masuk) View.GONE else View.VISIBLE
        btnBack.visibility = if (masuk) View.GONE else View.VISIBLE

        val selected = R.drawable.bg_tab_selected
        tabMasuk.setBackgroundResource(if (masuk) selected else 0)
        tabDaftar.setBackgroundResource(if (masuk) 0 else selected)
        tabMasuk.setTextColor(ContextCompat.getColor(this, if (masuk) R.color.primary else R.color.text_grey))
        tabDaftar.setTextColor(ContextCompat.getColor(this, if (masuk) R.color.text_grey else R.color.primary))
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
