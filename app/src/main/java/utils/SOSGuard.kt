package com.safeguard.trustnet.utils

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-wide guard: only ONE SOS flow (countdown -> SMS -> calls) can run at a time,
 * no matter if it was started by the SOS button, shake, or the home-screen widget.
 */
object SOSGuard {

    private val active = AtomicBoolean(false)

    /** @return true if this caller now owns the SOS flow, false if one is already running. */
    fun tryBegin(): Boolean = active.compareAndSet(false, true)

    /** Used when an Activity is re-created and must keep owning the running flow. */
    fun forceBegin() {
        active.set(true)
    }

    fun isActive(): Boolean = active.get()

    fun end() {
        active.set(false)
    }
}
