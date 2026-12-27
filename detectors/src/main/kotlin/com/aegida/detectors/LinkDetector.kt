package com.aegida.detectors

import com.aegida.core.model.Aegida
import com.aegida.core.model.DetectorId
import com.aegida.core.model.Evidence
import com.aegida.core.model.Finding
import com.aegida.core.model.FindingKey
import com.aegida.core.model.NotificationEvent
import com.aegida.core.model.TrustedLinkApps
import com.aegida.core.feed.ThreatFeed
import com.aegida.core.text.Problem
import com.aegida.core.url.Link
import com.aegida.core.url.LinkSign
import com.aegida.core.url.LinkSigns
import com.aegida.core.url.LinkText
import com.aegida.core.url.Links
import com.aegida.core.url.TopLevelDomains
import javax.inject.Inject

/**
 * Owns "is a link in a notification known-bad or a look-alike?". Reads the link text only; never fetches
 * it. A link with no sign and no feed entry makes no finding: that is "no known problems found", not
 * "safe". A shortener alone makes no finding either, since where it goes cannot be known.
 */
class LinkDetector @Inject constructor() : Detector {
    override val id = DetectorId.Link

    override fun evaluate(input: Inputs): List<Finding> {
        val event = input.event
        return if (event == null || isNotForLinks(event)) emptyList() else findingsIn(event, input)
    }

    /** Aegida's own notices, and a website's (PopupSpamDetector owns those), are not checked for links. */
    private fun isNotForLinks(event: NotificationEvent): Boolean =
        event.packageName == Aegida.PACKAGE || event.channelId?.startsWith(PopupSpamDetector.SITE_CHANNEL_PREFIX) == true

    private fun findingsIn(event: NotificationEvent, input: Inputs): List<Finding> {
        val links = linksIn(event.title, event.text)
        // A trusted app (RoboForm from Play) names her own saved sites (Kevin, Dec 17; rows TA1-TA17).
        val trusted = TrustedLinkApps.trusts(input.snapshot.app(event.packageName))
        val found = links.mapNotNull { link ->
            val problem = when {
                input.feed?.match(link) != null -> Problem.ScamLink
                // She said this very site is fine (findings #155): no look-alike warning. The scam list above still warns.
                link.host in input.allowedSites -> return@mapNotNull null
                // Only a name "This link is fine" could also cover: another alphabet or swapped letters still warn (findings #156).
                trusted && LinkSigns.namesBrandPlainly(link) -> return@mapNotNull null
                looksAlike(link, input.feed) -> Problem.LookalikeLink
                else -> return@mapNotNull null
            }
            Finding(
                FindingKey(id, problem, link.host),
                buildMap {
                    put(Evidence.NOTIFICATION_KEY, event.key)
                    put(Evidence.PACKAGE, event.packageName)
                    put(Evidence.HOST, link.host)
                    // What it was, for the owner's advice page: who, what it said (cut short) and when. Kept until she has seen the warning.
                    put(Evidence.MESSAGE_TITLE, cap(event.title))
                    put(Evidence.MESSAGE_TEXT, cap(event.text))
                    put(Evidence.MESSAGE_AT, event.postedAt.toEpochMilli().toString())
                    // The owner is told which app it came from (Kevin, Oct 10); the phone's own app list names it.
                    input.snapshot.app(event.packageName)?.label?.takeIf { it.isNotBlank() }?.let { put(Evidence.APP_LABEL, it) }
                    putAll(input.snapshot.factsOf(event.packageName)) // where that app came from and when (#164)
                },
                input.now,
                input.now,
            )
        }
        // One notice is one new warning, and one note to the guardian (findings #213, Kevin, Dec 27): its worst link not already warned
        // about, a scam-list one before a look-alike, then the first found. A chat posts the whole conversation as one notice, so a
        // new bad link in a later text still warns. Links already warned about come back as they are (the pipeline only notes them
        // as seen again); the others still show as "(link)" in its words.
        // A link that was in the copy of this same notice that raised an open warning had its turn then, so the same text coming back
        // never warns about its second link. (That copy keeps the first 200 characters: a link further on may warn once more.)
        val openSites = input.openLinkWarnings.map { it.key.subject }.toSet()
        val hadItsTurn = input.openLinkWarnings.filter { it.evidence[Evidence.NOTIFICATION_KEY] == event.key }
            .flatMap { linksIn(it.evidence[Evidence.MESSAGE_TITLE].orEmpty(), it.evidence[Evidence.MESSAGE_TEXT].orEmpty()) }
            .map { it.host }.toSet()
        val already = found.filter { it.key.subject in openSites }
        val fresh = found.filter { it.key.subject !in openSites && it.key.subject !in hadItsTurn }
        return already + listOfNotNull(fresh.firstOrNull { it.key.problem == Problem.ScamLink } ?: fresh.firstOrNull())
    }

    /**
     * The links in a notice's title and text, in that order. The links in the text as written are checked as always. Links that only
     * appear once odd dots, invisible characters or a broken fragment are dealt with (findings #104) count only with a real ending or a
     * scheme, so Japanese full stops and middle dots between ordinary words never make a "link" (findings #105).
     */
    private fun linksIn(title: String, text: String): List<Link> {
        val plain = Links.extractParts(title, text)
        val prepared = listOf(title, text).flatMap { Links.findThorough(LinkText.prepare(it)) }
            .filter { it.raw.contains("://") || TopLevelDomains.isDomain(it.host.substringAfterLast('.')) }
        return (plain + prepared).distinctBy { it.host to it.path }
    }

    /**
     * A site on the popular list is never called a look-alike (findings #155): share.google, media-amazon.com. Only the part in
     * front of the popular site is still read, so paypal-login.sites.google.com is warned about: that part is not the site's. Whose
     * site it is comes from the whole host, so icloud.apple.com stays Apple's (findings #159).
     */
    private fun looksAlike(link: Link, feed: ThreatFeed?): Boolean {
        val popular = feed?.popularSite(link)
        if (popular == link.host) return false
        val signs = LinkSigns.of(link, popular)
        return LinkSign.BrandLookalike in signs || LinkSign.MixedScript in signs
    }

    private fun cap(raw: String): String =
        if (raw.codePointCount(0, raw.length) <= KEPT_CHARS) raw else raw.substring(0, raw.offsetByCodePoints(0, KEPT_CHARS))

    private companion object {
        const val KEPT_CHARS = 200
    }
}
