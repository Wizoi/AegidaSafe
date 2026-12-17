package com.aegida.core.model

import com.aegida.core.oem.Reading
import java.time.Instant

/**
 * An immutable reading of the phone at one moment. Baseline and current are both made by the same
 * Snapshotter so there is no second reading path. Fields are added as detectors need them.
 */
data class Snapshot(
    val takenAt: Instant,
    val privateDns: PrivateDns,
    /** Package holding the default-browser role, or null if none. */
    val browser: String?,
    /** Aegida's notification listener is enabled (the owner granted notification access). */
    val listenerEnabled: Boolean,
    /** Aegida may post notifications (POST_NOTIFICATIONS granted and not blocked). */
    val canPostNotifications: Boolean,
    val installBlocker: Reading<Boolean>,
    val neverSleeping: Reading<Boolean>,
    /** Package holding the default text-message role, or null. */
    val smsApp: String? = null,
    /** Package holding the default phone-call role, or null. */
    val dialerApp: String? = null,
    /** Packages with notification access switched on, other than Aegida itself. */
    val notificationListeners: Set<String> = emptySet(),
    /** Packages with an accessibility service switched on (an app that can see and press things on the screen). */
    val accessibilityApps: Set<String> = emptySet(),
    /** Packages that are active device administrators. */
    val deviceAdmins: Set<String> = emptySet(),
    /** Package answering assist requests (the default digital assistant), or null. */
    val assistant: String? = null,
    /** Every app Aegida may see. Empty when it could not list them. */
    val apps: List<InstalledApp> = emptyList(),
    /** The phone maker's own app stores that are present on this phone as system apps (never guessed). Empty on a Pixel. */
    val makerStores: Set<String> = emptySet(),
    /**
     * The system has Aegida's notification listener bound in this process now (ListenerBinding, finding #134). The default is for
     * test fixtures only; AndroidSnapshotter always reads it.
     */
    val listenerBound: Boolean = true,
    /** When Aegida was installed or last updated (PackageInfo.lastUpdateTime), or null if not read. */
    val aegidaUpdatedAt: Instant? = null,
    /** Whether she is on a call, and the last call's times when Aegida saw them (sign-in requests, SI1-SI17). */
    val call: CallState = CallState.None,
    /** The country of her SIM card and of the network the phone is on now, two lower-case letters, or null when unreadable (SI5-SI8, SI31). */
    val simCountry: String? = null,
    val networkCountry: String? = null,
) {
    /** The app with [packageName] as Aegida read it, or null when it is not in the list. */
    fun app(packageName: String): InstalledApp? = apps.firstOrNull { it.packageName == packageName }

    /** [InstalledApp.facts] of the app with [packageName], or nothing when it is not in the list (#164). */
    fun factsOf(packageName: String): Map<String, String> = app(packageName)?.facts(makerStores).orEmpty()
}

/** The Private DNS ("website filter") setting as read from the phone. */
sealed interface PrivateDns {
    /** "Automatic": the key is absent on a phone where it was never set (findings #14), or "opportunistic". */
    data object Automatic : PrivateDns
    data object Off : PrivateDns
    data class Hostname(val host: String) : PrivateDns

    companion object {
        /** From Settings.Global private_dns_mode / private_dns_specifier; null means the key is absent. */
        fun fromSettings(mode: String?, specifier: String?): PrivateDns = when (mode) {
            null, "opportunistic" -> Automatic
            "off" -> Off
            "hostname" -> specifier?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let(::Hostname) ?: Automatic
            else -> Automatic
        }
    }
}

/** What the owner told Aegida about Samsung Auto Blocker. Never a reading: Aegida cannot read it (findings #10). */
enum class AutoBlockerAnswer { NotAsked, UserSaidOn, NotNow }

/** What the owner chose in setup. Detectors compare the phone against this, never against a guess. */
data class Setup(
    /** The website filter host she set up, or null if that step is not done yet. */
    val websiteFilterHost: String?,
    /** Sites whose notifications she already had when Aegida took its baseline. */
    val allowedSites: Set<String>,
    /** Id of her safety picture (SafetyPicture.id), or null before she picks one. */
    val pictureId: String? = null,
    val autoBlocker: AutoBlockerAnswer = AutoBlockerAnswer.NotAsked,
    /** How many first-run steps she has finished; the next one to show is [SetupStep.entries] at this index. */
    val stepsDone: Int = 0,
) {
    val done: Boolean get() = stepsDone >= SetupStep.entries.size

    companion object {
        val NotDone = Setup(websiteFilterHost = null, allowedSites = emptySet())
    }
}

/** A notification another app posted, as the listener saw it. Text stays on the phone. */
data class NotificationEvent(
    val key: String,
    val packageName: String,
    val channelId: String?,
    val title: String,
    val text: String,
    val postedAt: Instant,
    /** What the sending app called it ("promo", "msg", ...), or null. */
    val category: String? = null,
    /** The notification channel's own name and description, as the sending app wrote them, or null. */
    val channelName: String? = null,
    val channelDescription: String? = null,
    /** What the phone does with it: 4 or more is a pop-up on the screen. 0 when not read. */
    val importance: Int = 0,
    /** A steady notice (a music player, a download) or a chat. */
    val ongoing: Boolean = false,
    val conversation: Boolean = false,
    /** The phone's own learning says the owner tends to dismiss this app's notices. */
    val sentimentNegative: Boolean = false,
    /** A summary of a group of notices (the app's own or the phone's), not a notice of its own. */
    val groupSummary: Boolean = false,
    /** The notice's own time (`Notification.when`); with [key] it tells a new notice from the same one coming back. 0 when not read. */
    val whenMillis: Long = 0,
)
