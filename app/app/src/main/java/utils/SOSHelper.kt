package com.safeguard.trustnet.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.telephony.SmsManager
import android.util.Log
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.lifecycle.LifecycleCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.safeguard.trustnet.database.SOSHistory
import kotlinx.coroutines.withContext
import kotlinx.coroutines.GlobalScope
import com.safeguard.trustnet.database.AppDatabase
import com.safeguard.trustnet.database.Contact
import com.safeguard.trustnet.R

object SOSHelper {

    /** Stored in SOSHistory.message for an SOS that was cancelled with Undo (no schema change needed). */
    const val CANCELLED_MARKER = "[CANCELLED]"

    // CHANGED: optional onFinished callback (default null => old callers still compile).
    // It is called on the main thread after the SMS step with the contacts that were alerted,
    // or with an empty list when nothing was sent (no permission / no contacts).
    fun sendSOSAlert(
        context: Context,
        location: Location?,
        onFinished: ((List<Contact>) -> Unit)? = null
    ) {
        // Check SMS permission
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(
                context,
                LocaleHelper.getString(context, R.string.sos_sms_permission_missing),
                Toast.LENGTH_LONG
            ).show()
            onFinished?.invoke(emptyList())
            return
        }

        // Vibrate device
        PermissionHelper.vibrateDevice(context)

        // Get contacts and send SMS
        kotlinx.coroutines.GlobalScope.launch(Dispatchers.IO) {
            val db = AppDatabase.getInstance(context)
            val contacts = db.contactDao().getTrustedContacts()
            val profile = db.userProfileDao().getLoggedInProfile()

            withContext(Dispatchers.Main) {
                if (contacts.isEmpty()) {
                    Toast.makeText(
                        context,
                        LocaleHelper.getString(context, R.string.sos_no_contacts),
                        Toast.LENGTH_LONG
                    ).show()
                    onFinished?.invoke(emptyList())
                    return@withContext
                }

                val userName = profile?.name ?: "User"
                val customMessage = profile?.emergencyMessage ?: "I am in trouble. Help me!!"

                val message = buildString {
                    append("🚨 EMERGENCY ALERT 🚨\n\n")
                    append("$userName needs help!\n\n")
                    append("Message: $customMessage\n\n")

                    if (location != null) {
                        append("📍 Location:\n")
                        append("Latitude: ${location.latitude}\n")
                        append("Longitude: ${location.longitude}\n\n")
                        append("Google Maps: https://maps.google.com/?q=${location.latitude},${location.longitude}")
                    } else {
                        append("Location not available")
                    }
                }

                // Send SMS to all trusted contacts
                val smsManager = SmsManager.getDefault()
                var sentCount = 0

                contacts.forEach { contact ->
                    try {
                        val parts = smsManager.divideMessage(message)
                        smsManager.sendMultipartTextMessage(
                            contact.phoneNumber,
                            null,
                            parts,
                            null,
                            null
                        )
                        sentCount++
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                GlobalScope.launch(Dispatchers.IO) {
                    val sosEvent = SOSHistory(
                        latitude = location?.latitude,
                        longitude = location?.longitude,
                        contactCount = sentCount,
                        message = customMessage,
                        isResolved = false
                    )
                    db.sosHistoryDao().insertSOSEvent(sosEvent)
                }

                Toast.makeText(
                    context,
                    LocaleHelper.getString(context, R.string.sos_sent_count, sentCount),
                    Toast.LENGTH_LONG
                ).show()

                // NEW: SMS step finished -> let the caller start the calling step
                onFinished?.invoke(contacts)
            }
        }
    }

    /**
     * Records an SOS that the user cancelled with Undo, so the history shows it.
     * Nothing is sent to contacts here.
     */
    @Suppress("OPT_IN_USAGE")
    fun logCancelledAttempt(context: Context) {
        val appContext = context.applicationContext
        GlobalScope.launch(Dispatchers.IO) {
            try {
                AppDatabase.getInstance(appContext).sosHistoryDao().insertSOSEvent(
                    SOSHistory(
                        contactCount = 0,
                        message = CANCELLED_MARKER,
                        isResolved = true
                    )
                )
            } catch (e: Exception) {
                Log.e("SOSHelper", "Could not log cancelled SOS", e)
            }
        }
    }
}
