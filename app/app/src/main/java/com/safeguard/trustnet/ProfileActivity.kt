package com.safeguard.trustnet

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputLayout
import com.safeguard.trustnet.database.AppDatabase
import com.safeguard.trustnet.database.UserProfile
import com.safeguard.trustnet.utils.AuthManager
import com.safeguard.trustnet.utils.LogoutHelper
import com.safeguard.trustnet.utils.ProfilePhotoHelper
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import com.safeguard.trustnet.utils.setupHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProfileActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_EDIT_MODE = "edit_mode"
        private const val DEFAULT_MESSAGE = "I am in trouble. Help me!!"
    }

    private lateinit var etName: EditText
    private lateinit var etPhone: EditText
    private lateinit var etEmail: EditText
    private lateinit var etBloodGroup: EditText
    private lateinit var etMedicalInfo: EditText
    private lateinit var etAddress: EditText
    private lateinit var etEmergencyMessage: EditText
    private lateinit var tilName: TextInputLayout
    private lateinit var tilPhone: TextInputLayout
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilBlood: TextInputLayout
    private lateinit var tilMedical: TextInputLayout
    private lateinit var tilAddress: TextInputLayout
    private lateinit var tilMessage: TextInputLayout
    private lateinit var btnEditProfile: MaterialButton
    private lateinit var btnSaveProfile: MaterialButton
    private lateinit var btnCancelEdit: MaterialButton
    private lateinit var layoutEditButtons: View
    private lateinit var progressBar: CircularProgressIndicator
    private lateinit var cardDetails: View
    private lateinit var ivProfilePhoto: ImageView
    private lateinit var tvProfileName: TextView
    private lateinit var tvProfileEmail: TextView

    private lateinit var database: AppDatabase
    private lateinit var authManager: AuthManager
    private var currentProfile: UserProfile? = null
    private var editMode = false

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) savePhoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()
        setupHeader(R.string.profile_title)

        database = AppDatabase.getInstance(this)
        authManager = AuthManager(this)
        editMode = savedInstanceState?.getBoolean(EXTRA_EDIT_MODE)
            ?: intent.getBooleanExtra(EXTRA_EDIT_MODE, false)

        initViews()
        setEditable(editMode)
        loadProfile()
        loadPhoto()
        setupListeners()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(EXTRA_EDIT_MODE, editMode)
    }

    private fun initViews() {
        etName = findViewById(R.id.etName)
        etPhone = findViewById(R.id.etPhone)
        etEmail = findViewById(R.id.etEmail)
        etBloodGroup = findViewById(R.id.etBloodGroup)
        etMedicalInfo = findViewById(R.id.etMedicalInfo)
        etAddress = findViewById(R.id.etAddress)
        etEmergencyMessage = findViewById(R.id.etEmergencyMessage)
        tilName = findViewById(R.id.tilName)
        tilPhone = findViewById(R.id.tilPhone)
        tilEmail = findViewById(R.id.tilEmail)
        tilBlood = findViewById(R.id.tilBlood)
        tilMedical = findViewById(R.id.tilMedical)
        tilAddress = findViewById(R.id.tilAddress)
        tilMessage = findViewById(R.id.tilMessage)
        btnEditProfile = findViewById(R.id.btnEditProfile)
        btnSaveProfile = findViewById(R.id.btnSaveProfile)
        btnCancelEdit = findViewById(R.id.btnCancelEdit)
        layoutEditButtons = findViewById(R.id.layoutEditButtons)
        progressBar = findViewById(R.id.progressBar)
        cardDetails = findViewById(R.id.cardDetails)
        ivProfilePhoto = findViewById(R.id.ivProfilePhoto)
        tvProfileName = findViewById(R.id.tvProfileName)
        tvProfileEmail = findViewById(R.id.tvProfileEmail)

        etName.doAfterTextChanged { tilName.error = null }
        etPhone.doAfterTextChanged { tilPhone.error = null }
    }

    private fun setupListeners() {
        btnEditProfile.applyPressAnimation(0.97f)
        btnSaveProfile.applyPressAnimation(0.97f)

        btnEditProfile.setOnClickListener { setEditable(true) }
        btnCancelEdit.setOnClickListener {
            fillFields(currentProfile)
            setEditable(false)
        }
        btnSaveProfile.setOnClickListener { saveProfile() }
        findViewById<View>(R.id.btnChangePhoto).setOnClickListener { pickPhoto.launch("image/*") }
        ivProfilePhoto.setOnClickListener { pickPhoto.launch("image/*") }
        findViewById<View>(R.id.btnLogout).setOnClickListener { LogoutHelper.confirmAndLogout(this) }
    }

    /** View mode = fields locked; edit mode = fields editable + Save/Cancel buttons. */
    private fun setEditable(editable: Boolean) {
        editMode = editable
        listOf(tilName, tilPhone, tilBlood, tilMedical, tilAddress, tilMessage).forEach {
            it.isEnabled = editable
        }
        tilEmail.isEnabled = false   // e-mail belongs to the login account
        btnEditProfile.visibility = if (editable) View.GONE else View.VISIBLE
        layoutEditButtons.visibility = if (editable) View.VISIBLE else View.GONE
    }

    // ------------------------------------------------------------------ load

    private fun loadProfile() {
        progressBar.visibility = View.VISIBLE
        cardDetails.visibility = View.INVISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            var profile: UserProfile? = null
            var failed = false
            try {
                // Method 1: logged-in profile
                profile = database.userProfileDao().getLoggedInProfile()

                // Method 2: if not found, use the first profile
                if (profile == null) {
                    val allProfiles = database.userProfileDao().getAllProfiles()
                    if (allProfiles.isNotEmpty()) {
                        profile = allProfiles[0]
                        profile.isLoggedIn = true
                        database.userProfileDao().updateProfile(profile)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                failed = true
            }
            currentProfile = profile
            withContext(Dispatchers.Main) {
                progressBar.visibility = View.GONE
                cardDetails.visibility = View.VISIBLE
                if (failed) {
                    Toast.makeText(this@ProfileActivity, getString(R.string.profile_err_load), Toast.LENGTH_LONG).show()
                }
                fillFields(profile)
                if (profile == null) {
                    // brand-new account without a saved profile: let the user fill it in
                    setEditable(true)
                    Toast.makeText(this@ProfileActivity, getString(R.string.profile_no_profile), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun fillFields(profile: UserProfile?) {
        if (profile != null) {
            etName.setText(profile.name)
            etPhone.setText(profile.phoneNumber)
            etEmail.setText(profile.email.ifBlank { authManager.getUserEmail() })
            etBloodGroup.setText(profile.bloodGroup)
            etMedicalInfo.setText(profile.medicalInfo)
            etAddress.setText(profile.address)
            etEmergencyMessage.setText(profile.emergencyMessage.ifBlank { DEFAULT_MESSAGE })
        } else {
            etName.setText(authManager.getUserName())
            etPhone.setText(authManager.getUserPhone())
            etEmail.setText(authManager.getUserEmail())
            etBloodGroup.setText("")
            etMedicalInfo.setText("")
            etAddress.setText("")
            etEmergencyMessage.setText(DEFAULT_MESSAGE)
        }
        tvProfileName.text = etName.text.toString()
        tvProfileEmail.text = etEmail.text.toString()
    }

    // ------------------------------------------------------------------ photo

    private fun loadPhoto() {
        lifecycleScope.launch(Dispatchers.IO) {
            val bitmap = ProfilePhotoHelper.load(this@ProfileActivity)
            withContext(Dispatchers.Main) {
                ProfilePhotoHelper.bind(ivProfilePhoto, bitmap, 24)
            }
        }
    }

    private fun savePhoto(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            val saved = ProfilePhotoHelper.save(this@ProfileActivity, uri)
            val bitmap: Bitmap? = if (saved) ProfilePhotoHelper.load(this@ProfileActivity) else null
            withContext(Dispatchers.Main) {
                if (saved && bitmap != null) {
                    ProfilePhotoHelper.bind(ivProfilePhoto, bitmap, 24)
                    Toast.makeText(this@ProfileActivity, getString(R.string.profile_photo_updated), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@ProfileActivity, getString(R.string.profile_photo_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ------------------------------------------------------------------ save

    private fun saveProfile() {
        val name = etName.text.toString().trim()
        val phone = etPhone.text.toString().trim()
        val bloodGroup = etBloodGroup.text.toString().trim()
        val medicalInfo = etMedicalInfo.text.toString().trim()
        val address = etAddress.text.toString().trim()
        val emergencyMessage = etEmergencyMessage.text.toString().trim()

        // Validation
        if (name.isEmpty()) {
            tilName.error = getString(R.string.err_name_required)
            etName.requestFocus()
            return
        }
        if (phone.isEmpty()) {
            tilPhone.error = getString(R.string.err_phone_required)
            etPhone.requestFocus()
            return
        }
        if (phone.length < 10) {
            tilPhone.error = getString(R.string.err_phone_invalid)
            etPhone.requestFocus()
            return
        }

        btnSaveProfile.isEnabled = false
        lifecycleScope.launch(Dispatchers.IO) {
            var saved: UserProfile? = null
            var failed = false
            try {
                val existing = currentProfile
                if (existing != null) {
                    // Update existing profile
                    existing.name = name
                    existing.phoneNumber = phone
                    existing.bloodGroup = bloodGroup
                    existing.medicalInfo = medicalInfo
                    existing.address = address
                    existing.emergencyMessage = emergencyMessage.ifEmpty { DEFAULT_MESSAGE }
                    existing.isLoggedIn = true
                    database.userProfileDao().updateProfile(existing)
                    saved = existing
                } else {
                    // Create new profile (e-mail comes from the login account; password is NOT copied here)
                    val newProfile = UserProfile(
                        name = name,
                        phoneNumber = phone,
                        email = authManager.getUserEmail(),
                        bloodGroup = bloodGroup,
                        medicalInfo = medicalInfo,
                        address = address,
                        emergencyMessage = emergencyMessage.ifEmpty { DEFAULT_MESSAGE },
                        isLoggedIn = true
                    )
                    val newId = database.userProfileDao().insertProfile(newProfile)
                    newProfile.id = newId.toInt()
                    saved = newProfile
                }
            } catch (e: Exception) {
                e.printStackTrace()
                failed = true
            }
            currentProfile = saved ?: currentProfile
            withContext(Dispatchers.Main) {
                btnSaveProfile.isEnabled = true
                if (failed) {
                    Toast.makeText(this@ProfileActivity, getString(R.string.profile_err_save), Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this@ProfileActivity, getString(R.string.profile_saved), Toast.LENGTH_SHORT).show()
                    fillFields(currentProfile)
                    setEditable(false)
                }
            }
        }
    }
}
