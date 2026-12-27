package com.aegida.core.alert

import com.aegida.core.text.LabelText
import com.aegida.core.text.ShareText

/**
 * The words the Share button on a History line sends (findings #214, Kevin, Dec 26): when, what happened, what it was and what Aegida did,
 * exactly as History shows them, with every address written so no app can make it a link. [whenText] is the line's date and time in her
 * phone's language. Only the phone's own Share list sends it, and only if she picks someone; Aegida never sends it itself.
 */
object HistoryShare {
    fun of(row: HistoryRow, whenText: String): String =
        listOfNotNull(ShareText.FROM.format(whenText), row.title, row.facts?.let(LabelText::notTappable), row.detail).joinToString("\n")
}
