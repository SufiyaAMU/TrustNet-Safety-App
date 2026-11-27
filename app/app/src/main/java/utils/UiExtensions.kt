package com.safeguard.trustnet.utils

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.safeguard.trustnet.R

/** Keeps content clear of the status bar / navigation bar (needed for edge-to-edge on Android 15). */
fun View.applySystemBarInsets(applyTop: Boolean = true, applyBottom: Boolean = true) {
    val startLeft = paddingLeft
    val startTop = paddingTop
    val startRight = paddingRight
    val startBottom = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        v.setPadding(
            startLeft + bars.left,
            startTop + (if (applyTop) bars.top else 0),
            startRight + bars.right,
            startBottom + (if (applyBottom) bars.bottom else 0)
        )
        insets
    }
    ViewCompat.requestApplyInsets(this)
}

/** Subtle "press" animation (touch devices have no hover). The normal click still works. */
@SuppressLint("ClickableViewAccessibility")
fun View.applyPressAnimation(pressedScale: Float = 0.96f) {
    setOnTouchListener { v, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN ->
                v.animate().scaleX(pressedScale).scaleY(pressedScale).setDuration(90L).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
        }
        false
    }
}

/** Fade + slide-up entrance, one view after another. */
fun List<View>.animateEntrance(startDelay: Long = 0L, step: Long = 70L) {
    forEachIndexed { index, view ->
        view.alpha = 0f
        view.translationY = 36f
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(startDelay + index * step)
            .setDuration(320L)
            .start()
    }
}

/** Wires the shared header (back button + title) from layout/include_header.xml. */
fun AppCompatActivity.setupHeader(titleRes: Int) {
    findViewById<TextView>(R.id.tvHeaderTitle)?.setText(titleRes)
    findViewById<View>(R.id.btnBack)?.setOnClickListener { finish() }
}
