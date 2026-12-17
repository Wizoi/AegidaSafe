package com.aegida.detectors

import com.aegida.core.feed.ThreatFeed
import com.aegida.core.model.InstalledApp
import com.aegida.core.model.NotificationEvent
import com.aegida.core.text.Problem
import com.aegida.detectors.Fixtures.inputs
import com.aegida.detectors.Fixtures.now
import com.aegida.detectors.Fixtures.snapshot
import com.aegida.testkit.aGalaxyStoreApp
import com.aegida.testkit.aPlayApp
import com.aegida.testkit.anApp
import com.aegida.testkit.anAppOpenedFromAFile
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The trusted-app rows TA1-TA9 of docs/scenarios/scam-texts.md (Kevin, Dec 17): RoboForm, a password manager, names the sites she
 * saved, so its plainly written look-alikes are not warned about. The scam list still warns, and only RoboForm as Play installed it
 * is trusted.
 */
class LinkDetectorTrustedAppsTest {
    private val detector = LinkDetector()
    private val roboform = "com.siber.roboform"

    private fun notice(pkg: String, text: String) =
        NotificationEvent("0|$pkg|7|autofill|10123", pkg, "autofill", "RoboForm", text, now)

    private fun problems(
        text: String,
        app: InstalledApp?,
        pkg: String = roboform,
        feed: ThreatFeed? = Fixtures.feed(),
    ): List<Pair<Problem, String>> {
        val phone = snapshot().copy(apps = listOfNotNull(app))
        return detector.evaluate(inputs(snapshot = phone, feed = feed, event = notice(pkg, text))).map { it.key.problem to it.key.subject }
    }

    @Test fun aSavedLoginShownByRoboFormFromPlayIsNotALookalike() { // TA1, the field report
        assertEquals(emptyList<Any>(), problems("Log in to https://paypal-help.com/account", aPlayApp(roboform)))
    }

    @Test fun aScamListLinkShownByRoboFormIsStillAScamLink() { // TA2, must never: a plain brand name that is on the scam list
        val feed = Fixtures.feed(hosts = listOf("paypal-help.com"))
        assertEquals(listOf(Problem.ScamLink to "paypal-help.com"), problems("Log in to https://paypal-help.com/account", aPlayApp(roboform), feed = feed))
        assertEquals(listOf(Problem.ScamLink to "evil.example"), problems("Log in to https://evil.example/login", aPlayApp(roboform)))
    }

    @Test fun withNoScamListYetRoboFormsSavedLoginIsStillQuiet() { // TA10: the list never came down; nothing new is warned or hidden
        assertEquals(emptyList<Any>(), problems("Log in to https://paypal-help.com/account", aPlayApp(roboform), feed = null))
    }

    @Test fun roboFormOpenedFromAFileOrAnotherStoreIsNotTrusted() { // TA3
        val lookalike = listOf(Problem.LookalikeLink to "paypal-help.com")
        assertEquals(lookalike, problems("Log in to https://paypal-help.com/account", anAppOpenedFromAFile(roboform)))
        assertEquals(lookalike, problems("Log in to https://paypal-help.com/account", aGalaxyStoreApp(roboform)))
    }

    @Test fun roboFormThatPlayDidNotAskForIsNotTrusted() { // TA4: the installer is written as Play, another app asked for it
        val app = anApp(roboform, installer = InstalledApp.PLAY_STORE, initiating = "com.example.sideloader")
        assertEquals(listOf(Problem.LookalikeLink to "paypal-help.com"), problems("Log in to https://paypal-help.com/account", app))
    }

    @Test fun anotherAppNamedRoboFormIsNotTrusted() { // TA5: the name under the icon is not who it is
        val fake = anApp("com.example.roboform").copy(label = "RoboForm")
        assertEquals(
            listOf(Problem.LookalikeLink to "paypal-help.com"),
            problems("Log in to https://paypal-help.com/account", fake, pkg = "com.example.roboform"),
        )
    }

    @Test fun roboFormMissingFromTheAppListIsNotTrusted() { // TA6
        assertEquals(listOf(Problem.LookalikeLink to "paypal-help.com"), problems("Log in to https://paypal-help.com/account", null))
    }

    @Test fun roboFormOnOldAndroidThatRecordsNoAskingAppIsNotTrusted() { // TA7: fails closed
        val app = anApp(roboform, installer = InstalledApp.PLAY_STORE, initiating = null)
        assertEquals(listOf(Problem.LookalikeLink to "paypal-help.com"), problems("Log in to https://paypal-help.com/account", app))
    }

    @Test fun swappedLettersOrAnotherAlphabetFromRoboFormStillWarn() { // TA8, must never (the findings #156 rule)
        assertEquals(listOf(Problem.LookalikeLink to "paypa1-help.com"), problems("Log in to https://paypa1-help.com/account", aPlayApp(roboform)))
        assertEquals(1, problems("Log in to https://аррӏе.com/id", aPlayApp(roboform)).count { it.first == Problem.LookalikeLink })
    }

    @Test fun theSameLinkInAnotherAppIsStillWarned() { // TA9: nothing changes for messages
        val messages = "com.google.android.apps.messaging"
        assertEquals(
            listOf(Problem.LookalikeLink to "paypal-help.com"),
            problems("Your account https://paypal-help.com/account", aPlayApp(messages), pkg = messages),
        )
    }

    @Test fun theOtherWellKnownPasswordManagersFromPlayAreTrustedToo() { // TA17
        val managers = listOf(
            "com.x8bit.bitwarden", "com.onepassword.android", "com.lastpass.lpandroid", "com.dashlane",
            "com.callpod.android_apps.keeper", "proton.android.pass",
        )
        for (pkg in managers) {
            assertEquals(pkg, emptyList<Any>(), problems("Log in to https://paypal-help.com/account", aPlayApp(pkg), pkg = pkg))
            assertEquals(pkg, listOf(Problem.ScamLink to "evil.example"), problems("Log in to https://evil.example/login", aPlayApp(pkg), pkg = pkg))
        }
    }
}
