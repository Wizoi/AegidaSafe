package com.aegida.platform.snapshot

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.telephony.TelephonyManager
import com.aegida.core.model.CallState
import com.aegida.core.time.Clock

/**
 * Whether the owner is on a call, from the phone's sound mode (no permission; docs/scenarios/sign-in-requests.md). From Android 12 the
 * phone tells Aegida each time the mode changes, so it notes when a call starts and ends, in memory only (never a number or who called).
 * On Android 10 and 11, and for a call already going on when Aegida's process started, the start is unknown and only "on a call now"
 * counts (SI17).
 */
class CallWatch(private val context: Context, private val clock: Clock) {
    private var watching = false
    private var wasInCall = false
    private var startedAt: java.time.Instant? = null
    private var endedAt: java.time.Instant? = null

    /** Called once when the process starts. A call already going on keeps an unknown start. */
    @Synchronized
    fun start() {
        if (watching || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        wasInCall = CallState.isCallMode(audio.mode)
        watching = runCatching { audio.addOnModeChangedListener(context.mainExecutor) { mode -> changed(CallState.isCallMode(mode)) } }.isSuccess
    }

    @Synchronized
    private fun changed(inCall: Boolean) {
        if (inCall && !wasInCall) { startedAt = clock.now(); endedAt = null }
        if (!inCall && wasInCall) endedAt = clock.now()
        wasInCall = inCall
    }

    /** The call state now, with the last call's times when they were seen. */
    @Synchronized
    fun read(): CallState {
        // An unreadable mode is not a call ending: the noted times stay as they are.
        val mode = runCatching { context.getSystemService(AudioManager::class.java)?.mode }.getOrNull()
            ?: return CallState(watching && wasInCall, startedAt.takeIf { watching }, endedAt.takeIf { watching })
        val inCall = CallState.isCallMode(mode)
        if (!watching) return CallState(inCall, null, null)
        changed(inCall) // a change the listener has not delivered yet
        return CallState(inCall, startedAt, endedAt)
    }

    /** The SIM card's and the current network's countries, two lower-case letters, or null when the phone says nothing (no permission). */
    fun countries(): Pair<String?, String?> {
        val phone = runCatching { context.getSystemService(TelephonyManager::class.java) }.getOrNull()
        fun clean(raw: String?) = raw?.trim()?.lowercase()?.takeIf { it.length == 2 }
        return clean(runCatching { phone?.simCountryIso }.getOrNull()) to clean(runCatching { phone?.networkCountryIso }.getOrNull())
    }
}
