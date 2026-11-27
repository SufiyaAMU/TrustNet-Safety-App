package com.safeguard.trustnet

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.safeguard.trustnet.adapters.ContactsAdapter
import com.safeguard.trustnet.database.AppDatabase
import com.safeguard.trustnet.database.Contact
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import com.safeguard.trustnet.utils.setupHeader
import kotlinx.coroutines.launch

class ContactsActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: ContactsAdapter
    private lateinit var fabAdd: FloatingActionButton
    private lateinit var layoutEmpty: View
    private lateinit var progressBar: View
    private lateinit var database: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_contacts)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()
        setupHeader(R.string.contacts_title)

        database = AppDatabase.getInstance(this)

        initViews()
        setupRecyclerView()
    }

    private fun initViews() {
        recyclerView = findViewById(R.id.recyclerViewContacts)
        fabAdd = findViewById(R.id.fabAddContact)
        layoutEmpty = findViewById(R.id.layoutEmpty)
        progressBar = findViewById(R.id.progressBar)

        fabAdd.applyPressAnimation(0.92f)
        fabAdd.setOnClickListener {
            startActivity(Intent(this, AddContactActivity::class.java))
        }
    }

    private fun setupRecyclerView() {
        adapter = ContactsAdapter(emptyList()) { contact ->
            showDeleteConfirmation(contact)
        }
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
    }

    private fun loadContacts() {
        progressBar.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val contacts = database.contactDao().getAllContacts()
                adapter.updateContacts(contacts)
                layoutEmpty.visibility = if (contacts.isEmpty()) View.VISIBLE else View.GONE
                recyclerView.visibility = if (contacts.isEmpty()) View.GONE else View.VISIBLE
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this@ContactsActivity, getString(R.string.contacts_load_error), Toast.LENGTH_LONG).show()
            }
            progressBar.visibility = View.GONE
        }
    }

    private fun showDeleteConfirmation(contact: Contact) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.contact_delete_title)
            .setMessage(getString(R.string.contact_delete_message, contact.name))
            .setPositiveButton(R.string.common_delete) { _, _ ->
                deleteContact(contact)
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun deleteContact(contact: Contact) {
        lifecycleScope.launch {
            database.contactDao().deleteContact(contact)
            Toast.makeText(this@ContactsActivity, getString(R.string.contact_deleted), Toast.LENGTH_SHORT).show()
            loadContacts()
        }
    }

    override fun onResume() {
        super.onResume()
        loadContacts()
    }
}
