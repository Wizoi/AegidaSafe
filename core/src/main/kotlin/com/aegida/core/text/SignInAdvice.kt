package com.aegida.core.text

/** What the advice page says to do about a sign-in request Aegida hid (docs/scenarios/sign-in-requests.md SI5, SI21, SI36, SI37). */
object SignInAdvice {
    const val HANG_UP = "Hang up. Real companies never ask you to approve a sign-in on the phone."
    const val PAGE_OPEN = "If a page asking you to approve is open, tap No or Deny."
    const val FAMILY = "If family was helping you, call them back on the number you know."
    const val YOURSELF = "If you started this yourself, try again when you are off the phone."
    const val PASSWORD = "Your password for this app may be known. Ask your guardian to help you change it."
    const val APPROVED = "If you already tapped Approve, call your guardian now."

    /** Top to bottom; empty for anything that is not a sign-in request. */
    fun lines(problem: Problem): List<String> = when (problem) {
        Problem.SignInDuringCall -> listOf(HANG_UP, PAGE_OPEN, FAMILY, YOURSELF, APPROVED)
        Problem.SignInFromAbroad -> listOf(PAGE_OPEN, PASSWORD, APPROVED)
        else -> emptyList()
    }
}
