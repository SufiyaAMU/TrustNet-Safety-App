package com.safeguard.trustnet

import android.app.Application
import android.location.Location
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.safeguard.trustnet.database.Contact
import com.safeguard.trustnet.utils.AppPreferences
import com.safeguard.trustnet.utils.LocationHelper
import com.safeguard.trustnet.utils.PermissionHelper
import com.safeguard.trustnet.utils.SOSHelper

/**
 * Owns the 5-second SOS countdown and the one-time SOS dispatch.
 * It survives screen rotation / recreation, so the SOS can never fire twice.
 * The dispatch (location + SMS) does not depend on the screen being visible.
 */
class SOSCountdownViewModel(application: Application) : AndroidViewModel(application) {

    enum class Phase { IDLE, COUNTING, CANCELLED, SENDING, SENT, FAILED }

    companion object {
        const val TOTAL_SECONDS = 5
        const val TOTAL_MS = TOTAL_SECONDS * 1000L
        private const val TICK_MS = 100L
        private const val LOCATION_TIMEOUT_MS = 12000L
    }

    private val _phase = MutableLiveData(Phase.IDLE)
    val phase: LiveData<Phase> = _phase

    private val _remainingMs = MutableLiveData(TOTAL_MS)
    val remainingMs: LiveData<Long> = _remainingMs

    /** Contacts that received the SMS - the screen calls them one by one. */
    var contactsToCall: List<Contact> = emptyList()
        private set

    private var timer: CountDownTimer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val locationTimeout = Runnable { sendAlert(null) }
    private var alertSent = false
    private var callsClaimed = false

    private fun setPhase(value: Phase) {
        if (Looper.myLooper() == Looper.getMainLooper()) _phase.value = value else _phase.postValue(value)
    }

    /** Starts the countdown (only once). */
    fun start() {
        if (_phase.value != Phase.IDLE) return
        _phase.value = Phase.COUNTING
        _remainingMs.value = TOTAL_MS
        timer = object : CountDownTimer(TOTAL_MS, TICK_MS) {
            override fun onTick(millisUntilFinished: Long) {
                _remainingMs.value = millisUntilFinished
            }

            override fun onFinish() {
                timer = null
                _remainingMs.value = 0L
                dispatch()
            }
        }.start()
    }

    /** Undo. Returns true only if the SOS was really cancelled before sending. */
    fun cancel(): Boolean {
        if (_phase.value != Phase.COUNTING) return false
        timer?.cancel()
        timer = null
        _phase.value = Phase.CANCELLED
        SOSHelper.logCancelledAttempt(getApplication())
        return true
    }

    /** True exactly once - used so the call sequence is started only once. */
    fun claimCalls(): Boolean {
        if (callsClaimed) return false
        callsClaimed = true
        return true
    }

    private fun dispatch() {
        if (_phase.value != Phase.COUNTING) return
        _phase.value = Phase.SENDING

        val app = getApplication<Application>()
        if (!PermissionHelper.checkPermissions(app)) {
            _phase.value = Phase.FAILED
            return
        }

        if (AppPreferences.isTrackingEnabled(app)) {
            handler.postDelayed(locationTimeout, LOCATION_TIMEOUT_MS)
            LocationHelper.getCurrentLocation(app) { location ->
                handler.removeCallbacks(locationTimeout)
                sendAlert(location)
            }
        } else {
            sendAlert(null)
        }
    }

    /** Runs at most once, whichever of "location arrived" / "timeout" happens first. */
    private fun sendAlert(location: Location?) {
        if (alertSent) return
        alertSent = true
        SOSHelper.sendSOSAlert(getApplication(), location) { contacts ->
            if (contacts.isEmpty()) {
                setPhase(Phase.FAILED)
            } else {
                contactsToCall = contacts
                setPhase(Phase.SENT)
            }
        }
    }

    override fun onCleared() {
        timer?.cancel()
        timer = null
        handler.removeCallbacksAndMessages(null)
        super.onCleared()
    }
}
