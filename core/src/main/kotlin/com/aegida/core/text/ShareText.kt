package com.aegida.core.text

/** The words for sending a History line through the phone's Share list (findings #214). Their own file: Texts.kt is at its size limit. */
object ShareText {
    const val BUTTON = "Share"

    /** What the screen reader says for a line's Share button, so many lines are told apart. */
    const val BUTTON_FOR = "Share: %s"

    /** The first line of what Share sends, with the line's date and time; the rest reads as what Aegida told her. */
    const val FROM = "What Aegida on my phone shows, %s:"
}
