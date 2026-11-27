package com.safeguard.trustnet

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.textfield.TextInputLayout
import com.safeguard.trustnet.database.AppDatabase
import com.safeguard.trustnet.database.Contact
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import com.safeguard.trustnet.utils.setupHeader
import kotlinx.coroutines.launch

class AddContactActivity : AppCompatActivity() {

    private lateinit var etName: EditText
    private lateinit var etPhone: EditText
    private lateinit var etEmail: EditText
    private lateinit var etRelation: EditText
    private lateinit var tilName: TextInputLayout
    private lateinit var tilPhone: TextInputLayout
    private lateinit var btnSave: Button
    private lateinit var database: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_contact)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()
        setupHeader(R.string.add_contact_title)

        database = AppDatabase.getInstance(this)

        initViews()
        setupListeners()
    }

    private fun initViews() {
        etName = findViewById(R.id.etName)
        etPhone = findViewById(R.id.etPhone)
        etEmail = findViewById(R.id.etEmail)
        etRelation = findViewById(R.id.etRelation)
        tilName = findViewById(R.id.tilName)
        tilPhone = findViewById(R.id.tilPhone)
        btnSave = findViewById(R.id.btnSave)
        btnSave.applyPressAnimation(0.97f)

        etName.doAfterTextChanged { tilName.error = null }
        etPhone.doAfterTextChanged { tilPhone.error = null }
    }

    private fun setupListeners() {
        btnSave.setOnClickListener {
            saveContact()
        }
    }

    private fun saveContact() {
        val name = etName.text.toString().trim()
        val phone = etPhone.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val relation = etRelation.text.toString().trim()

        if (name.isEmpty()) {
            tilName.error = getString(R.string.err_name_required)
            return
        }

        if (phone.isEmpty()) {
            tilPhone.error = getString(R.string.err_phone_required)
            return
        }

        if (phone.length < 10) {
            tilPhone.error = getString(R.string.err_phone_invalid)
            return
        }

        val contact = Contact(
            name = name,
            phoneNumber = phone,
            email = email,
            relation = relation,
            isTrusted = true
        )

        btnSave.isEnabled = false
        lifecycleScope.launch {
            database.contactDao().insertContact(contact)
            Toast.makeText(this@AddContactActivity, getString(R.string.contact_saved), Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
