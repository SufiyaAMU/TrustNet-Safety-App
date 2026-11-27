package com.safeguard.trustnet

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.safeguard.trustnet.utils.AppPreferences
import com.safeguard.trustnet.utils.EmergencyCallManager
import com.safeguard.trustnet.utils.LocaleHelper
import com.safeguard.trustnet.utils.PermissionHelper
import com.safeguard.trustnet.utils.SOSGuard
import com.safeguard.trustnet.utils.VibrationHelper
import com.safeguard.trustnet.utils.applyPressAnimation
import com.safeguard.trustnet.utils.applySystemBarInsets
import kotlin.math.ceil

/**
 * The ONE place where an SOS starts: SOS button, shake and the home-screen widget all open this screen.
 * Tap SOS -> 5-second countdown with vibration -> UNDO if needed -> otherwise the existing SOS flow
 * (SMS + location, then sequential calls) runs exactly once.
 */
class SOSCountdownActivity : AppCompatActivity() {

    companion object {
        const val ACTION_FROM_WIDGET = "com.safeguard.trustnet.action.SOS_FROM_WIDGET"
        private const val DEBOUNCE_MS = 1500L
        private var lastLaunchTime = 0L

        /** Safe entry point - ignores rapid repeated taps and an SOS that is already running. */
        fun launch(context: Context) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastLaunchTime < DEBOUNCE_MS) return
            lastLaunchTime = now

            if (SOSGuard.isActive()) {
                Toast.makeText(
                    context,
                    LocaleHelper.getString(context, R.string.sos_in_progress),
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            context.startActivity(Intent(context, SOSCountdownActivity::class.java))
        }
    }

    private lateinit var vm: SOSCountdownViewModel
    private lateinit var emergencyCallManager: EmergencyCallManager
    private lateinit var backCallback: OnBackPressedCallback

    private lateinit var tvTitle: TextView
    private lateinit var tvNumber: TextView
    private lateinit var tvSteps: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvHint: TextView
    private lateinit var ivStateIcon: ImageView
    private lateinit var progressRing: CircularProgressIndicator
    private lateinit var progressSending: CircularProgressIndicator
    private lateinit var btnUndo: MaterialButton
    private lateinit var btnClose: MaterialButton

    private var ownsGuard = false
    private var flowFinished = false
    private var lastSecond = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sos_countdown)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        findViewById<View>(R.id.rootLayout).applySystemBarInsets()

        // Only one SOS flow at a time (button, shake and widget all share this guard)
        if (savedInstanceState == null) {
            if (!SOSGuard.tryBegin()) {
                Toast.makeText(this, getString(R.string.sos_in_progress), Toast.LENGTH_SHORT).show()
                finish()
                return
            }
        } else {
            SOSGuard.forceBegin()
        }
        ownsGuard = true

        initViews()
        vm = ViewModelProvider(this)[SOSCountdownViewModel::class.java]
        emergencyCallManager = EmergencyCallManager(this) { onCallsFinished() }

        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                Toast.makeText(this@SOSCountdownActivity, getString(R.string.sos_back_hint), Toast.LENGTH_SHORT).show()
            }
        }
        onBackPressedDispatcher.addCallback(this, backCallback)

        vm.remainingMs.observe(this) { ms ->
            if (vm.phase.value == SOSCountdownViewModel.Phase.COUNTING) renderCountdown(ms)
        }
        vm.phase.observe(this) { phase -> handlePhase(phase) }

        if (vm.phase.value == SOSCountdownViewModel.Phase.IDLE) {
            if (PermissionHelper.checkPermissions(this)) {
                vm.start()
            } else {
                tvSteps.text = getString(R.string.toast_permissions_needed)
                PermissionHelper.requestPermissions(this)
            }
        }
    }

    private fun initViews() {
        tvTitle = findViewById(R.id.tvCountdownTitle)
        tvNumber = findViewById(R.id.tvCountdownNumber)
        tvSteps = findViewById(R.id.tvCountdownSteps)
        tvStatus = findViewById(R.id.tvStatus)
        tvHint = findViewById(R.id.tvCountdownHint)
        ivStateIcon = findViewById(R.id.ivStateIcon)
        progressRing = findViewById(R.id.progressRing)
        progressSending = findViewById(R.id.progressSending)
        btnUndo = findViewById(R.id.btnUndo)
        btnClose = findViewById(R.id.btnClose)

        btnUndo.applyPressAnimation(0.97f)
        btnUndo.setOnClickListener { onUndo() }
        btnClose.setOnClickListener { finish() }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PermissionHelper.PERMISSION_REQUEST_CODE) {
            if (PermissionHelper.checkPermissions(this)) {
                if (vm.phase.value == SOSCountdownViewModel.Phase.IDLE) vm.start()
            } else {
                Toast.makeText(this, getString(R.string.sos_permission_denied), Toast.LENGTH_LONG).show()
                releaseGuard()
                finish()
            }
        }
    }

    // ------------------------------------------------------------------ phases

    private fun handlePhase(phase: SOSCountdownViewModel.Phase?) {
        backCallback.isEnabled = phase == SOSCountdownViewModel.Phase.COUNTING
        when (phase) {
            SOSCountdownViewModel.Phase.COUNTING -> showCountingUi()
            SOSCountdownViewModel.Phase.CANCELLED -> {
                releaseGuard()
                finish()
            }
            SOSCountdownViewModel.Phase.SENDING -> showSendingUi()
            SOSCountdownViewModel.Phase.SENT -> {
                showCallingUi()
                if (vm.claimCalls() && !isFinishing && !isDestroyed) {
                    emergencyCallManager.start(vm.contactsToCall)
                }
            }
            SOSCountdownViewModel.Phase.FAILED -> {
                showFailedUi()
                releaseGuard()
            }
            else -> Unit
        }
    }

    private fun onUndo() {
        if (vm.cancel()) {
            VibrationHelper.cancel(this)
            Toast.makeText(this, getString(R.string.sos_cancelled_toast), Toast.LENGTH_SHORT).show()
            releaseGuard()
            finish()
        }
    }

    private fun onCallsFinished() {
        flowFinished = true
        releaseGuard()
        if (!isFinishing && !isDestroyed) {
            tvTitle.setText(R.string.sos_sent_title)
            tvStatus.setText(R.string.sos_done_desc)
            btnClose.setText(R.string.common_close)
        }
    }

    private fun releaseGuard() {
        if (ownsGuard) {
            SOSGuard.end()
            ownsGuard = false
        }
    }

    // ------------------------------------------------------------------ countdown rendering

    private fun renderCountdown(ms: Long) {
        val seconds = ceil(ms / 1000.0).toInt().coerceIn(0, SOSCountdownViewModel.TOTAL_SECONDS)
        progressRing.setProgressCompat((ms * 1000L / SOSCountdownViewModel.TOTAL_MS).toInt(), false)
        if (seconds >= 1) tvNumber.text = seconds.toString()
        if (seconds >= 1 && seconds != lastSecond) {
            lastSecond = seconds
            tvSteps.text = (SOSCountdownViewModel.TOTAL_SECONDS downTo seconds)
                .joinToString(separator = "... ", postfix = "...")
            vibrateForSecond(seconds)
        }
    }

    /** Short, non-continuous haptic pattern: double buzz at the start, light tick each second, stronger at 1. */
    private fun vibrateForSecond(seconds: Int) {
        if (!AppPreferences.isVibrationEnabled(this)) return
        when (seconds) {
            SOSCountdownViewModel.TOTAL_SECONDS -> VibrationHelper.pattern(this, longArrayOf(0L, 220L, 110L, 220L))
            1 -> VibrationHelper.pulse(this, 380L)
            else -> VibrationHelper.pulse(this, 70L)
        }
    }

    // ------------------------------------------------------------------ UI states

    private fun showCountingUi() {
        tvTitle.setText(R.string.sos_countdown_title)
        progressRing.visibility = View.VISIBLE
        tvNumber.visibility = View.VISIBLE
        ivStateIcon.visibility = View.GONE
        tvSteps.visibility = View.VISIBLE
        progressSending.visibility = View.GONE
        tvStatus.visibility = View.GONE
        tvHint.visibility = View.VISIBLE
        btnUndo.visibility = View.VISIBLE
        btnClose.visibility = View.GONE
    }

    private fun showSendingUi() {
        VibrationHelper.cancel(this)
        tvTitle.setText(R.string.sos_sending)
        progressRing.visibility = View.GONE
        tvNumber.visibility = View.GONE
        ivStateIcon.setImageResource(R.drawable.ic_location)
        ivStateIcon.visibility = View.VISIBLE
        tvSteps.visibility = View.GONE
        progressSending.visibility = View.VISIBLE
        tvStatus.setText(R.string.sos_sending_desc)
        tvStatus.visibility = View.VISIBLE
        tvHint.visibility = View.GONE
        btnUndo.visibility = View.GONE
        btnClose.visibility = View.GONE
    }

    private fun showCallingUi() {
        tvTitle.setText(R.string.sos_sent_title)
        progressRing.visibility = View.GONE
        tvNumber.visibility = View.GONE
        ivStateIcon.setImageResource(R.drawable.ic_check_circle)
        ivStateIcon.visibility = View.VISIBLE
        tvSteps.visibility = View.GONE
        progressSending.visibility = View.GONE
        tvStatus.setText(R.string.sos_sent_calling)
        tvStatus.visibility = View.VISIBLE
        tvHint.visibility = View.GONE
        btnUndo.visibility = View.GONE
        btnClose.setText(R.string.sos_stop_close)
        btnClose.visibility = View.VISIBLE
    }

    private fun showFailedUi() {
        tvTitle.setText(R.string.sos_failed_title)
        progressRing.visibility = View.GONE
        tvNumber.visibility = View.GONE
        ivStateIcon.setImageResource(R.drawable.ic_warning)
        ivStateIcon.visibility = View.VISIBLE
        tvSteps.visibility = View.GONE
        progressSending.visibility = View.GONE
        tvStatus.setText(R.string.sos_not_sent)
        tvStatus.visibility = View.VISIBLE
        tvHint.visibility = View.GONE
        btnUndo.visibility = View.GONE
        btnClose.setText(R.string.common_close)
        btnClose.visibility = View.VISIBLE
    }

    // ------------------------------------------------------------------ lifecycle

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Tapped the widget again: ignore while an SOS is running, restart only after it is finished
        if (flowFinished) {
            finish()
            startActivity(Intent(this, SOSCountdownActivity::class.java))
        }
    }

    override fun onDestroy() {
        VibrationHelper.cancel(this)
        if (ownsGuard && !isChangingConfigurations) {
            SOSGuard.end()
            ownsGuard = false
        }
        super.onDestroy()
    }
}
