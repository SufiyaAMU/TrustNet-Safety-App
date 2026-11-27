package com.safeguard.trustnet

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.TextView
import android.Manifest
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import com.safeguard.trustnet.database.AppDatabase
import com.safeguard.trustnet.utils.AppPreferences
import com.safeguard.trustnet.utils.AuthManager
import com.safeguard.trustnet.utils.LocaleHelper
import com.safeguard.trustnet.utils.LogoutHelper
import com.safeguard.trustnet.utils.ProfilePhotoHelper
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import com.safeguard.trustnet.utils.setupHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : AppCompatActivity() {

    private lateinit var switchGps: SwitchMaterial
    private lateinit var switchShake: SwitchMaterial
    private lateinit var switchVibration: SwitchMaterial
    private lateinit var tvLanguageValue: TextView
    private lateinit var ivSettingsAvatar: ImageView
    private lateinit var tvSettingsName: TextView
    private lateinit var tvSettingsEmail: TextView

    private val gpsListener = CompoundButton.OnCheckedChangeListener { _, checked ->
        AppPreferences.setTrackingEnabled(this, checked)
    }
    private val shakeListener = CompoundButton.OnCheckedChangeListener { _, checked ->
        AppPreferences.setShakeEnabled(this, checked)
    }
    private val vibrationListener = CompoundButton.OnCheckedChangeListener { _, checked ->
        AppPreferences.setVibrationEnabled(this, checked)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()
        setupHeader(R.string.settings_title)

        switchGps = findViewById(R.id.switchGps)
        switchShake = findViewById(R.id.switchShake)
        switchVibration = findViewById(R.id.switchVibration)
        tvLanguageValue = findViewById(R.id.tvLanguageValue)
        ivSettingsAvatar = findViewById(R.id.ivSettingsAvatar)
        tvSettingsName = findViewById(R.id.tvSettingsName)
        tvSettingsEmail = findViewById(R.id.tvSettingsEmail)

        // app version
        val versionName = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
        findViewById<TextView>(R.id.tvAppVersion).text = versionName

        bindClick(R.id.cardSettingsProfile) { openProfile(false) }
        bindClick(R.id.rowViewProfile) { openProfile(false) }
        bindClick(R.id.rowEditProfile) { openProfile(true) }
        bindClick(R.id.rowLanguage) { showLanguageDialog() }
        bindClick(R.id.rowAbout) { startActivity(Intent(this, AboutAppActivity::class.java)) }

        findViewById<View>(R.id.btnManagePermissions).setOnClickListener { openAppSettings() }
        findViewById<View>(R.id.btnLogout).setOnClickListener { LogoutHelper.confirmAndLogout(this) }
    }

    private fun bindClick(id: Int, action: () -> Unit) {
        val view = findViewById<View>(id)
        view.applyPressAnimation(0.98f)
        view.setOnClickListener { action() }
    }

    override fun onResume() {
        super.onResume()
        refreshSwitches()
        refreshLanguageLabel()
        refreshPermissions()
        refreshProfileCard()
    }

    private fun openProfile(editMode: Boolean) {
        val intent = Intent(this, ProfileActivity::class.java)
        intent.putExtra(ProfileActivity.EXTRA_EDIT_MODE, editMode)
        startActivity(intent)
    }

    // ------------------------------------------------------------------ switches

    private fun refreshSwitches() {
        switchGps.setOnCheckedChangeListener(null)
        switchGps.isChecked = AppPreferences.isTrackingEnabled(this)
        switchGps.setOnCheckedChangeListener(gpsListener)

        switchShake.setOnCheckedChangeListener(null)
        switchShake.isChecked = AppPreferences.isShakeEnabled(this)
        switchShake.setOnCheckedChangeListener(shakeListener)

        switchVibration.setOnCheckedChangeListener(null)
        switchVibration.isChecked = AppPreferences.isVibrationEnabled(this)
        switchVibration.setOnCheckedChangeListener(vibrationListener)
    }

    // ------------------------------------------------------------------ language

    private fun languageLabel(tag: String): String = when (tag) {
        LocaleHelper.LANG_HINDI -> getString(R.string.lang_hindi)
        LocaleHelper.LANG_HINGLISH -> getString(R.string.lang_hinglish)
        else -> getString(R.string.lang_english)
    }

    private fun refreshLanguageLabel() {
        tvLanguageValue.text = languageLabel(LocaleHelper.currentTag(this))
    }

    private fun showLanguageDialog() {
        val tags = arrayOf(LocaleHelper.LANG_ENGLISH, LocaleHelper.LANG_HINDI, LocaleHelper.LANG_HINGLISH)
        val labels = tags.map { languageLabel(it) }.toTypedArray()
        val checked = tags.indexOf(LocaleHelper.currentTag(this)).coerceAtLeast(0)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_language_dialog_title)
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                dialog.dismiss()
                // Saves the choice and re-creates the screens in the new language (data is untouched)
                LocaleHelper.applyLanguage(this, tags[which])
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    // ------------------------------------------------------------------ permissions

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun refreshPermissions() {
        showPermission(R.id.tvPermLocation, isGranted(Manifest.permission.ACCESS_FINE_LOCATION))
        showPermission(R.id.tvPermSms, isGranted(Manifest.permission.SEND_SMS))
        showPermission(R.id.tvPermPhone, isGranted(Manifest.permission.CALL_PHONE))
        showPermission(R.id.tvPermContacts, isGranted(Manifest.permission.READ_CONTACTS))
    }

    private fun showPermission(textViewId: Int, granted: Boolean) {
        val tv = findViewById<TextView>(textViewId)
        if (granted) {
            tv.setText(R.string.perm_granted)
            tv.setBackgroundResource(R.drawable.bg_chip_green)
            tv.setTextColor(ContextCompat.getColor(this, R.color.green_accent))
        } else {
            tv.setText(R.string.perm_denied)
            tv.setBackgroundResource(R.drawable.bg_chip_soft)
            tv.setTextColor(ContextCompat.getColor(this, R.color.trust_red))
        }
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        intent.data = Uri.fromParts("package", packageName, null)
        startActivity(intent)
    }

    // ------------------------------------------------------------------ profile summary card

    private fun refreshProfileCard() {
        lifecycleScope.launch(Dispatchers.IO) {
            var name = ""
            var email = ""
            var photo: Bitmap? = null
            try {
                val auth = AuthManager(this@SettingsActivity)
                val profile = AppDatabase.getInstance(this@SettingsActivity).userProfileDao().getLoggedInProfile()
                name = profile?.name?.takeIf { it.isNotBlank() } ?: auth.getUserName()
                email = profile?.email?.takeIf { it.isNotBlank() } ?: auth.getUserEmail()
                photo = ProfilePhotoHelper.load(this@SettingsActivity)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            withContext(Dispatchers.Main) {
                tvSettingsName.text = name
                tvSettingsEmail.text = email
                ProfilePhotoHelper.bind(ivSettingsAvatar, photo, 16)
            }
        }
    }
}
