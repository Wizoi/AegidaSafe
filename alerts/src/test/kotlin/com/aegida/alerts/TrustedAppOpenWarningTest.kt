package com.aegida.alerts

import com.aegida.core.alert.Guardians
import com.aegida.core.alert.Outcome
import com.aegida.core.model.DetectorId
import com.aegida.core.model.FindingState
import com.aegida.core.model.InstalledApp
import com.aegida.core.model.NotificationEvent
import com.aegida.core.model.PrivateDns
import com.aegida.core.model.Setup
import com.aegida.core.model.Snapshot
import com.aegida.core.net.NtfyTopic
import com.aegida.core.oem.Reading
import com.aegida.core.text.Problem
import com.aegida.detectors.Inputs
import com.aegida.detectors.LinkDetector
import com.aegida.testkit.FakeBaselines
import com.aegida.testkit.FakeOutbox
import com.aegida.testkit.aPlayApp
import com.aegida.testkit.anAppOpenedFromAFile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Row TA15 of docs/scenarios/scam-texts.md (findings #208): a look-alike warning about a RoboForm notice was already open when the
 * update that trusts RoboForm arrives. The warning is made by the real [LinkDetector] over the same notice, first with RoboForm as a
 * copy opened from a file (warned about) and then as Play installed it (not warned about, TA1).
 */
class TrustedAppOpenWarningTest {
    private val now = Instant.now()
    private val findings = Findings()
    private val owner = Owner()
    private val history = History()
    private val http = Http()
    private val outbox = FakeOutbox()
    private val guardians = FakeGuardians(Guardians(alertsOn = true, ownerName = "Ruth", firstTopic = NtfyTopic.generate("Ruth", java.util.Random(3))))
    private val pipeline = AlertPipeline(findings, owner, history, GuardianLine(guardians, NtfySender(http), outbox)) { now }
    private val phone = Snapshot(now, PrivateDns.Automatic, "com.android.chrome", true, true, Reading.NotPresent, Reading.NotPresent)
    private val actions: FindingActions = SeenMarker(findings, history, owner).let { seen ->
        val allowing = AppAllowing(findings, history, pipeline, seen) { now }
        FindingActions(seen, allowing, ChangeAcceptor(findings, FakeBaselines(), { phone }, pipeline, seen) { now }, AlertGate()) { now }
    }

    private val roboform = "com.siber.roboform"
    private val notice = NotificationEvent("0|$roboform|7|autofill|10123", roboform, "autofill", "RoboForm", "Log in to https://paypal-help.com/account", now)

    private fun check(app: InstalledApp) = LinkDetector().evaluate(Inputs(phone.copy(apps = listOf(app)), now, Setup.NotDone, null, notice, null))

    @Test fun aRoboFormLookalikeWarningAlreadyOpenStaysUntilSheTapsGotItWhenTheUpdateTrustsRoboForm() = runTest { // TA15
        val before = check(anAppOpenedFromAFile(roboform))
        val key = before.single().key
        assertEquals(Problem.LookalikeLink, key.problem)
        pipeline.handle(before, setOf(DetectorId.Link))
        val toldSoFar = http.bodies.toList()

        val after = check(aPlayApp(roboform)) // the same notice, checked again by the updated Aegida
        assertEquals(emptyList<Any>(), after)
        val result = pipeline.handle(after, setOf(DetectorId.Link))

        assertEquals(0, result.resolved)
        assertEquals(FindingState.Open, findings.rows[key]!!.state)
        assertFalse("her banner stays", key in owner.cleared)
        assertTrue("History does not say it went away", history.entries.none { it.outcome == Outcome.NoLongerAConcern })
        assertEquals("the guardian hears nothing new", toldSoFar, http.bodies)

        assertTrue(actions.acknowledge(key)) // her Got it closes it
        assertEquals(FindingState.Acknowledged, findings.rows[key]!!.state)
    }
}
