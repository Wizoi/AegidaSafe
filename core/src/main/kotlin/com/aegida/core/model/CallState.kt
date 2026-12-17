package com.aegida.core.model

import java.time.Duration
import java.time.Instant

/**
 * Whether the owner is on a call, as the phone's sound mode says (docs/scenarios/sign-in-requests.md). [startedAt] and [endedAt] are
 * the last call's times as Aegida noted them while running (Android 12+, kept in memory only); null when it did not see them (Android
 * 10 and 11, or after its process was restarted). Never a number or who is calling.
 */
data class CallState(val inCall: Boolean, val startedAt: Instant?, val endedAt: Instant?) {

    /**
     * A notice posted at [postedAt] came during a call or at most [AFTER] after one ended. Without call times only a call going on [now]
     * counts, and then only a notice from the last [AFTER] (SI17).
     */
    fun near(postedAt: Instant, now: Instant): Boolean {
        val start = startedAt
        val end = endedAt
        return when {
            inCall && start == null -> !postedAt.isBefore(now.minus(AFTER))
            inCall -> !postedAt.isBefore(start!!.minus(SLACK))
            end != null && start != null -> !postedAt.isBefore(start.minus(SLACK)) && !postedAt.isAfter(end.plus(AFTER))
            end != null -> !postedAt.isBefore(end.minus(AFTER)) && !postedAt.isAfter(end.plus(AFTER))
            else -> false
        }
    }

    companion object {
        val None = CallState(inCall = false, startedAt = null, endedAt = null)

        /** A sign-in request this long after a call ended is still tied to it. */
        val AFTER: Duration = Duration.ofMinutes(10)

        /** A request posted just before the sound mode changed (the two are read separately) still counts as during the call. */
        private val SLACK: Duration = Duration.ofSeconds(30)

        // AudioManager's mode values (stable since API 1-30), written here so :core stays free of android.*.
        const val MODE_RINGTONE = 1
        const val MODE_IN_CALL = 2
        const val MODE_IN_COMMUNICATION = 3
        const val MODE_CALL_SCREENING = 4
        const val MODE_CALL_REDIRECT = 5
        const val MODE_COMMUNICATION_REDIRECT = 6

        /** The phone is ringing, on a phone call, or on a call in an app (WhatsApp and the like). */
        fun isCallMode(mode: Int): Boolean = mode in MODE_RINGTONE..MODE_COMMUNICATION_REDIRECT
    }
}
