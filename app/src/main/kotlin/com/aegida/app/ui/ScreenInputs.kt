package com.aegida.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** The moment a screen is drawn for: what "today" is, in which time zone and language. */
data class ShownAt(val now: Instant, val zone: ZoneId, val locale: Locale)

/** The one place a screen reads the language: from the configuration, so a language change redraws it. */
@Composable
fun shownAt(now: Instant): ShownAt = ShownAt(now, ZoneId.systemDefault(), LocalConfiguration.current.locales[0])

/** The four ways out of the noisy-app page. */
data class NoisyAppActions(val onTurnOff: () -> Unit, val onRemove: () -> Unit, val onFine: () -> Unit, val onGotIt: () -> Unit)
