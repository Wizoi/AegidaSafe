package com.aegida.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** When a notice counts as "near a call" (docs/scenarios/sign-in-requests.md). */
class CallStateTest {
    private val now = Instant.now()
    private fun ago(minutes: Long) = now.minus(Duration.ofMinutes(minutes))

    /** SI17: after a restart, or on Android 10 and 11, Aegida knows only whether a call is going on now. */
    @Test fun withNoCallTimesOnlyACallNowCounts() {
        val callNow = CallState(inCall = true, startedAt = null, endedAt = null)
        assertTrue("a fresh request during a call now", callNow.near(ago(1), now))
        assertTrue("ten minutes ago, still on the call", callNow.near(ago(10), now))
        assertFalse("an old request is not tied to this call", callNow.near(ago(11), now))
        assertFalse("no call now and no times: nothing is near", CallState.None.near(ago(1), now))
    }

    /** SI29: the phone ringing is a call for this rule; so are a phone call and a call app (WhatsApp). */
    @Test fun ringingCountsAsACall() {
        assertTrue(CallState.isCallMode(CallState.MODE_RINGTONE))
        assertTrue(CallState.isCallMode(CallState.MODE_IN_CALL))
        assertTrue(CallState.isCallMode(CallState.MODE_IN_COMMUNICATION))
        assertFalse("normal sound mode", CallState.isCallMode(0))
    }

    /** SI2, SI3, SI16: with call times, the notice's own post time decides, not the time of the check. */
    @Test fun withCallTimesThePostTimeDecides() {
        val ended = CallState(inCall = false, startedAt = ago(30), endedAt = ago(20))
        assertTrue("during the call", ended.near(ago(25), now))
        assertTrue("ten minutes after it ended", ended.near(ago(10), now))
        assertFalse("eleven minutes after", ended.near(ago(9), now))
        assertFalse("long before the call", ended.near(ago(60), now))
        val going = CallState(inCall = true, startedAt = ago(30), endedAt = null)
        assertTrue("posted during a call still going, checked late", going.near(ago(25), now))
        assertFalse("posted well before this call started", going.near(ago(45), now))
    }

    /** SI49: Aegida started during a call (start unknown) and saw it end: up to 10 minutes either side of the end counts. */
    @Test fun aCallSeenOnlyEndingCountsTenMinutesEitherSideOfTheEnd() {
        val endedOnly = CallState(inCall = false, startedAt = null, endedAt = ago(20))
        assertTrue(endedOnly.near(ago(25), now))
        assertTrue(endedOnly.near(ago(10), now))
        assertFalse(endedOnly.near(ago(31), now))
        assertFalse(endedOnly.near(ago(9), now))
    }

    /** SI50: a request posted a few seconds before the phone said the call began still counts (the two are read apart). */
    @Test fun aRequestSecondsBeforeTheCallBeganCounts() {
        val going = CallState(inCall = true, startedAt = now.minusSeconds(60), endedAt = null)
        assertTrue(going.near(now.minusSeconds(80), now))
        assertFalse(going.near(now.minusSeconds(100), now))
    }
}
