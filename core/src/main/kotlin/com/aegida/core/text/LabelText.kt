package com.aegida.core.text

import com.aegida.core.text.AddressWords.isOrdinaryWord
import com.aegida.core.text.AddressWords.looksLikeAddress
import com.aegida.core.url.HostMask
import com.aegida.core.url.LinkText
import com.aegida.core.url.Links

/** How a label, a sender or a bit of message is cleaned before it is shown or sent. [Texts.Home] is the one place callers use. */
internal object LabelText {
    private val WORD_GAPS = Regex("""[\s\p{Z}]+""")

    /**
     * [text] for the phone's screens. Invisible characters are removed and dot look-alikes become dots first; then a word that looks
     * like an address at all (see [looksLikeAddress]) shows as "(link)" whole. Only an ordinary word with a dot stays (findings #99-#101).
     */
    fun withoutLinks(text: String): String =
        LinkText.prepare(text).split(WORD_GAPS).joinToString(" ") { word ->
            if (looksLikeAddress(word) && !isOrdinaryWord(word)) Texts.Home.LINK_REMOVED else word
        }

    /**
     * An app's label as it may be sent off the phone. After the same preparation, a word that looks like an address is sent as the
     * masks of the addresses found in it, or as `*****` when none can be read; never any part of the word. Then it is cut short.
     */
    fun guardianLabel(raw: String): String =
        cleanLabel(
            cleanLabel(LinkText.prepare(raw), Int.MAX_VALUE).split(WORD_GAPS).joinToString(" ") { word ->
                if (!looksLikeAddress(word)) {
                    word
                } else {
                    Links.findThorough(word).map { HostMask.of(it.host) }.ifEmpty { listOf(HostMask.of("")) }.joinToString(" ")
                }
            },
            Texts.Home.CONFIRM_LABEL_MAX,
        )

    /**
     * [text] as it may be sent with the Share button (findings #214, Kevin, Dec 26): every word as History shows it, but no address an app
     * could turn into a link or a preview. A dot, or a dot look-alike, followed by anything but a space, the end, or punctuation becomes
     * "[.]" (Linkify reads almost any letter, mark or symbol as part of an address), and "://" becomes "[:]//". Nothing is removed, so a
     * right-to-left label keeps the isolates around it. Prices and version numbers change too ("$1[.]99"): a bare IP address is a link.
     */
    fun notTappable(text: String): String {
        val out = StringBuilder(text.length + EXTRA_ROOM)
        val unschemed = text.replace("://", "[:]//")
        var i = 0
        while (i < unschemed.length) {
            val cp = unschemed.codePointAt(i)
            i += Character.charCount(cp)
            val endsWord = i >= unschemed.length || unschemed.codePointAt(i).let { Character.isWhitespace(it) || Character.isSpaceChar(it) || it in WORD_END }
            if (LinkText.isDot(cp) && !endsWord) out.append("[.]") else out.appendCodePoint(cp)
        }
        return out.toString()
    }

    private const val EXTRA_ROOM = 16
    private val WORD_END = ".,;:!?'\"()[]{}<>”’»…".codePoints().toArray().toSet()

    fun cleanLabel(raw: String, max: Int): String {
        val spaced = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val cp = raw.codePointAt(i)
            i += Character.charCount(cp)
            val type = Character.getType(cp)
            val blocked = type == Character.CONTROL.toInt() || type == Character.FORMAT.toInt() ||
                type == Character.LINE_SEPARATOR.toInt() || type == Character.PARAGRAPH_SEPARATOR.toInt()
            spaced.append(if (blocked) " " else String(Character.toChars(cp)))
        }
        val text = spaced.toString().trim().replace(Regex(" {2,}"), " ")
        if (text.codePointCount(0, text.length) <= max) return text
        return text.substring(0, text.offsetByCodePoints(0, max)).trimEnd() + "…"
    }
}
