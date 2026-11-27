package com.safeguard.trustnet

import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Vibrator
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class FakeCallActivity : AppCompatActivity() {

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fake_call)

        val callerName = intent.getStringExtra("CALLER_NAME") ?: "Mom"
        val callerNumber = intent.getStringExtra("CALLER_NUMBER") ?: "+91 98765 43210"

        findViewById<TextView>(R.id.callerName).text = callerName
        findViewById<TextView>(R.id.callerNumber).text = callerNumber

        startRinging()

        findViewById<Button>(R.id.acceptButton).setOnClickListener {
            stopRinging()
            finish()
        }

        findViewById<Button>(R.id.rejectButton).setOnClickListener {
            stopRinging()
            finish()
        }

        Handler(Looper.getMainLooper()).postDelayed({
            stopRinging()
            finish()
        }, 30000)
    }

    private fun startRinging() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(this, uri)
            ringtone?.play()

            vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
            vibrator?.vibrate(longArrayOf(0, 500, 500), 0)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopRinging() {
        ringtone?.stop()
        vibrator?.cancel()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopRinging()
    }
}