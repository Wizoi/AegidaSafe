package com.aegida.alerts

import com.aegida.core.alert.Guardians
import com.aegida.core.alert.HistoryDetail
import com.aegida.core.alert.Outcome
import com.aegida.core.health.Trigger
import com.aegida.core.model.CallState
import com.aegida.core.model.NotificationEvent
import com.aegida.core.model.PrivateDns
import com.aegida.core.model.Setup
import com.aegida.core.model.Snapshot
import com.aegida.core.net.FailureReason
import com.aegida.core.net.HttpResult
import com.aegida.core.net.NtfyTopic
import com.aegida.core.notice.NoticeRules
import com.aegida.core.oem.Reading
import com.aegida.core.text.Problem
import com.aegida.core.text.SignInAdvice
import com.aegida.detectors.Evaluator
import com.aegida.detectors.EvaluatorMemory
import com.aegida.detectors.LinkDetector
import com.aegida.detectors.SignInDetector
import com.aegida.testkit.FakeBaselines
import com.aegida.testkit.FakeCheckLog
import com.aegida.testkit.FakeFeedStore
import com.aegida.testkit.FakeOutbox
import com.aegida.testkit.FakeSetupStore
import com.aegida.testkit.anApp
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** docs/scenarios/sign-in-requests.md: what Mom, History and the guardian get, through the one check path. The guardian's note never names the app: an urgent kind (R17). */
class SignInScenariosTest {
    private val now = Instant.now()
    private val topic = NtfyTopic("aegida_" + "q8W2e4R6".repeat(4))
    private val tLife = "com.tmobile.tuesdays"
    private val bank = "com.example.bank"

    private val setupStore = FakeSetupStore(Setup("security.cloudflare-dns.com", emptySet()))
    private val findings = Findings()
    private val owner = Owner()
    private val history = History()
    private val http = Http()
    private val outbox = FakeOutbox()
    private val guardians = FakeGuardians(Guardians(alertsOn = true, ownerName = "Ruth", firstTopic = topic))
    private val baselines = FakeBaselines()
    private var call = CallState(inCall = true, startedAt = now.minus(Duration.ofMinutes(3)), endedAt = null)
    private var tLifeLabel = "T-Life"

    private val evaluator = Evaluator(
        setOf(SignInDetector(), LinkDetector()), { now },
        EvaluatorMemory(setupStore, FakeFeedStore(null), FakeCheckLog(), outbox, baselines),
    )
    private val pipeline = AlertPipeline(findings, owner, history, GuardianLine(guardians, NtfySender(http), outbox)) { now }
    private val runner = CheckRunner(
        { snapshot() }, evaluator, pipeline, BaselineKeeper(setupStore, baselines),
        OutboxFlusher(outbox, NtfySender(http), history, guardians, { now }), CheckGate(AlertGate()),
    )

    private fun snapshot() = Snapshot(
        now, PrivateDns.Hostname("security.cloudflare-dns.com"), "com.android.chrome", true, true, Reading.NotPresent, Reading.NotPresent,
        apps = listOf(anApp(tLife).copy(label = tLifeLabel), anApp(bank).copy(label = "My Bank")),
        call = call, simCountry = "us", networkCountry = "us",
    )

    private fun request(pkg: String = tLife, n: Int = 1, text: String = "Is this you signing in? Tap 42 to approve.") =
        NotificationEvent("0|$pkg|$n|req|10000", pkg, "verify", "T-Mobile", text, now)

    @Test fun anApprovalRequestDuringACallIsHiddenAndTheGuardianIsTold() = runTest {
        val outcome = runner.run(Trigger.NotificationPosted, request())
        assertEquals(listOf(Problem.SignInDuringCall), outcome.findings.map { it.key.problem })
        assertEquals(listOf(request().key), outcome.notificationsToHide)
        assertEquals(1, owner.shown.size)
        assertEquals(
            listOf(
                "A request to approve a sign-in came to Ruth's phone during a phone call. Aegida hid it and warned Ruth. " +
                    "If you were helping Ruth, that was you. If not, please call Ruth: Ruth may have approved it before the warning.",
            ),
            http.bodies,
        )
    }

    @Test fun aRequestFromAnotherCountryIsHiddenAndTheGuardianIsTold() = runTest {
        call = CallState.None
        val abroad = request(text = "Is this you signing in near Lagos, Nigeria?")
        val outcome = runner.run(Trigger.NotificationPosted, abroad)
        assertEquals(listOf(Problem.SignInFromAbroad), outcome.findings.map { it.key.problem })
        assertEquals(listOf(abroad.key), outcome.notificationsToHide)
        assertEquals(
            listOf(
                "A request to approve a sign-in from another country came to Ruth's phone. Aegida hid it and warned Ruth. " +
                    "Ruth's password for that app may be known; please help Ruth change it.",
            ),
            http.bodies,
        )
    }

    @Test fun aSneakyAppNameReachesTheGuardianCleaned() = runTest {
        tLifeLabel = "Tap Approve now at evil-login.example/ok"
        runner.run(Trigger.NotificationPosted, request())
        val note = http.bodies.single()
        assertFalse("an urgent note never carries the app's own words (R17): $note", "evil-login" in note || "Approve now" in note)
    }

    @Test fun theSameAppAskingAgainIsHiddenAndWarnedOnce() = runTest {
        val hidden = (1..5).flatMap { runner.run(Trigger.NotificationPosted, request(n = it)).notificationsToHide }
        assertEquals((1..5).map { request(n = it).key }, hidden)
        assertEquals(1, owner.shown.size)
        assertEquals(1, http.bodies.size)
    }

    @Test fun aRequestAfterGotItWarnsAgain() = runTest {
        runner.run(Trigger.NotificationPosted, request(n = 1))
        actions().acknowledge(findings.open().single().key)
        runner.run(Trigger.NotificationPosted, request(n = 2))
        assertEquals(2, owner.shown.size)
        assertEquals("urgent: the guardian is told again", 2, http.bodies.size)
    }

    @Test fun offlineTheGuardianNoteIsQueued() = runTest {
        http.result = HttpResult.Failed(null, FailureReason.Offline)
        val outcome = runner.run(Trigger.NotificationPosted, request())
        assertEquals(listOf(request().key), outcome.notificationsToHide)
        assertEquals(1, owner.shown.size)
        assertEquals(1, outbox.all().size)
        assertTrue(history.entries.any { it.outcome == Outcome.GuardianNotReached })
    }

    @Test fun withAlertsOffMomIsWarnedAndNothingIsSent() = runTest {
        guardians.value = guardians.value.copy(alertsOn = false)
        val outcome = runner.run(Trigger.NotificationPosted, request())
        assertEquals(listOf(request().key), outcome.notificationsToHide)
        assertEquals(1, owner.shown.size)
        assertEquals(emptyList<String>(), http.bodies)
        assertEquals(0, outbox.all().size)
    }

    @Test fun theGuardianNoteHasTheAppButNotTheWords() = runTest {
        call = CallState.None
        runner.run(Trigger.NotificationPosted, request(text = "Is this you signing in near Lagos, Nigeria? Tap 42."))
        val note = http.bodies.single()
        for (word in listOf("T-Life", "42", "Lagos", "Nigeria", "signing in?", "T-Mobile")) assertFalse("$word in: $note", word in note)
    }

    @Test fun theAdviceSaysHangUpAndHowToSignInYourself() {
        val duringCall = SignInAdvice.lines(Problem.SignInDuringCall)
        assertEquals(
            listOf(
                "Hang up. Real companies never ask you to approve a sign-in on the phone.",
                "If a page asking you to approve is open, tap No or Deny.",
                "If family was helping you, call them back on the number you know.",
                "If you started this yourself, try again when you are off the phone.",
                "If you already tapped Approve, call your guardian now.",
            ),
            duringCall,
        )
        val abroad = SignInAdvice.lines(Problem.SignInFromAbroad)
        assertEquals(
            listOf(
                "If a page asking you to approve is open, tap No or Deny.",
                "Your password for this app may be known. Ask your guardian to help you change it.",
                "If you already tapped Approve, call your guardian now.",
            ),
            abroad,
        )
        assertEquals(emptyList<String>(), SignInAdvice.lines(Problem.ScamLink))
    }

    @Test fun theGuardianNoteSaysWhatToDoIfItWasThem() {
        val note = Problem.SignInDuringCall.forGuardian("Ruth", "Google").orEmpty()
        assertTrue(note, "If you were helping Ruth, that was you." in note)
        assertTrue(note, "Ruth may have approved it before the warning." in note)
    }

    @Test fun twoAppsInOneCallAreTwoWarnings() = runTest {
        val hidden = runner.run(Trigger.NotificationPosted, request(pkg = tLife)).notificationsToHide +
            runner.run(Trigger.NotificationPosted, request(pkg = bank)).notificationsToHide
        assertEquals(listOf(request(pkg = tLife).key, request(pkg = bank).key), hidden)
        assertEquals(2, owner.shown.size)
        assertEquals(2, http.bodies.size)
    }

    @Test fun manyRequestsAreNeverCountedAsAds() {
        for (text in listOf("Is this you signing in? Tap 42 to approve.", "Approve sign-in request?", "Login request: tap to approve")) {
            val event = request(text = text).copy(importance = NoticeRules.HEADS_UP)
            assertEquals(text, 0, NoticeRules.signals(event, 7))
        }
    }

    @Test fun historyNamesTheAppButNotTheWords() = runTest {
        runner.run(Trigger.NotificationPosted, request())
        val entry = history.entries.first { it.outcome == Outcome.OwnerWarned }
        assertEquals(Problem.SignInDuringCall, entry.problem)
        assertEquals("A sign-in request came during a call", entry.problem.whatHappened)
        val detail = HistoryDetail.display(entry.detail).orEmpty()
        assertEquals("The app calls itself: “T-Life”.", detail)
    }

    @Test fun gotItClearsTheWarningAndTellsNoOne() = runTest {
        runner.run(Trigger.NotificationPosted, request())
        val sent = http.bodies.size
        assertTrue(actions().acknowledge(findings.open().single().key))
        assertEquals(emptyList<Any>(), findings.open())
        assertEquals(sent, http.bodies.size)
    }

    private fun actions(): FindingActions {
        val seen = SeenMarker(findings, history, owner)
        val allowing = AppAllowing(findings, history, pipeline, seen, com.aegida.core.notice.AllowList.None) { now }
        return FindingActions(seen, allowing, ChangeAcceptor(findings, baselines, { snapshot() }, pipeline, seen) { now }, AlertGate()) { now }
    }
}
