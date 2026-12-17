package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView

class ProfilActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profil)

        findViewById<View>(R.id.menuTentang).setOnClickListener {
            startActivity(Intent(this, TentangActivity::class.java))
        }

        mapOf(
            R.id.anak1 to "Ahmad Fauzan",
            R.id.anak2 to "Siti Aisyah",
            R.id.menuUbahProfil to "Ubah Profil",
            R.id.menuSandi to "Ganti Kata Sandi",
            R.id.menuNotif to "Pengaturan Notifikasi"
        ).forEach { (id, label) ->
            findViewById<View>(id).setOnClickListener {
                Toast.makeText(this, label, Toast.LENGTH_SHORT).show() // TODO: navigasi
            }
        }

        findViewById<View>(R.id.btnKeluar).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Keluar")
                .setMessage("Yakin ingin keluar dari akun?")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Keluar") { _, _ ->
                    com.example.monitra.api.SessionManager(this).clearSession()
                    startActivity(
                        Intent(this, AuthActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    )
                }
                .show()
        }

        findViewById<BottomNavigationView>(R.id.bottomNav).apply {
            selectedItemId = R.id.nav_profil
            setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_beranda -> {
                        startActivity(Intent(this@ProfilActivity, BerandaActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_progres -> {
                        startActivity(Intent(this@ProfilActivity, SkorKarakterActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_perizinan -> {
                        startActivity(Intent(this@ProfilActivity, PerizinanActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_tagihan -> {
                        startActivity(Intent(this@ProfilActivity, TagihanActivity::class.java))
                        finish()
                        true
                    }
                    R.id.nav_profil -> true
                    else -> true
                }
            }
        }
    }
}