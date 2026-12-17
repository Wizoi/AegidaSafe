package com.aegida.core.notice

import com.aegida.core.model.Aegida
import com.aegida.core.model.NotificationEvent
import com.aegida.core.model.Snapshot
import com.aegida.core.model.WebsiteSites
import java.util.Locale

/**
 * Tells a request to approve a sign-in (a "push" from T-Life, Google, a bank) from every other notice, and finds a country it names.
 * The rule and its examples: docs/scenarios/sign-in-requests.md. Pure rules, in one place, so they can change from real captures (SI25).
 */
object SignInRequests {
    /** Signing in or logging in, as the prompts write it. "signed in" (a report, not a request) is not. */
    private val SIGN_IN = Regex("""\b(sign(ing)?[\s-]?in|signin|sign[\s-]?on|log(ging)?[\s-]?in|login)\b""", RegexOption.IGNORE_CASE)

    /** An ask: a question to her, an approve button's word, or a number to tap. "approved" (a payment) is not. */
    private val ASK = Regex(
        """\bis (this|it) you\b|\bare you (trying to )?(sign|log)|\bdid you (just )?(try (to )?)?(sign|log)|\bapprove\b|""" +
            """\b(confirm|verify) (it['’]?s|it is|that it['’]?s) you\b|\btrying to (sign|log)|""" +
            """\b(sign[\s-]?in|log[\s-]?in|login) request\b|\bverification request\b|\btap \d{1,3}\b|\bselect the number\b""",
        RegexOption.IGNORE_CASE,
    )

    /** Whether [event] is a sign-in request Aegida looks at: not from her text or phone app, Aegida, a website, or a chat (SI11, SI32). */
    fun isRequest(event: NotificationEvent, phone: Snapshot): Boolean {
        val excluded = event.packageName == Aegida.PACKAGE || event.packageName == phone.smsApp || event.packageName == phone.dialerApp ||
            event.conversation || WebsiteSites.siteOf(event.channelId) != null
        val words = event.title + "\n" + event.text
        return !excluded && SIGN_IN.containsMatchIn(words) && ASK.containsMatchIn(words)
    }

    /**
     * The two-letter code of a country [words] name that is neither [simCountry] nor [networkCountry], or null. Null when [simCountry]
     * is unknown: never guessed (SI7). A name that is also a US state or a first name, or a US town's ("Panama City", "Lebanon, PA",
     * "New Mexico"), is not a country here (SI8).
     */
    fun foreignCountry(words: String, simCountry: String?, networkCountry: String?): String? {
        val home = simCountry?.lowercase()?.takeIf { it.length == 2 } ?: return null
        val here = networkCountry?.lowercase()
        return COUNTRIES.firstNotNullOfOrNull { (name, code) ->
            code.takeIf { it != home && it != here && named(words, name) }
        }
    }

    private fun named(words: String, name: String): Boolean = Regex("""\b${Regex.escape(name)}\b""", RegexOption.IGNORE_CASE).findAll(words).any { m ->
        val before = words.substring(0, m.range.first)
        val after = words.substring(m.range.last + 1)
        !NEW_BEFORE.containsMatchIn(before) && !US_TOWN_AFTER.containsMatchIn(after)
    }

    /** The two-letter codes of the US states and DC: "Lebanon, PA" is a town; "Moscow, Russia, RU" is not. */
    private val US_STATES = (
        "AL AK AZ AR CA CO CT DE DC FL GA HI ID IL IN IA KS KY LA ME MD MA MI MN MS MO MT NE NV NH NJ NM NY NC ND OH OK OR PA RI SC SD " +
            "TN TX UT VT VA WA WV WI WY"
        ).split(' ')
    private val NEW_BEFORE = Regex("""\bnew\s+$""", RegexOption.IGNORE_CASE)
    private val US_TOWN_AFTER by lazy { Regex("""^(\s+(?i:city)\b|,\s*(${US_STATES.joinToString("|")})\b)""") }

    /** Also US states or common first names: never read as a country (SI8). */
    private val NOT_COUNTRIES = setOf("georgia", "jordan", "chad")

    /** Short forms the prompts use, beside the English names. */
    private val ALIASES = mapOf("usa" to "us", "uk" to "gb", "russian federation" to "ru", "turkey" to "tr", "south korea" to "kr")

    /** Every English country name with its code, longest first so "South Sudan" is read before "Sudan". */
    private val COUNTRIES: List<Pair<String, String>> by lazy {
        val names = Locale.getISOCountries().associate { code ->
            Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH).substringBefore(" (").trim().lowercase() to code.lowercase()
        } + ALIASES
        names.filterKeys { it.isNotEmpty() && it !in NOT_COUNTRIES }.toList().sortedByDescending { it.first.length }
    }
}
