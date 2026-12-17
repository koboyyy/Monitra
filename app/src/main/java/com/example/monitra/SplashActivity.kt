package com.example.monitra

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.example.monitra.api.SessionManager

class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        Handler(Looper.getMainLooper()).postDelayed({
            val sessionManager = SessionManager(this)
            val nextTarget = if (sessionManager.isLoggedIn()) {
                BerandaActivity::class.java
            } else {
                AuthActivity::class.java
            }
            startActivity(Intent(this, nextTarget))
            finish()
        }, 2500)
    }
}
