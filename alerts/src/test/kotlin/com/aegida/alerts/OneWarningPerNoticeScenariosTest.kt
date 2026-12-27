package com.aegida.alerts

import com.aegida.core.alert.Guardians
import com.aegida.core.feed.ThreatFeed
import com.aegida.core.health.Trigger
import com.aegida.core.model.NotificationEvent
import com.aegida.core.model.PrivateDns
import com.aegida.core.model.Setup
import com.aegida.core.model.Snapshot
import com.aegida.core.net.NtfyTopic
import com.aegida.core.oem.Reading
import com.aegida.core.text.Problem
import com.aegida.detectors.Evaluator
import com.aegida.detectors.EvaluatorMemory
import com.aegida.detectors.LinkDetector
import com.aegida.testkit.FakeBaselines
import com.aegida.testkit.FakeCheckLog
import com.aegida.testkit.FakeFeedStore
import com.aegida.testkit.FakeOutbox
import com.aegida.testkit.FakeSetupStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/**
 * One notice is one new warning (findings #213, Kevin, Dec 27), through the one check path with the real stores' fakes: what Mom and the
 * guardian get when a chat notice, which carries the whole conversation, comes again and again.
 */
class OneWarningPerNoticeScenariosTest {
    private val now = Instant.now()
    private val topic = NtfyTopic("aegida_" + "q8W2e4R6".repeat(4))
    private val setupStore = FakeSetupStore(Setup("security.cloudflare-dns.com", emptySet()))
    private val findings = Findings()
    private val owner = Owner()
    private val http = Http()
    private val outbox = FakeOutbox()
    private val guardians = FakeGuardians(Guardians(alertsOn = true, ownerName = "Ruth", firstTopic = topic))
    private val baselines = FakeBaselines()
    private val evaluator = Evaluator(
        setOf(LinkDetector()), { now },
        EvaluatorMemory(setupStore, FakeFeedStore(ThreatFeed.of(now, emptyList(), listOf("evil.example"), emptyList())), FakeCheckLog(), outbox, baselines),
        findings = findings,
    )
    private val pipeline = AlertPipeline(findings, owner, History(), GuardianLine(guardians, NtfySender(http), outbox)) { now }
    private val runner = CheckRunner(
        { snapshot() }, evaluator, pipeline, BaselineKeeper(setupStore, baselines),
        OutboxFlusher(outbox, NtfySender(http), History(), guardians, { now }), CheckGate(AlertGate()),
    )

    private fun snapshot() =
        Snapshot(now, PrivateDns.Hostname("security.cloudflare-dns.com"), "com.android.chrome", true, true, Reading.NotPresent, Reading.NotPresent)

    private fun chat(text: String) =
        NotificationEvent("0|com.google.android.apps.messaging|5|chat|10000", "com.google.android.apps.messaging", "chat", "Chase", text, now)

    @Test fun aChatWithTwoBadLinksWarnsOnceAndANewLinkLaterInItWarnsOnceMore() = runTest {
        val first = "Go to paypa1-help.com or evil.example/claim now"
        assertEquals(listOf(Problem.ScamLink), runner.run(Trigger.NotificationPosted, chat(first)).findings.map { it.key.problem }) // OM1
        assertEquals(1, owner.shown.size)
        assertEquals("one note for one message", 1, http.bodies.size)

        runner.run(Trigger.NotificationPosted, chat(first)) // OM7: the same notice again, still open
        assertEquals(1, owner.shown.size)
        assertEquals(1, http.bodies.size)

        runner.run(Trigger.NotificationPosted, chat("$first\nSorry, the real one is amaz0n-help.com")) // OM13: the next text in the chat
        assertEquals("the new link in the chat warns", 2, owner.shown.size)
        assertEquals(setOf("evil.example", "amaz0n-help.com"), findings.open().map { it.key.subject }.toSet())
    }
}
