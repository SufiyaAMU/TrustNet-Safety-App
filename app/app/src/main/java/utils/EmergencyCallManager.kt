package com.safeguard.trustnet.utils

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.safeguard.trustnet.R
import com.safeguard.trustnet.database.Contact

/**
 * Calls the trusted contacts ONE BY ONE after the SOS SMS has been sent.
 *
 * How it works (no extra permission needed - CALL_PHONE is already in your app):
 *  1. A call is placed with ACTION_CALL (fully automatic, no dialer tap needed).
 *  2. The phone app takes over the screen -> MainActivity goes to background (onStop).
 *  3. When the call ends and the user is back in TrustNet (onResume), a 5-second
 *     "Calling next contact..." prompt is shown with [Call Now] / [Stop Calling].
 *  4. After 5 seconds the next contact is dialled automatically.
 *
 * Android does not tell a normal app whether an outgoing call was ANSWERED (that needs the
 * sensitive READ_CALL_LOG permission), so the [Stop Calling] button is how the user stops
 * the sequence once someone has picked up.
 *
 * Android 10+ blocks starting a call from the background, so the next call is only placed
 * while the app is visible (RESUMED). This is why we wait for the user to return to the app.
 */
class EmergencyCallManager(
    private val activity: AppCompatActivity,
    private val onSequenceFinished: () -> Unit
) : DefaultLifecycleObserver {

    private data class CallTarget(val name: String, val number: String)

    companion object {
        private const val TAG = "EmergencyCallManager"
        private const val DIAL_START_TIMEOUT_MS = 8000L
        private const val NEXT_CALL_COUNTDOWN_MS = 5000L
        private const val BUSY_RECHECK_MS = 1000L
        private const val MAX_BUSY_RECHECKS = 120
        private val NUMBER_REGEX = Regex("^\\+?[0-9]{3,15}$")
    }

    private val handler = Handler(Looper.getMainLooper())

    private var queue: List<CallTarget> = emptyList()
    private var index = 0
    private var running = false
    private var waitingForCallEnd = false
    private var leftApp = false
    private var pendingDialOnResume = false
    private var busyChecks = 0

    private var promptDialog: AlertDialog? = null
    private var promptTimer: CountDownTimer? = null

    private val dialTimeoutRunnable = Runnable { onDialDidNotStart() }

    init {
        activity.lifecycle.addObserver(this)
    }

    // ------------------------------------------------------------------ public API

    /** Starts the sequential calling. Ignored if a sequence is already running. */
    fun start(contacts: List<Contact>) {
        if (running) {
            Log.w(TAG, "Call sequence already running - duplicate start ignored")
            return
        }

        val targets = ArrayList<CallTarget>()
        val seenNumbers = HashSet<String>()
        for (contact in contacts) {
            val number = cleanNumber(contact.phoneNumber)
            if (!NUMBER_REGEX.matches(number)) {
                Log.w(TAG, "Skipping invalid phone number for ${contact.name}")
                continue
            }
            if (seenNumbers.add(number)) {      // skip duplicate numbers
                targets.add(CallTarget(contact.name, number))
            }
        }

        if (targets.isEmpty()) {
            showToast(str(R.string.ecm_no_valid_number))
            finishSequence()
            return
        }

        if (!activity.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            showToast(str(R.string.ecm_no_telephony))
            finishSequence()
            return
        }

        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            showToast(str(R.string.ecm_no_call_permission))
            finishSequence()
            return
        }

        queue = targets
        index = 0
        busyChecks = 0
        running = true
        dialCurrent()
    }

    /** Stops everything (used when the screen is destroyed). */
    fun cancel() {
        if (running) {
            finishSequence()
        } else {
            dismissPrompt()
        }
    }

    // ------------------------------------------------------------------ lifecycle

    override fun onStop(owner: LifecycleOwner) {
        if (running && waitingForCallEnd) {
            // Phone app is now in front -> the call is really in progress
            leftApp = true
            handler.removeCallbacks(dialTimeoutRunnable)
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        if (!running) return

        if (waitingForCallEnd && leftApp) {
            onCallEnded()
            return
        }
        if (pendingDialOnResume) {
            pendingDialOnResume = false
            dialCurrent()
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        cancel()
        owner.lifecycle.removeObserver(this)
    }

    // ------------------------------------------------------------------ calling logic

    private fun dialCurrent() {
        if (!running) return

        if (index >= queue.size) {
            finishSequence()
            return
        }

        // Calls can only be started while the app is visible (Android 10+ background limits)
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            pendingDialOnResume = true
            return
        }

        // Never start a new call while another call is still active/ringing
        if (isPhoneBusy()) {
            busyChecks++
            if (busyChecks > MAX_BUSY_RECHECKS) {
                Log.w(TAG, "Phone stayed busy too long - stopping call sequence")
                finishSequence()
                return
            }
            handler.postDelayed({ dialCurrent() }, BUSY_RECHECK_MS)
            return
        }
        busyChecks = 0

        val target = queue[index]
        try {
            val callIntent = Intent(Intent.ACTION_CALL, Uri.fromParts("tel", target.number, null))
            waitingForCallEnd = true
            leftApp = false
            activity.startActivity(callIntent)
            Toast.makeText(activity, str(R.string.ecm_calling, target.name), Toast.LENGTH_SHORT).show()
            handler.postDelayed(dialTimeoutRunnable, DIAL_START_TIMEOUT_MS)
        } catch (e: SecurityException) {
            Log.e(TAG, "CALL_PHONE permission problem", e)
            waitingForCallEnd = false
            showToast(str(R.string.ecm_permission_problem))
            finishSequence()
        } catch (e: Exception) {
            Log.e(TAG, "Could not place call to ${target.name}", e)
            waitingForCallEnd = false
            skipToNext()
        }
    }

    /** Phone app did not take over the screen within a few seconds. */
    private fun onDialDidNotStart() {
        if (!running || !waitingForCallEnd || leftApp) return

        if (isPhoneBusy()) {
            // Call screen is showing without leaving our app (pop-up call UI) - wait until it ends
            handler.postDelayed(dialTimeoutRunnable, BUSY_RECHECK_MS)
            return
        }

        Log.w(TAG, "No call was placed or it ended immediately - moving to next contact")
        waitingForCallEnd = false
        skipToNext()
    }

    private fun onCallEnded() {
        waitingForCallEnd = false
        leftApp = false
        handler.removeCallbacks(dialTimeoutRunnable)

        index++
        if (index >= queue.size) {
            showToast(str(R.string.ecm_all_called))
            finishSequence()
            return
        }
        showNextCallPrompt()
    }

    private fun skipToNext() {
        index++
        dialCurrent()
    }

    // ------------------------------------------------------------------ "next call" prompt

    private fun showNextCallPrompt() {
        dismissPrompt()

        val next = queue[index]
        val totalSeconds = (NEXT_CALL_COUNTDOWN_MS / 1000L).toInt()

        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.ecm_prompt_title)
            .setMessage(promptMessage(next.name, totalSeconds))
            .setCancelable(false)
            .setPositiveButton(R.string.ecm_call_now) { _, _ -> proceedFromPrompt() }
            .setNegativeButton(R.string.ecm_stop) { _, _ -> stopFromPrompt() }
            .create()

        promptDialog = dialog
        dialog.show()

        promptTimer = object : CountDownTimer(NEXT_CALL_COUNTDOWN_MS, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val secondsLeft = ((millisUntilFinished + 999L) / 1000L).toInt()
                dialog.setMessage(promptMessage(next.name, secondsLeft))
            }

            override fun onFinish() {
                proceedFromPrompt()
            }
        }.start()
    }

    private fun promptMessage(name: String, seconds: Int): String {
        return str(R.string.ecm_prompt_message, name, seconds)
    }

    private fun proceedFromPrompt() {
        dismissPrompt()
        if (running) dialCurrent()
    }

    private fun stopFromPrompt() {
        dismissPrompt()
        showToast(str(R.string.ecm_stopped))
        if (running) finishSequence()
    }

    private fun dismissPrompt() {
        promptTimer?.cancel()
        promptTimer = null
        try {
            promptDialog?.dismiss()
        } catch (e: Exception) {
            Log.w(TAG, "Prompt dialog dismiss failed", e)
        }
        promptDialog = null
    }

    // ------------------------------------------------------------------ helpers

    private fun finishSequence() {
        running = false
        waitingForCallEnd = false
        leftApp = false
        pendingDialOnResume = false
        handler.removeCallbacksAndMessages(null)
        dismissPrompt()
        queue = emptyList()
        index = 0
        onSequenceFinished()
    }

    private fun cleanNumber(raw: String): String {
        return raw.filter { it.isDigit() || it == '+' }
    }

    /** True while a normal phone call is dialling, ringing or active. */
    private fun isPhoneBusy(): Boolean {
        return try {
            val audioManager = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.mode == AudioManager.MODE_IN_CALL ||
                audioManager.mode == AudioManager.MODE_RINGTONE
        } catch (e: Exception) {
            false
        }
    }

    private fun str(resId: Int, vararg args: Any): String = activity.getString(resId, *args)

    private fun showToast(message: String) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
    }
}
