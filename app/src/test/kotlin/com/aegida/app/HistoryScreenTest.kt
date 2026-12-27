package com.aegida.app

import com.aegida.app.ui.HistoryScreen
import com.aegida.core.alert.HistoryRow
import com.aegida.core.text.Texts
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import java.time.Duration

/** History, in light and dark at 100% and 200% font. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class HistoryScreenTest(dark: Boolean, fontScale: Float) : ScreenTestBase(dark, fontScale) {

    @Test fun historyListsEventsUnderADayHeadingAndSaysHowLongItIsKept() {
        val rows = listOf(
            HistoryRow(now.minus(Duration.ofMinutes(10)), "A website sent fake warnings", "You were warned.", handled = true,
                facts = "The website was news.example."),
            HistoryRow(now.minus(Duration.ofDays(1)), "Website protection was off", "You were warned. Fixed.", handled = true),
        )
        show { HistoryScreen(rows, picture, now, zone, locale) }
        reachable(Texts.History.TODAY)
        reachable("A website sent fake warnings")
        reachable("The website was news.example.") // what it was (Kevin, Oct 10)
        reachable(Texts.History.YESTERDAY)
        reachable(Texts.History.KEPT)
    }

    /** HC4 (findings #129): the question taken over by the spying-app warning reads "See the newer warning.", next to that warning. */
    @Test fun aQuestionTakenOverByANewerWarningSaysSoInPlainWords() {
        val at = now.minus(Duration.ofMinutes(5))
        val helper = com.aegida.core.alert.HistoryDetail.of(
            com.aegida.core.text.Problem.NewAppOutsidePlay, mapOf(com.aegida.core.model.Evidence.APP_LABEL to "Helper"),
        )
        val entries = listOf(
            com.aegida.core.alert.HistoryEntry(at.minus(Duration.ofDays(1)), com.aegida.core.text.Problem.NewAppOutsidePlay,
                com.aegida.core.alert.Outcome.OwnerWarned, helper),
            com.aegida.core.alert.HistoryEntry(at, com.aegida.core.text.Problem.StalkerwareApp, com.aegida.core.alert.Outcome.OwnerWarned),
            com.aegida.core.alert.HistoryEntry(at, com.aegida.core.text.Problem.NewAppOutsidePlay,
                com.aegida.core.alert.Outcome.SeeNewerWarning, helper),
        )
        show { HistoryScreen(com.aegida.core.alert.HistoryRows.of(entries), picture, now, zone, locale) }
        reachable(com.aegida.core.alert.Outcome.SeeNewerWarning.forMom)
        reachable(com.aegida.core.text.Problem.StalkerwareApp.whatHappened)
    }

    /**
     * HL1, HL2, HL5 (findings #211): on Mom's phone at her large font the words of a line sat in a narrow column beside the time. The
     * time sits on its own line under the title (also on a line with no "what it was"), so the words, even a long unbroken address, have
     * the card's whole width.
     */
    @Test @org.robolectric.annotation.Config(qualifiers = "w411dp-h914dp-420dpi")
    fun theTimeSitsUnderTheTitleSoTheWordsHaveTheCardsWholeWidth() {
        val words = "RoboForm: \u201c(link) Spend less. Smile more.\u201d It says: \u201c(link)\u201d. The link went to " +
            "www.amazon.com. A long one: am*****.com/very-long-unbroken-address-that-has-no-spaces-in-it-at-all."
        val linkAt = now.minus(Duration.ofMinutes(10))
        val plainAt = now.minus(Duration.ofMinutes(20))
        val rows = listOf(
            HistoryRow(linkAt, "A message had a scam link", "You were warned. Your guardian was told.", handled = false, facts = words),
            HistoryRow(plainAt, "Website protection was off", "You were warned. Fixed.", handled = true),
        )
        show { HistoryScreen(rows, picture, now, zone, locale) }
        reachable(words)
        // Robolectric measures text with stand-in glyph widths, so words never wrap here and their width says nothing (HomeScreenTest,
        // #171); the width at 200% is checked on the emulator. What made the narrow column is checked: nothing sits beside the words.
        val slack = with(compose.density) { 2.dp.toPx() }
        val wordsBox = bounds(words)
        listOf("A message had a scam link" to linkAt, "Website protection was off" to plainAt).forEach { (title, at) ->
            val titleBox = bounds(title)
            val timeBox = bounds(com.aegida.app.ui.TimeText.time(at, zone, locale))
            org.junit.Assert.assertTrue("$title: the time is under the title", timeBox.top >= titleBox.bottom)
            org.junit.Assert.assertEquals("$title: the time lines up with the title", titleBox.left, timeBox.left, slack)
        }
        val linkTime = bounds(com.aegida.app.ui.TimeText.time(linkAt, zone, locale))
        org.junit.Assert.assertTrue("the time is above the words, not beside them", linkTime.bottom <= wordsBox.top)
    }

    /**
     * SH1, SH8, SH9, SH15, SH17 (findings #214, Kevin, Dec 26): each line has a Share button, told apart by its title, that opens the phone's
     * Share list with the line's words, the address written so no app can make it a link; her own screen still shows the whole address.
     */
    @Test fun shareOpensThePhonesShareListWithTheLineAndAnAddressThatCannotBeTapped() {
        val title = "A message had a scam link"
        val row = HistoryRow(now.minus(Duration.ofMinutes(10)), title, "You were warned.", handled = false, facts = "The link went to www.amazon.com.")
        show { HistoryScreen(listOf(row), picture, now, zone, locale) }
        reachable("The link went to www.amazon.com.")
        compose.onNodeWithContentDescription(com.aegida.core.text.ShareText.BUTTON_FOR.format(title)).scrollIfInsideScroller().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).performClick()
        val started = org.robolectric.Shadows.shadowOf(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>())
            .nextStartedActivity
        org.junit.Assert.assertEquals(android.content.Intent.ACTION_CHOOSER, started.action)
        @Suppress("DEPRECATION")
        val send = started.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        val text = send.getStringExtra(android.content.Intent.EXTRA_TEXT)!!
        org.junit.Assert.assertTrue(text, text.startsWith(com.aegida.core.text.ShareText.FROM.substringBefore("%s")))
        org.junit.Assert.assertTrue(text, "The link went to www[.]amazon[.]com." in text && "You were warned." in text)
    }

    private fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test fun emptyHistorySaysNothingHasHappened() {
        show { HistoryScreen(emptyList(), picture, now, zone, locale) }
        reachable(Texts.History.EMPTY)
    }
}
