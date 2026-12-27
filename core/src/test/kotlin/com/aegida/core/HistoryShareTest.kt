package com.aegida.core

import com.aegida.core.alert.HistoryDetail
import com.aegida.core.alert.HistoryRow
import com.aegida.core.alert.HistoryShare
import com.aegida.core.model.Evidence
import com.aegida.core.text.Problem
import com.aegida.core.url.LinkText
import com.aegida.core.url.Links
import com.aegida.core.url.TopLevelDomains
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The words the Share button on a History line sends (findings #214, Kevin, Dec 26): whole site names that no app can turn into a link. */
class HistoryShareTest {
    private val at = Instant.now()

    private fun linkRow(evidence: Map<String, String>, problem: Problem = Problem.ScamLink) = HistoryRow(
        at, problem.whatHappened, "You were warned. Your guardian was told.", handled = false,
        facts = HistoryDetail.display(HistoryDetail.of(problem, evidence)),
    )

    /** Every address the link finder still reads in [text], as the detector filters them (a scheme or a real ending). */
    private fun addressesIn(text: String) = Links.findThorough(LinkText.prepare(text))
        .filter { it.raw.contains("://") || TopLevelDomains.isDomain(it.host.substringAfterLast('.')) }

    /** SH1: the RoboForm notice of Dec 26 that named Amazon's page, as Mom's History kept it. */
    @Test fun theRoboFormAmazonLineSharesWhoWhenWhatAndTheWholeSiteNameNotAsALink() {
        val row = linkRow(
            mapOf(
                Evidence.APP_LABEL to "RoboForm", Evidence.MESSAGE_TITLE to "Amazon.com. Spend less. Smile more.",
                Evidence.MESSAGE_TEXT to "www.amazon.com", Evidence.HOST to "www.amazon.com",
            ),
        )
        assertEquals(
            "What Aegida on my phone shows, Dec 26, 2026, 10:42 AM:\n" +
                "A message had a scam link\n" +
                "It came from the “RoboForm” app. From: “(link) Spend less. Smile more.” It says: “(link)”. " +
                "The link went to www[.]amazon[.]com.\n" +
                "You were warned. Your guardian was told.",
            HistoryShare.of(row, "Dec 26, 2026, 10:42 AM"),
        )
    }

    /** SH2 (must-never): whatever shape an address takes on the line, nothing in the shared words reads as one. */
    @Test fun noAddressOnTheLineCanBeTappedWhereverItIsSent() {
        val hostile = listOf(
            "The link went to p\u0430ypal.com.", // Cyrillic а
            "The link went to paypal\u3002com.", // ideographic full stop
            "The link went to pay\u200Bpal.com.", // zero-width space
            "The app is called: “chase.com”.", // a label shaped like an address
            "Go to 192.168.0.1 now", "Write to help@paypal.com", "Open http://3232235777 and https://evil.example/x",
            "The website: xn--pypal-4ve.com.", "See www.amazon.com/ap/signin?x=1 and amazon.co.uk",
            "The link went to paypal.\u0307com.", "The link went to paypal.\u2122com.", "The link went to a_.com.", // a mark, a symbol
            "The link went to am*****.com.", // a line written before #164, already masked (SH18)
        )
        hostile.forEach { words ->
            val shared = HistoryShare.of(HistoryRow(at, "A message had a scam link", "You were warned.", false, words), "Dec 26, 2026, 10:42 AM")
            assertEquals(words, emptyList<Any>(), addressesIn(shared))
            assertTrue(words, "://" !in shared)
        }
    }

    /**
     * SH2: Android's own link finder reads almost any letter, mark or symbol as part of an address, more than Aegida's does, so a dot before a
     * combining mark, a symbol or an underscore is written [.] too; only a space, the end or punctuation after it leaves a full stop.
     */
    @Test fun aDotBeforeAMarkASymbolOrAnUnderscoreIsBrokenToo() {
        mapOf(
            "paypal.\u0307com" to "paypal[.]\u0307com", "paypal.\u2122com" to "paypal[.]\u2122com", "pay._pal" to "pay[.]_pal",
            "order.” Fixed." to "order.” Fixed.", "Hi... ok" to "Hi... ok",
        ).forEach { (words, expected) ->
            assertEquals(words, expected, HistoryShare.of(HistoryRow(at, "T", "D", false, words), "today").lines()[2])
        }
    }

    /** SH2: a right-to-left app name keeps the isolates around it, so it cannot turn the sentence round. */
    @Test fun aRightToLeftNameKeepsItsIsolates() {
        val row = linkRow(mapOf(Evidence.APP_LABEL to "\u05D1\u05E0\u05E7 \u05DC\u05D0\u05D5\u05DE\u05D9", Evidence.HOST to "evil.example"))
        val shared = HistoryShare.of(row, "today")
        assertTrue(shared, "\u2068\u05D1\u05E0\u05E7 \u05DC\u05D0\u05D5\u05DE\u05D9\u2069" in shared)
        assertTrue(shared, "evil[.]example." in shared)
    }

    /** SH10: exactly what History shows: the app's hidden matching key (a package name) never goes out. */
    @Test fun theHiddenAppKeyNeverGoesOut() {
        val detail = HistoryDetail.of(Problem.NewAppOutsidePlay, mapOf(Evidence.APP_LABEL to "Helper", Evidence.PACKAGE to "com.spy.helper"))
        val row = com.aegida.core.alert.HistoryRows.of(
            listOf(com.aegida.core.alert.HistoryEntry(at, Problem.NewAppOutsidePlay, com.aegida.core.alert.Outcome.OwnerWarned, detail)),
        ).single()
        val shared = HistoryShare.of(row, "today")
        assertTrue(shared, "spy" !in shared && "Helper" in shared)
    }

    /** SH16: what Aegida did goes out word for word, every outcome. */
    @Test fun everyOutcomeLineGoesOutUnchanged() {
        com.aegida.core.alert.Outcome.entries.forEach { outcome ->
            val shared = HistoryShare.of(HistoryRow(at, "Title", outcome.forMom, false), "today")
            assertEquals(outcome.name, outcome.forMom, shared.lines().last())
        }
    }

    /** SH3, SH11: "(link)" stays, and a full stop at the end of a word is still a full stop. */
    @Test fun ordinaryWordsAndTheTakenOutLinksStayAsTheyAre() {
        val words = "It says: “Your order (link) is held. Please call.” Fixed."
        val shared = HistoryShare.of(HistoryRow(at, "A message had a scam link", "You were warned.", false, words), "today")
        assertTrue(shared, words in shared)
    }

    /** SH4: a line with nothing more to say shares who, when, the title and what was done. */
    @Test fun aLineWithNoDetailSharesTheTitleAndWhatWasDone() {
        val row = HistoryRow(at, Problem.WebsiteFilterOff.whatHappened, "You were warned. Fixed.", handled = true)
        assertEquals(
            com.aegida.core.text.ShareText.FROM.format("Dec 26, 2026, 9:00 AM") + "\n" + Problem.WebsiteFilterOff.whatHappened + "\nYou were warned. Fixed.",
            HistoryShare.of(row, "Dec 26, 2026, 9:00 AM"),
        )
    }
}
