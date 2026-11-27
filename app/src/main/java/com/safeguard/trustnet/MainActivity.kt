package com.safeguard.trustnet

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import com.safeguard.trustnet.database.AppDatabase
import com.safeguard.trustnet.ui.theme.SOSHistoryActivity
import com.safeguard.trustnet.utils.AppPreferences
import com.safeguard.trustnet.utils.AuthManager
import com.safeguard.trustnet.utils.PermissionHelper
import com.safeguard.trustnet.utils.ProfilePhotoHelper
import com.safeguard.trustnet.utils.ShakeDetector
import com.safeguard.trustnet.utils.animateEntrance
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var panicButton: MaterialButton
    private lateinit var trackingSwitch: SwitchMaterial
    private lateinit var shakeSwitch: SwitchMaterial
    private lateinit var contactCountText: TextView
    private lateinit var tvGreeting: TextView
    private lateinit var ivAvatar: ImageView
    private lateinit var sosPulseRing: View
    private lateinit var cardProfileBanner: CardView
    private lateinit var shakeDetector: ShakeDetector

    // kept (same name as before) - now the "SOS History" card
    lateinit var cardHistory: CardView

    private var pulseAnimator: ObjectAnimator? = null
    private var entranceDone = false

    private val trackingListener = CompoundButton.OnCheckedChangeListener { _, isChecked ->
        AppPreferences.setTrackingEnabled(this, isChecked)
        Toast.makeText(
            this,
            if (isChecked) getString(R.string.toast_gps_on) else getString(R.string.toast_gps_off),
            Toast.LENGTH_SHORT
        ).show()
    }

    private val shakeListener = CompoundButton.OnCheckedChangeListener { _, isChecked ->
        AppPreferences.setShakeEnabled(this, isChecked)
        if (isChecked) {
            shakeDetector.start()
            Toast.makeText(this, getString(R.string.toast_shake_on), Toast.LENGTH_SHORT).show()
        } else {
            shakeDetector.stop()
            Toast.makeText(this, getString(R.string.toast_shake_off), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()

        initViews()
        setupShakeDetector()
        setupListeners()
        checkAndRequestPermissions()
    }

    private fun initViews() {
        panicButton = findViewById(R.id.panicButton)
        trackingSwitch = findViewById(R.id.trackingSwitch)
        shakeSwitch = findViewById(R.id.shakeSwitch)
        contactCountText = findViewById(R.id.contactCountText)
        tvGreeting = findViewById(R.id.tvGreeting)
        ivAvatar = findViewById(R.id.ivAvatar)
        sosPulseRing = findViewById(R.id.sosPulseRing)
        cardProfileBanner = findViewById(R.id.cardProfileBanner)
        cardHistory = findViewById(R.id.cardHistory)
    }

    private fun setupShakeDetector() {
        shakeDetector = ShakeDetector(this) {
            runOnUiThread {
                if (AppPreferences.isShakeEnabled(this) && !isFinishing) {
                    Toast.makeText(this, getString(R.string.toast_shake_detected), Toast.LENGTH_SHORT).show()
                    // Same flow as the SOS button: 5-second countdown with Undo
                    SOSCountdownActivity.launch(this)
                }
            }
        }
    }

    private fun setupListeners() {
        // ---- SOS: opens the countdown screen (no confirmation dialog) ----
        panicButton.applyPressAnimation(0.94f)
        panicButton.setOnClickListener {
            SOSCountdownActivity.launch(this)
        }

        // ---- safety feature switches ----
        trackingSwitch.setOnCheckedChangeListener(trackingListener)
        shakeSwitch.setOnCheckedChangeListener(shakeListener)

        // ---- navigation cards ----
        bindCard(R.id.cardContacts) { startActivity(Intent(this, ContactsActivity::class.java)) }
        bindCard(R.id.cardHistory) { startActivity(Intent(this, SOSHistoryActivity::class.java)) }
        bindCard(R.id.cardFakeCall) { showFakeCallChooser() }
        bindCard(R.id.cardHelpline) { startActivity(Intent(this, EmergencyHelplineActivity::class.java)) }
        bindCard(R.id.cardProfile) { openProfile(false) }
        bindCard(R.id.cardSettings) { startActivity(Intent(this, SettingsActivity::class.java)) }
        bindCard(R.id.cardAbout) { startActivity(Intent(this, AboutAppActivity::class.java)) }
        bindCard(R.id.cardProfileBanner) { openProfile(true) }

        ivAvatar.setOnClickListener { openProfile(false) }
        findViewById<View>(R.id.btnSettingsTop).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun bindCard(id: Int, action: () -> Unit) {
        val card = findViewById<View>(id)
        card.applyPressAnimation()
        card.setOnClickListener { action() }
    }

    private fun openProfile(editMode: Boolean) {
        val intent = Intent(this, ProfileActivity::class.java)
        intent.putExtra(ProfileActivity.EXTRA_EDIT_MODE, editMode)
        startActivity(intent)
    }

    // ------------------------------------------------------------------ fake call

    private fun showFakeCallChooser() {
        val names = resources.getStringArray(R.array.fake_caller_names)
        val items = ArrayList<String>()
        names.forEach { items.add(it) }
        items.add(getString(R.string.fakecall_custom))

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.fakecall_choose_title)
            .setItems(items.toTypedArray()) { _, which ->
                if (which == names.size) {
                    showCustomCallerDialog()
                } else {
                    startFakeCall(names[which])
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun showCustomCallerDialog() {
        val input = EditText(this)
        input.hint = getString(R.string.fakecall_custom_hint)
        input.setSingleLine()

        val container = FrameLayout(this)
        val pad = (20 * resources.displayMetrics.density).toInt()
        container.setPadding(pad, pad / 2, pad, 0)
        container.addView(input)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.fakecall_custom_title)
            .setView(container)
            .setPositiveButton(R.string.fakecall_start) { _, _ ->
                val name = input.text.toString().trim()
                startFakeCall(if (name.isEmpty()) getString(R.string.fakecall_custom_hint) else name)
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun startFakeCall(callerName: String) {
        val intent = Intent(this, FakeCallActivity::class.java)
        intent.putExtra("CALLER_NAME", callerName)
        startActivity(intent)
    }

    // ------------------------------------------------------------------ lifecycle

    override fun onResume() {
        super.onResume()
        syncSwitches()
        if (AppPreferences.isShakeEnabled(this)) {
            shakeDetector.start()
        }
        updateContactCount()
        loadHeader()
        startPulse()

        if (!entranceDone) {
            entranceDone = true
            listOf<View>(
                findViewById(R.id.layoutHeader),
                findViewById(R.id.cardSosHero),
                findViewById(R.id.cardFeatures),
                findViewById(R.id.layoutGrid),
                findViewById(R.id.cardAbout)
            ).animateEntrance()
        }
    }

    override fun onPause() {
        super.onPause()
        shakeDetector.stop()
        stopPulse()
    }

    /** Settings can be changed from the Settings screen too - keep the switches in sync. */
    private fun syncSwitches() {
        trackingSwitch.setOnCheckedChangeListener(null)
        trackingSwitch.isChecked = AppPreferences.isTrackingEnabled(this)
        trackingSwitch.setOnCheckedChangeListener(trackingListener)

        shakeSwitch.setOnCheckedChangeListener(null)
        shakeSwitch.isChecked = AppPreferences.isShakeEnabled(this)
        shakeSwitch.setOnCheckedChangeListener(shakeListener)
    }

    private fun updateContactCount() {
        lifecycleScope.launch {
            try {
                val count = AppDatabase.getInstance(this@MainActivity).contactDao().getContactCount()
                contactCountText.text = if (count > 0) {
                    getString(R.string.contacts_count, count)
                } else {
                    getString(R.string.contacts_add_prompt)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /** Greeting, avatar photo and the "complete your profile" banner. */
    private fun loadHeader() {
        lifecycleScope.launch(Dispatchers.IO) {
            var name = ""
            var incomplete = true
            var photo: Bitmap? = null
            try {
                val profile = AppDatabase.getInstance(this@MainActivity).userProfileDao().getLoggedInProfile()
                name = profile?.name?.takeIf { it.isNotBlank() } ?: AuthManager(this@MainActivity).getUserName()
                incomplete = profile == null || profile.bloodGroup.isBlank() || profile.address.isBlank()
                photo = ProfilePhotoHelper.load(this@MainActivity)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            withContext(Dispatchers.Main) {
                val firstName = name.trim().split(" ").firstOrNull { it.isNotEmpty() }
                tvGreeting.text = getString(
                    R.string.home_greeting,
                    firstName ?: getString(R.string.home_user_default)
                )
                ProfilePhotoHelper.bind(ivAvatar, photo, 12)
                cardProfileBanner.visibility = if (incomplete) View.VISIBLE else View.GONE
            }
        }
    }

    // ------------------------------------------------------------------ SOS button pulse

    private fun startPulse() {
        if (pulseAnimator?.isRunning == true) return
        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
            sosPulseRing,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.07f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.07f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 1f, 0.5f)
        ).apply {
            duration = 1100L
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }
    }

    private fun stopPulse() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        sosPulseRing.scaleX = 1f
        sosPulseRing.scaleY = 1f
        sosPulseRing.alpha = 1f
    }

    // ------------------------------------------------------------------ permissions (unchanged behaviour)

    private fun checkAndRequestPermissions() {
        if (!PermissionHelper.checkPermissions(this)) {
            PermissionHelper.requestPermissions(this)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == PermissionHelper.PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() &&
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            ) {
                Toast.makeText(this, getString(R.string.toast_permissions_granted), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, getString(R.string.toast_permissions_denied), Toast.LENGTH_LONG).show()
            }
        }
    }
}
