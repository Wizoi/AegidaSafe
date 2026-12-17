package com.aegida.core.model

/**
 * Apps whose notices name the owner's own saved sites, so a look-alike guess about their links is noise (Kevin, Dec 17: RoboForm,
 * a password manager, on Mom's phone, then the other well-known ones; scenario rows TA1-TA17). LinkDetector lets a trusted app's
 * plainly written look-alike pass; a link on the scam list, and a name in another alphabet or with swapped letters, still warn.
 *
 * Trusted only when the phone says the Play Store installed it and asked for the install ([InstalledApp.fromStoreIn]), so a copy
 * opened from a file or brought by another store under the same package name is not. Old Android that records no asking app
 * (before 11) fails closed: warnings as for any app.
 */
object TrustedLinkApps {
    val PACKAGES: Set<String> = setOf(
        // Well-known password managers, added whether or not Mom uses them (Kevin, Dec 17). Ids from each app's Play listing.
        "com.siber.roboform", // RoboForm (Siber Systems), the field report
        "com.x8bit.bitwarden", // Bitwarden
        "com.onepassword.android", // 1Password
        "com.lastpass.lpandroid", // LastPass
        "com.dashlane", // Dashlane
        "com.callpod.android_apps.keeper", // Keeper
        "proton.android.pass", // Proton Pass (the F-Droid build, proton.android.pass.fdroid, is not from Play and is not listed)
    )

    fun trusts(app: InstalledApp?): Boolean =
        app != null && app.packageName in PACKAGES && app.fromStoreIn(setOf(InstalledApp.PLAY_STORE))
}
