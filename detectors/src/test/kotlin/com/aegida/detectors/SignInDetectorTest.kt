package com.aegida.detectors

import com.aegida.core.model.CallState
import com.aegida.core.model.Evidence
import com.aegida.core.model.NotificationEvent
import com.aegida.core.model.Snapshot
import com.aegida.core.text.Problem
import com.aegida.detectors.Fixtures.now
import com.aegida.testkit.aPlayApp
import com.aegida.testkit.aSystemApp
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** docs/scenarios/sign-in-requests.md, the detector's rows. */
class SignInDetectorTest {
    private val tLife = "com.tmobile.tuesdays"
    private fun ago(minutes: Long): Instant = now.minus(Duration.ofMinutes(minutes))
    private val onACall = CallState(inCall = true, startedAt = ago(5), endedAt = null)
    private val noCall = CallState.None

    private fun phone(call: CallState = noCall, sim: String? = "us", network: String? = "us"): Snapshot =
        Fixtures.snapshot().copy(call = call, simCountry = sim, networkCountry = network, apps = listOf(aPlayApp(tLife)))

    private fun request(
        text: String = "Is this you signing in? Tap to approve or deny.",
        title: String = "T-Mobile",
        pkg: String = tLife,
        at: Instant = now,
        channel: String? = "verification",
        conversation: Boolean = false,
        category: String? = null,
    ) = NotificationEvent("0|$pkg|7|req|10000", pkg, channel, title, text, at, category = category, conversation = conversation)

    private fun problems(event: NotificationEvent, snapshot: Snapshot = phone(onACall)): List<Problem> =
        SignInDetector().evaluate(Fixtures.inputs(snapshot = snapshot, event = event)).map { it.key.problem }

    @Test fun anApprovalRequestDuringACallIsCaught() {
        val findings = SignInDetector().evaluate(Fixtures.inputs(snapshot = phone(onACall), event = request()))
        val finding = findings.single()
        assertEquals(Problem.SignInDuringCall, finding.key.problem)
        assertEquals(tLife, finding.key.subject)
        assertEquals(request().key, finding.evidence[Evidence.NOTIFICATION_KEY])
        assertEquals("tuesdays", finding.evidence[Evidence.APP_LABEL])
        for (words in listOf(
            "Approve sign-in request?", "Login request: tap to approve", "Are you trying to sign in? Tap 42 on your phone",
            "Confirm it's you logging in to T-Mobile", "Did you just try to log in?", "Verification request: is it you signing in?",
        )) {
            assertEquals(words, listOf(Problem.SignInDuringCall), problems(request(text = words)))
        }
    }

    @Test fun anApprovalRequestSoonAfterACallIsCaught() {
        val ended = CallState(inCall = false, startedAt = ago(20), endedAt = ago(10))
        assertEquals(listOf(Problem.SignInDuringCall), problems(request(), phone(ended)))
    }

    @Test fun anApprovalRequestLongAfterACallIsLeftAlone() {
        val ended = CallState(inCall = false, startedAt = ago(30), endedAt = ago(11))
        assertEquals(emptyList<Problem>(), problems(request(), phone(ended)))
    }

    @Test fun anApprovalRequestWithNoCallIsLeftAlone() {
        assertEquals(emptyList<Problem>(), problems(request(), phone(noCall)))
    }

    @Test fun aRequestNamingAnotherCountryIsCaughtWithoutACall() {
        assertEquals(listOf(Problem.SignInFromAbroad), problems(request(text = "Is this you signing in near Lagos, Nigeria?"), phone(noCall)))
        assertEquals(listOf(Problem.SignInFromAbroad), problems(request(text = "Approve sign-in? Location: Russia"), phone(noCall)))
    }

    @Test fun aRequestNamingHerOwnCountryIsLeftAlone() {
        assertEquals(emptyList<Problem>(), problems(request(text = "Is this you signing in near Seattle, WA, United States?"), phone(noCall)))
        assertEquals(
            "the SIM alone decides when the network is unreadable",
            emptyList<Problem>(),
            problems(request(text = "Is this you signing in near Seattle, WA, United States?"), phone(noCall, network = null)),
        )
    }

    @Test fun withNoSimCountryNoCountryIsCalledForeign() {
        assertEquals(emptyList<Problem>(), problems(request(text = "Is this you signing in near Lagos, Nigeria?"), phone(noCall, sim = null)))
        assertEquals(
            "the call rule still works",
            listOf(Problem.SignInDuringCall),
            problems(request(text = "Is this you signing in near Lagos, Nigeria?"), phone(onACall, sim = null)),
        )
    }

    @Test fun placeNamesThatAreAlsoUsStatesOrNamesAreNotForeign() {
        for (text in listOf(
            "Is this you signing in near Atlanta, Georgia?", "Is this you signing in on Jordan's iPhone?", "Is this you signing in? Chad's laptop",
            "Is this you signing in near Panama City, FL?", "Is this you signing in near Lebanon, PA?", "Is this you signing in near Indianapolis, Indiana?",
        )) {
            assertEquals(text, emptyList<Problem>(), problems(request(text = text), phone(noCall)))
        }
        assertEquals(listOf(Problem.SignInFromAbroad), problems(request(text = "Is this you signing in near Niamey, Niger?"), phone(noCall)))
        for (text in listOf("Is this you signing in near Moscow, Russia, RU?", "Approve sign-in? Location: China, IP 1.2.3.4")) {
            assertEquals(text, listOf(Problem.SignInFromAbroad), problems(request(text = text), phone(noCall)))
        }
        for (text in listOf("Is this you signing in near Santa Fe, New Mexico?", "Is this you signing in near Newark, New Jersey?")) {
            assertEquals(text, emptyList<Problem>(), problems(request(text = text), phone(noCall)))
        }
    }

    @Test fun shortCountryNamesInPromptsAreRead() {
        assertEquals(emptyList<Problem>(), problems(request(text = "Is this you signing in? Location: Dallas, TX, USA"), phone(noCall)))
        assertEquals(listOf(Problem.SignInFromAbroad), problems(request(text = "Is this you signing in? Location: London, UK"), phone(noCall)))
        assertEquals(listOf(Problem.SignInFromAbroad), problems(request(text = "Is this you signing in from the Russian Federation?"), phone(noCall)))
    }

    @Test fun travellingInTheNamedCountryIsLeftAlone() {
        val text = "Is this you signing in near Cancun, Mexico?"
        assertEquals(emptyList<Problem>(), problems(request(text = text), phone(noCall, network = "mx")))
        assertEquals("network unreadable: the SIM rule alone", listOf(Problem.SignInFromAbroad), problems(request(text = text), phone(noCall, network = null)))
    }

    @Test fun duringACallAndAbroadIsOneWarning() {
        assertEquals(listOf(Problem.SignInDuringCall), problems(request(text = "Is this you signing in near Lagos, Nigeria?"), phone(onACall)))
    }

    @Test fun ordinaryNoticesDuringACallAreLeftAlone() {
        for (text in listOf(
            "Your payment of $42.00 was approved", "Your code is 123456", "You signed in on a new device", "Your parcel arrives today",
            "Approve the meeting invite from Sam", "Sign in to see your bill", "Breaking: storm warning for Seattle",
        )) {
            assertEquals(text, emptyList<Problem>(), problems(request(text = text, title = "Updates")))
        }
    }

    @Test fun aMessageAskingIsThisYouIsNeverHidden() {
        val sms = Fixtures.snapshot().smsApp!!
        val dialer = Fixtures.snapshot().dialerApp!!
        val asks = "Mom is this you trying to sign in to Netflix?"
        assertEquals(emptyList<Problem>(), problems(request(text = asks, pkg = sms)))
        assertEquals(emptyList<Problem>(), problems(request(text = asks, pkg = dialer)))
        assertEquals(emptyList<Problem>(), problems(request(text = asks, pkg = "com.whatsapp", conversation = true)))
        assertEquals(emptyList<Problem>(), problems(request(text = asks, pkg = com.aegida.core.model.Aegida.PACKAGE)))
        assertEquals("tagged msg but not a chat: still checked", listOf(Problem.SignInDuringCall), problems(request(category = "msg")))
    }

    @Test fun aNewSignInNoticeThatAsksNothingIsLeftAlone() {
        assertEquals(emptyList<Problem>(), problems(request(text = "New sign-in on Windows. If this was you, you don't need to do anything.", title = "Google")))
    }

    @Test fun aLateRequestIsJudgedByWhenItWasPostedNotWhenItIsChecked() {
        val callEndedLongAgo = CallState(inCall = false, startedAt = ago(70), endedAt = ago(60))
        assertEquals(listOf(Problem.SignInDuringCall), problems(request(at = ago(65)), phone(callEndedLongAgo)))
        assertEquals(emptyList<Problem>(), problems(request(at = ago(5)), phone(callEndedLongAgo)))
    }

    @Test fun aSystemAppsRequestCounts() {
        val gms = "com.google.android.gms"
        val snapshot = phone(onACall).copy(apps = listOf(aSystemApp(gms)))
        assertEquals(listOf(Problem.SignInDuringCall), problems(request(pkg = gms, title = "Google", text = "Are you trying to sign in?"), snapshot))
    }

    @Test fun aWebsiteNoticeIsLeftToTheWebsiteRules() {
        assertEquals(emptyList<Problem>(), problems(request(pkg = "com.android.chrome", channel = "web:https://evil.example;1")))
    }
}
