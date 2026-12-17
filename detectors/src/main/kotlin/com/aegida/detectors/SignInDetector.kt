package com.aegida.detectors

import com.aegida.core.model.DetectorId
import com.aegida.core.model.Evidence
import com.aegida.core.model.Finding
import com.aegida.core.model.FindingKey
import com.aegida.core.notice.SignInRequests
import com.aegida.core.text.Problem
import javax.inject.Inject

/**
 * Owns "is someone using a phone call to get her to approve a sign-in?" (docs/scenarios/sign-in-requests.md). A sign-in request
 * ([SignInRequests.isRequest]) posted during a call or soon after one is [Problem.SignInDuringCall]; one naming a country that is not
 * hers is [Problem.SignInFromAbroad]. The call wins when both are true. One finding per app, so a scammer pressing send again updates
 * it (SI14). The app hides the notice; nothing of its words is kept, only the app.
 */
class SignInDetector @Inject constructor() : Detector {
    override val id = DetectorId.SignIn

    override fun evaluate(input: Inputs): List<Finding> {
        val event = input.event ?: return emptyList()
        val phone = input.snapshot
        if (!SignInRequests.isRequest(event, phone)) return emptyList()
        val problem = when {
            phone.call.near(event.postedAt, input.now) -> Problem.SignInDuringCall
            SignInRequests.foreignCountry(event.title + "\n" + event.text, phone.simCountry, phone.networkCountry) != null -> Problem.SignInFromAbroad
            else -> return emptyList()
        }
        val evidence = mapOf(
            Evidence.NOTIFICATION_KEY to event.key,
            Evidence.PACKAGE to event.packageName,
            Evidence.MESSAGE_AT to event.postedAt.toEpochMilli().toString(),
        ) + listOfNotNull(phone.app(event.packageName)?.label?.let { Evidence.APP_LABEL to it })
        return listOf(Finding(FindingKey(id, problem, event.packageName), evidence, input.now, input.now))
    }
}
