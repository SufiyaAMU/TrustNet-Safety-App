package com.safeguard.trustnet.ui.theme

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.textfield.TextInputLayout
import com.safeguard.trustnet.MainActivity
import com.safeguard.trustnet.R
import com.safeguard.trustnet.database.AppDatabase
import com.safeguard.trustnet.database.UserProfile
import com.safeguard.trustnet.utils.AuthManager
import com.safeguard.trustnet.utils.ProfilePhotoHelper
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SignUpActivity : AppCompatActivity() {

    private lateinit var etName: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPhone: EditText
    private lateinit var etPassword: EditText
    private lateinit var etConfirmPassword: EditText
    private lateinit var tilName: TextInputLayout
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPhone: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var tilConfirmPassword: TextInputLayout
    private lateinit var btnSignUp: Button
    private lateinit var tvLogin: TextView
    private lateinit var authManager: AuthManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sign_up)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()

        authManager = AuthManager(this)

        initViews()
        setupListeners()
    }

    private fun initViews() {
        etName = findViewById(R.id.etName)
        etEmail = findViewById(R.id.etEmail)
        etPhone = findViewById(R.id.etPhone)
        etPassword = findViewById(R.id.etPassword)
        etConfirmPassword = findViewById(R.id.etConfirmPassword)
        tilName = findViewById(R.id.tilName)
        tilEmail = findViewById(R.id.tilEmail)
        tilPhone = findViewById(R.id.tilPhone)
        tilPassword = findViewById(R.id.tilPassword)
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword)
        btnSignUp = findViewById(R.id.btnSignUp)
        tvLogin = findViewById(R.id.tvLogin)
        btnSignUp.applyPressAnimation(0.97f)

        etName.doAfterTextChanged { tilName.error = null }
        etEmail.doAfterTextChanged { tilEmail.error = null }
        etPhone.doAfterTextChanged { tilPhone.error = null }
        etPassword.doAfterTextChanged { tilPassword.error = null }
        etConfirmPassword.doAfterTextChanged { tilConfirmPassword.error = null }
    }

    private fun setupListeners() {
        btnSignUp.setOnClickListener {
            val name = etName.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val phone = etPhone.text.toString().trim()
            val password = etPassword.text.toString().trim()
            val confirmPassword = etConfirmPassword.text.toString().trim()

            // Validation
            when {
                name.isEmpty() -> tilName.error = getString(R.string.err_enter_name)
                email.isEmpty() -> tilEmail.error = getString(R.string.err_enter_email)
                phone.isEmpty() -> tilPhone.error = getString(R.string.err_enter_phone)
                password.isEmpty() -> tilPassword.error = getString(R.string.err_enter_password)
                password.length < 6 -> tilPassword.error = getString(R.string.signup_err_pw_len)
                password != confirmPassword -> tilConfirmPassword.error = getString(R.string.signup_err_pw_match)
                authManager.emailExists(email) -> tilEmail.error = getString(R.string.signup_err_email_exists)
                else -> register(name, email, phone, password)
            }
        }

        tvLogin.setOnClickListener {
            finish()
        }
    }

    private fun register(name: String, email: String, phone: String, password: String) {
        val success = authManager.registerUser(name, email, phone, password)
        if (!success) {
            Toast.makeText(this, getString(R.string.signup_failed), Toast.LENGTH_SHORT).show()
            return
        }

        btnSignUp.isEnabled = false
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Create the local profile right away so SOS messages carry the user's real name.
                // (Password stays only in AuthManager - it is not copied into the profile table.)
                val dao = AppDatabase.getInstance(this@SignUpActivity).userProfileDao()
                dao.logoutAll()
                dao.insertProfile(
                    UserProfile(
                        name = name,
                        phoneNumber = phone,
                        bloodGroup = "",
                        medicalInfo = "",
                        address = "",
                        emergencyMessage = "I am in trouble. Help me!!",
                        email = email,
                        isLoggedIn = true
                    )
                )
                ProfilePhotoHelper.delete(this@SignUpActivity)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(this@SignUpActivity, getString(R.string.signup_success), Toast.LENGTH_SHORT).show()
                val intent = Intent(this@SignUpActivity, MainActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
        }
    }
}
