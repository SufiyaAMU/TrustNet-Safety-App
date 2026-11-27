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
import com.safeguard.trustnet.utils.AuthManager
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoginActivity : AppCompatActivity() {

    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var btnLogin: Button
    private lateinit var tvSignUp: TextView
    private lateinit var authManager: AuthManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()

        authManager = AuthManager(this)

        // Check if already logged in
        if (authManager.isLoggedIn()) {
            goToMainActivity()
            return
        }

        initViews()
        setupListeners()
    }

    private fun initViews() {
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        tilEmail = findViewById(R.id.tilEmail)
        tilPassword = findViewById(R.id.tilPassword)
        btnLogin = findViewById(R.id.btnLogin)
        tvSignUp = findViewById(R.id.tvSignUp)
        btnLogin.applyPressAnimation(0.97f)
        etEmail.doAfterTextChanged { tilEmail.error = null }
        etPassword.doAfterTextChanged { tilPassword.error = null }
    }

    private fun setupListeners() {
        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            when {
                email.isEmpty() -> tilEmail.error = getString(R.string.err_enter_email)
                password.isEmpty() -> tilPassword.error = getString(R.string.err_enter_password)
                else -> {
                    val success = authManager.loginUser(email, password)
                    if (success) {
                        btnLogin.isEnabled = false
                        syncProfileAndContinue(email)
                    } else {
                        tilPassword.error = getString(R.string.login_invalid)
                    }
                }
            }
        }

        tvSignUp.setOnClickListener {
            startActivity(Intent(this, SignUpActivity::class.java))
        }
    }

    /** Marks the matching local profile as the logged-in one (no new data is created here). */
    private fun syncProfileAndContinue(email: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val dao = AppDatabase.getInstance(this@LoginActivity).userProfileDao()
                val profile = dao.getProfileByEmail(email)
                if (profile != null) {
                    dao.logoutAll()
                    dao.setLoggedIn(profile.id)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(this@LoginActivity, getString(R.string.login_success), Toast.LENGTH_SHORT).show()
                goToMainActivity()
            }
        }
    }

    private fun goToMainActivity() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
