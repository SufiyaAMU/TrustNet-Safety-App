package com.safeguard.trustnet

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import com.safeguard.trustnet.utils.setupHeader

class EmergencyHelplineActivity : AppCompatActivity() {

    private lateinit var cardPolice: CardView
    private lateinit var cardAmbulance: CardView
    private lateinit var cardFireBrigade: CardView
    private lateinit var cardWomenHelpline: CardView
    private lateinit var cardChildHelpline: CardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_emergency_helpline)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()
        setupHeader(R.string.helpline_title)

        initViews()
        setupListeners()
    }

    private fun initViews() {
        cardPolice = findViewById(R.id.cardPolice)
        cardAmbulance = findViewById(R.id.cardAmbulance)
        cardFireBrigade = findViewById(R.id.cardFireBrigade)
        cardWomenHelpline = findViewById(R.id.cardWomenHelpline)
        cardChildHelpline = findViewById(R.id.cardChildHelpline)
    }

    private fun setupListeners() {
        listOf(cardPolice, cardAmbulance, cardFireBrigade, cardWomenHelpline, cardChildHelpline)
            .forEach { it.applyPressAnimation() }

        cardPolice.setOnClickListener { makeCall("100") }
        cardAmbulance.setOnClickListener { makeCall("102") }
        cardFireBrigade.setOnClickListener { makeCall("101") }
        cardWomenHelpline.setOnClickListener { makeCall("1091") }
        cardChildHelpline.setOnClickListener { makeCall("1098") }
    }

    private fun makeCall(number: String) {
        try {
            val canCallDirectly = ContextCompat.checkSelfPermission(
                this, Manifest.permission.CALL_PHONE
            ) == PackageManager.PERMISSION_GRANTED

            // With permission: call right away. Without: open the dialer with the number filled in.
            val intent = Intent(if (canCallDirectly) Intent.ACTION_CALL else Intent.ACTION_DIAL)
            intent.data = Uri.parse("tel:$number")
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.helpline_call_failed), Toast.LENGTH_SHORT).show()
        }
    }
}
