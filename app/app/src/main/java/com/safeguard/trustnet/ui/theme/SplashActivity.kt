package com.safeguard.trustnet.ui.theme

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.safeguard.trustnet.MainActivity
import com.safeguard.trustnet.R
import com.safeguard.trustnet.utils.AuthManager
import com.safeguard.trustnet.utils.applySystemBarInsets

class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()

        // soft entrance animation for the logo
        val logo = findViewById<ImageView>(R.id.ivLogo)
        logo.alpha = 0f
        logo.scaleX = 0.7f
        logo.scaleY = 0.7f
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(700L).start()

        // app version at the bottom
        try {
            val versionName = packageManager.getPackageInfo(packageName, 0).versionName
            findViewById<TextView>(R.id.tvVersion).text = getString(R.string.about_version, versionName ?: "1.0")
        } catch (e: Exception) {
            findViewById<TextView>(R.id.tvVersion).text = getString(R.string.about_version, "1.0")
        }

        handler.postDelayed({
            // Returning users stay logged in - login is only shown to new / logged-out users
            val authManager = AuthManager(this)
            val intent = if (authManager.isLoggedIn()) {
                Intent(this, MainActivity::class.java)
            } else {
                Intent(this, LoginActivity::class.java)
            }
            startActivity(intent)
            finish()
        }, 2200L)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
