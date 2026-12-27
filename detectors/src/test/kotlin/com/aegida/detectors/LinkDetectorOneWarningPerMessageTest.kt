package com.aegida.detectors

import com.aegida.core.model.DetectorId
import com.aegida.core.model.Evidence
import com.aegida.core.model.Finding
import com.aegida.core.model.FindingKey
import com.aegida.core.model.NotificationEvent
import com.aegida.core.text.Problem
import com.aegida.detectors.Fixtures.inputs
import com.aegida.detectors.Fixtures.now
import com.aegida.detectors.Fixtures.snapshot
import com.aegida.testkit.aPlayApp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * One message is one warning (findings #213, Kevin, Dec 27): a notice with several bad links gives one warning, and so one guardian
 * note, about its worst link not already warned about: a scam-list link before a look-alike, then the first found. Rows OM1-OM16.
 */
class LinkDetectorOneWarningPerMessageTest {
    private val detector = LinkDetector()

    /** An open warning about [host], raised by the notice [key] when it said [text], as the detector wrote it. */
    private fun openWarning(host: String, text: String, key: String = KEY, problem: Problem = Problem.ScamLink) = Finding(
        FindingKey(DetectorId.Link, problem, host),
        mapOf(Evidence.NOTIFICATION_KEY to key, Evidence.HOST to host, Evidence.MESSAGE_TITLE to "Chase", Evidence.MESSAGE_TEXT to text),
        now, now,
    )

    private companion object {
        const val KEY = "0|com.google.android.apps.messaging|7|msg|10123"
    }

    private fun warnings(
        title: String,
        text: String,
        pkg: String = "com.google.android.apps.messaging",
        allowed: Set<String> = emptySet(),
        open: List<Finding> = emptyList(),
    ) =
        detector.evaluate(
            inputs(
                snapshot = snapshot().copy(apps = listOf(aPlayApp("com.siber.roboform"))),
                event = NotificationEvent(KEY, pkg, "msg", title, text, now),
            ).copy(allowedSites = allowed, openLinkWarnings = open),
        ).map { it.key.problem to it.key.subject }

    @Test fun aScamListLinkAndALookalikeInOneMessageGiveOneWarningAboutTheScamListLink() { // OM1
        assertEquals(listOf(Problem.ScamLink to "evil.example"), warnings("Chase", "Go to paypa1-help.com or evil.example/claim now"))
    }

    @Test fun theSameLookalikeWithAndWithoutWwwGivesOneWarning() { // OM2, the emulator notice of Dec 26
        assertEquals(
            listOf(Problem.LookalikeLink to "paypa1.com"),
            warnings("Amazon.com. Spend less. Smile more.", "sign in at paypa1.com today. The link went to www.paypa1.com"),
        )
    }

    @Test fun twoScamListLinksGiveOneWarningAboutTheFirst() { // OM3: the title comes before the text
        val feed = Fixtures.feed(hosts = listOf("evil.example", "worse.example"))
        val event = NotificationEvent("0|m|7|msg|1", "com.google.android.apps.messaging", "msg", "See worse.example", "or evil.example", now)
        val found = detector.evaluate(inputs(feed = feed, event = event)).map { it.key.problem to it.key.subject }
        assertEquals(listOf(Problem.ScamLink to "worse.example"), found)
    }

    @Test fun aBanksOwnLinkNextToAScamLinkIsNeverNamed() { // OM4, must never: a bank is never flagged
        assertEquals(listOf(Problem.ScamLink to "evil.example"), warnings("Chase", "Your statement: https://www.chase.com/statements or evil.example/verify"))
    }

    @Test fun roboFormsSavedSiteIsSkippedAndItsScamListLinkIsTheOneWarning() { // OM5
        assertEquals(
            listOf(Problem.ScamLink to "evil.example"),
            warnings("RoboForm", "Log in to https://paypal-help.com/account or https://evil.example/login", pkg = "com.siber.roboform"),
        )
    }

    @Test fun aSiteSheSaidIsFineIsSkippedAndTheOtherLookalikeIsTheOneWarning() { // OM6 and OM9: she spoke about one site
        assertEquals(
            listOf(Problem.LookalikeLink to "amaz0n-help.com"),
            warnings("Deals", "paypa1-help.com and amaz0n-help.com", allowed = setOf("paypa1-help.com")),
        )
    }

    /**
     * OM13 (review): a chat posts the whole conversation as one notice. Its first text warned about evil.example and she has not seen it
     * yet; a later text adds a look-alike. The new link is the one new warning; the open one only comes back to be noted as seen again.
     */
    @Test fun aNewBadLinkLaterInTheSameChatStillWarns() {
        assertEquals(
            listOf(Problem.ScamLink to "evil.example", Problem.LookalikeLink to "paypa1-help.com"),
            warnings(
                "Chase", "Go to evil.example/claim\nSorry, use paypa1-help.com instead",
                open = listOf(openWarning("evil.example", "Go to evil.example/claim")),
            ),
        )
    }

    /** OM7: the same notice again while its warning is still open gives nothing new: its second link had its turn the first time. */
    @Test fun theSameNoticeAgainWhileItsWarningIsOpenGivesNothingNew() {
        val text = "Go to paypa1-help.com or evil.example/claim now"
        assertEquals(listOf(Problem.ScamLink to "evil.example"), warnings("Chase", text, open = listOf(openWarning("evil.example", text))))
    }

    /** OM14: a site already warned about by an earlier message does not use up this message's warning. */
    @Test fun aSiteAlreadyWarnedAboutLeavesTheWarningForTheNextWorst() {
        assertEquals(
            listOf(Problem.LookalikeLink to "paypa1-help.com", Problem.LookalikeLink to "amaz0n-help.com"),
            warnings(
                "Deals", "paypa1-help.com and amaz0n-help.com",
                open = listOf(openWarning("paypa1-help.com", "paypa1-help.com", key = "0|other|1|x|1", problem = Problem.LookalikeLink)),
            ),
        )
    }

    /** OM15: one site with two pages is one site. */
    @Test fun twoPagesOfOneSiteGiveOneWarning() {
        assertEquals(listOf(Problem.ScamLink to "evil.example"), warnings("Chase", "evil.example/claim and evil.example/verify"))
    }

    @Test fun aMessageWhoseOnlyLinksAreFineGivesNoWarning() { // OM12
        assertEquals(emptyList<Any>(), warnings("Chase", "Your statement: https://www.chase.com/statements and https://www.paypal.com"))
    }
}
