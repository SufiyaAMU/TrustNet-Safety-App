package com.safeguard.trustnet.ui.theme

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.safeguard.trustnet.R
import com.safeguard.trustnet.database.AppDatabase
import com.safeguard.trustnet.database.SOSHistory
import com.safeguard.trustnet.utils.SOSHelper
import com.safeguard.trustnet.utils.applySystemBarInsets
import com.safeguard.trustnet.utils.setupHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class SOSHistoryActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var database: AppDatabase
    private lateinit var layoutEmpty: View
    private lateinit var progressBar: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sos_history)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()
        setupHeader(R.string.history_title)

        database = AppDatabase.getInstance(this)

        recyclerView = findViewById(R.id.recyclerViewHistory)
        layoutEmpty = findViewById(R.id.layoutEmpty)
        progressBar = findViewById(R.id.progressBar)
        recyclerView.layoutManager = LinearLayoutManager(this)

        loadHistory()
    }

    private fun loadHistory() {
        progressBar.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            var history: List<SOSHistory> = emptyList()
            var failed = false
            try {
                history = database.sosHistoryDao().getAllHistory()
            } catch (e: Exception) {
                e.printStackTrace()
                failed = true
            }
            withContext(Dispatchers.Main) {
                progressBar.visibility = View.GONE
                if (failed) {
                    Toast.makeText(this@SOSHistoryActivity, getString(R.string.history_load_error), Toast.LENGTH_LONG).show()
                }
                if (history.isEmpty()) {
                    recyclerView.visibility = View.GONE
                    layoutEmpty.visibility = View.VISIBLE
                } else {
                    recyclerView.visibility = View.VISIBLE
                    layoutEmpty.visibility = View.GONE
                    recyclerView.adapter = SOSHistoryAdapter(history) { event ->
                        markAsResolved(event)
                    }
                }
            }
        }
    }

    private fun markAsResolved(event: SOSHistory) {
        lifecycleScope.launch(Dispatchers.IO) {
            val updatedEvent = event.copy(isResolved = true)
            database.sosHistoryDao().updateSOSEvent(updatedEvent)

            withContext(Dispatchers.Main) {
                Toast.makeText(
                    this@SOSHistoryActivity,
                    getString(R.string.history_marked_resolved),
                    Toast.LENGTH_SHORT
                ).show()
                loadHistory()
            }
        }
    }
}

class SOSHistoryAdapter(
    private val history: List<SOSHistory>,
    private val onResolve: (SOSHistory) -> Unit
) : RecyclerView.Adapter<SOSHistoryAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTimestamp: TextView = view.findViewById(R.id.tvTimestamp)
        val tvLocation: TextView = view.findViewById(R.id.tvLocation)
        val tvContacts: TextView = view.findViewById(R.id.tvContacts)
        val tvMessage: TextView = view.findViewById(R.id.tvMessage)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        val btnResolve: Button = view.findViewById(R.id.btnResolve)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_sos_history, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val event = history[position]
        val context = holder.itemView.context

        // Format timestamp
        val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        holder.tvTimestamp.text = dateFormat.format(Date(event.timestamp))

        // An SOS cancelled with Undo (nothing was sent)
        if (event.message.startsWith(SOSHelper.CANCELLED_MARKER)) {
            holder.tvLocation.visibility = View.GONE
            holder.tvContacts.visibility = View.GONE
            holder.btnResolve.visibility = View.GONE
            holder.tvMessage.text = context.getString(R.string.history_cancelled_msg)
            holder.tvStatus.text = context.getString(R.string.history_status_cancelled)
            holder.tvStatus.setBackgroundResource(R.drawable.bg_chip_gray)
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            return
        }

        holder.tvLocation.visibility = View.VISIBLE
        holder.tvContacts.visibility = View.VISIBLE
        holder.btnResolve.visibility = View.VISIBLE

        // Location
        if (event.latitude != null && event.longitude != null) {
            holder.tvLocation.text = context.getString(
                R.string.history_location_fmt,
                String.format(Locale.US, "%.4f", event.latitude),
                String.format(Locale.US, "%.4f", event.longitude)
            )
        } else {
            holder.tvLocation.text = context.getString(R.string.history_location_na)
        }

        // Contacts count
        holder.tvContacts.text = context.getString(R.string.history_contacts_fmt, event.contactCount)

        // Message
        holder.tvMessage.text = context.getString(R.string.history_message_fmt, event.message)

        // Status
        if (event.isResolved) {
            holder.tvStatus.text = context.getString(R.string.history_status_resolved)
            holder.tvStatus.setBackgroundResource(R.drawable.bg_chip_green)
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.green_accent))
            holder.btnResolve.isEnabled = false
            holder.btnResolve.alpha = 0.5f
        } else {
            holder.tvStatus.text = context.getString(R.string.history_status_active)
            holder.tvStatus.setBackgroundResource(R.drawable.bg_chip_soft)
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.trust_red))
            holder.btnResolve.isEnabled = true
            holder.btnResolve.alpha = 1.0f
        }

        holder.btnResolve.setOnClickListener {
            onResolve(event)
        }
    }

    override fun getItemCount() = history.size
}
