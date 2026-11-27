package com.safeguard.trustnet

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import com.safeguard.trustnet.utils.setupHeader

class AboutAppActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about_app)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()
        setupHeader(R.string.about_title)

        // Version
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
        findViewById<TextView>(R.id.versionText).text = getString(R.string.about_version, version)

        // Share button
        val shareButton = findViewById<View>(R.id.shareButton)
        shareButton.applyPressAnimation(0.97f)
        shareButton.setOnClickListener {
            val shareIntent = Intent(Intent.ACTION_SEND)
            shareIntent.type = "text/plain"
            shareIntent.putExtra(Intent.EXTRA_TEXT, getString(R.string.about_share_text))
            startActivity(Intent.createChooser(shareIntent, getString(R.string.about_share_chooser)))
        }
    }
}
