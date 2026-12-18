package com.aegida.guards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every user-facing text in every file of core/text (Texts.kt, SignInAdvice.kt, ...) is used somewhere in shipped code
 * (docs/code-health.md). Four were found unused on Oct 11, among them the "can't check / you told me" wording no screen showed;
 * Kevin chose to delete them (Oct 13). SignInAdvice.kt lives in its own file because Texts.kt is at its size limit; the scan covers
 * it too (findings #207).
 *
 * A text counts as used when shipped code names it with its object (`Home.SHOW_ME`, `Texts.APP_NAME`), or when code inside its own
 * object uses its bare name. String literals are removed first, so "ON" in an SQL string or two texts both called TITLE cannot
 * make an unused text pass (findings #105).
 */
class UnusedTextsTest {
    private val literals = Regex("\"\"\"[\\s\\S]*?\"\"\"|\"(?:[^\"\\\\]|\\\\.)*\"")

    /** A text is a string constant; a character constant (an invisible mark) is not one. Literals are already removed, so a string is `""`. */
    private val textDeclaration = Regex("""const val (\w+)\s*(?::\s*String\s*)?=\s*""""")

    private fun withoutLiterals(code: String) = literals.replace(code, "\"\"")

    @Test fun everyTextIsUsed() {
        val textFiles = ShippedSources.main.filter { it.path.contains("core/text/") }
        assertTrue(
            "Texts.kt and SignInAdvice.kt must be scanned",
            listOf("Texts.kt", "SignInAdvice.kt").all { n -> textFiles.any { it.path.endsWith("/$n") } },
        )
        val everything = ShippedSources.main.joinToString("\n") { withoutLiterals(it.code) }
        val declared = textFiles.sumOf { textDeclaration.findAll(withoutLiterals(it.code)).count() }
        assertTrue("no texts found; the scan is broken", declared > 50)

        val unused = textFiles.flatMap { unusedIn(withoutLiterals(it.code), everything) }.sorted()
        assertEquals("texts no code uses: delete them, or use them", emptyList<String>(), unused)
    }

    /** The names declared in one text file ([texts], literals already removed) that nothing in [everything] uses. */
    private fun unusedIn(texts: String, everything: String): List<String> {
        val objects = Regex("""object (\w+)\s*\{""").findAll(texts).map { m ->
            val open = m.range.last
            var depth = 0
            var close = open
            for (i in open until texts.length) {
                if (texts[i] == '{') depth++
                if (texts[i] == '}') { depth--; if (depth == 0) { close = i; break } }
            }
            Triple(m.groupValues[1], open, close)
        }.toList()

        return textDeclaration.findAll(texts).mapNotNull { d ->
            val name = d.groupValues[1]
            val at = d.range.first
            val owner = objects.filter { at in it.second..it.third }.minByOrNull { it.third - it.second } ?: return@mapNotNull name
            val qualified = Regex("""\b${owner.first}\.$name\b""")
            val ownBody = texts.substring(owner.second, owner.third).replaceFirst(d.value, "")
            val usedInside = Regex("""(?<![.\w])$name\b""").containsMatchIn(ownBody)
            if (qualified.containsMatchIn(everything) || usedInside) null else "${owner.first}.$name"
        }.toList()
    }
}
