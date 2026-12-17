package com.aegida.core.model

/**
 * Apps whose notices name the owner's own saved sites, so a look-alike guess about their links is noise (Kevin, Dec 17: RoboForm,
 * a password manager, on Mom's phone; scenario rows TA1-TA9). LinkDetector lets a trusted app's plainly written look-alike pass;
 * a link on the scam list, and a name in another alphabet or with swapped letters, are still warned about.
 *
 * Trusted only when the phone says the Play Store installed it and asked for the install ([InstalledApp.fromStoreIn]), so a copy
 * opened from a file or brought by another store under the same package name is not. Old Android that records no asking app
 * (before 11) fails closed: warnings as for any app.
 */
object TrustedLinkApps {
    val PACKAGES: Set<String> = setOf(
        "com.siber.roboform", // RoboForm Password Manager (Siber Systems), play.google.com/store/apps/details?id=com.siber.roboform
    )

    fun trusts(app: InstalledApp?): Boolean =
        app != null && app.packageName in PACKAGES && app.fromStoreIn(setOf(InstalledApp.PLAY_STORE))
}
