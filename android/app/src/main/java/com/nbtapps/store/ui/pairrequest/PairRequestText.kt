// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.ui.pairrequest

import com.nbtapps.store.R
import com.nbtapps.store.appString
import com.nbtapps.store.data.jobs.AutostartSetupState
import com.nbtapps.store.ui.headunits.ChecklistMark
import com.nbtapps.store.ui.headunits.autostartSetupText

/** The first line of the prompt where head units are saved. */
internal val PROMPT_LEAD: String get() = appString(R.string.pairing_prompt)

/** The first line of the prompt where none is: for someone who has never seen the app. */
internal val PROMPT_LEAD_NEW: String get() = appString(R.string.pairing_prompt_new)

/** The first line of the prompt: [PROMPT_LEAD_NEW] with no head unit saved ([anySaved] false), else [PROMPT_LEAD]. */
internal fun promptLead(anySaved: Boolean): String = if (anySaved) PROMPT_LEAD else PROMPT_LEAD_NEW

/** Under a device picked that is not saved yet. */
internal val ADDED_ON_PAIR: String get() = appString(R.string.added_when_paired)

/** Before [ADDED_ON_PAIR], where the picker picked the device as the car the phone is connected to. */
internal val PICKED_FOR_YOU: String get() = appString(R.string.selected_connected_car)

/** The prompt's main button: "Pair with BMW 12345", or "Pair" with no car chosen. */
internal fun pairLabel(name: String?): String = name?.let { appString(R.string.pair_with, it) } ?: appString(R.string.pair)

/** What a failed page tells the user to do about the code. */
internal val NEW_CODE: String get() = appString(R.string.get_new_code)

/**
 * The code's card: [code] grouped ([grouped]); [countdown], how long it is still good for ([countdown]), where the
 * other app said and the code is still of use; [ranOut], the code has run out, and is struck through.
 */
internal data class CodeCard(val code: String, val countdown: String?, val ranOut: Boolean)

/**
 * The code's card for [state], or null on a page that has none: once the phone is paired the code is spent. It
 * has run out on [PairRequestStep.TimeUp], or wherever no time is left. A code the agent refused has no countdown:
 * it is of no use however long it would have been good for.
 */
internal fun codeCard(state: PairRequestUiState): CodeCard? {
    val code = state.code ?: return null
    val step = state.step
    if (step is PairRequestStep.Paired || step is PairRequestStep.AlreadyPaired) return null
    val ranOut = step == PairRequestStep.TimeUp || state.remainingMs == 0L
    val left = state.remainingMs?.takeIf { !ranOut && step !is PairRequestStep.Refused }
    return CodeCard(grouped(code), left?.let(::countdown), ranOut)
}

/** One row of the Connecting and Pairing page. */
internal data class PairingRow(val mark: ChecklistMark, val text: String, val note: String? = null)

/** The note under the link's row while it is opened. */
internal val LINK_NOTE: String get() = appString(R.string.pairing_link_delay)

/**
 * The rows of the Connecting and Pairing page, at [step], for the car [name]: where this request added it
 * ([newCar]), that it was added; the link to the agent, being opened, then done once the code goes; and sending
 * the code, to come, then under way.
 */
internal fun pairingRows(step: PairRequestStep, newCar: Boolean, name: String): List<PairingRow> {
    val sending = step == PairRequestStep.Pairing
    return listOfNotNull(
        PairingRow(ChecklistMark.DONE, appString(R.string.added_to_the_app, name)).takeIf { newCar },
        if (sending) {
            PairingRow(ChecklistMark.DONE, appString(R.string.opening_a_link_to_the_agent))
        } else {
            PairingRow(ChecklistMark.WORKING, appString(R.string.opening_a_link_to_the_agent), LINK_NOTE)
        },
        PairingRow(if (sending) ChecklistMark.WORKING else ChecklistMark.TO_COME, appString(R.string.sending_the_code)),
    )
}

/** What the box under the rows says while the code goes. */
internal val STAY_HERE: String get() = appString(R.string.pairing_keep_open)

/** What the paired page says of the app that sent the code. */
internal val PAIRED_TEXT: String get() = appString(R.string.code_accepted)

/** Under the set-up's card, where it offers to restart iDrive. */
internal val RESTART_LOSES_LINKS: String get() = appString(R.string.pairing_restart_warning)

/** Under the set-up's card. */
internal val GOES_ON: String get() = appString(R.string.setup_continues)

/** Whether the set-up [setup] offers to restart iDrive, with [restartNeeded] as for [autostartSetupText]. */
internal fun offersRestart(setup: AutostartSetupState?, restartNeeded: Boolean): Boolean =
    setup != null && autostartSetupText(setup.step, restartNeeded).restart != null

/**
 * A page where the code did not pair the phone: [title], then [message] (in the error colour where [error]), and
 * the button: Retry where [retry], else Close.
 */
internal data class FailedPage(val title: String, val message: String, val error: Boolean, val retry: Boolean)

/** The failed page for [state], with the car's name [name] if one was chosen; null on a page that is no failure. */
internal fun failedPage(state: PairRequestUiState, name: String?): FailedPage? = when (val step = state.step) {
    PairRequestStep.TimeUp -> FailedPage(appString(R.string.pairing_code_expired), ranOutText(name), error = false, retry = false)
    is PairRequestStep.Refused -> FailedPage(appString(R.string.pairing_unsuccessful), step.message, error = true, retry = false)
    is PairRequestStep.NoLink -> FailedPage(
        appString(R.string.code_no_link, name ?: appString(R.string.car_noun)),
        step.reason,
        error = true,
        retry = state.canRetry,
    )
    else -> null
}

/** What the run-out page says, with the car's name [name], or null where no car was chosen. */
internal fun ranOutText(name: String?): String {
    val rest = appString(R.string.code_not_editable, NEW_CODE)
    return if (name != null) appString(R.string.nothing_sent, name, rest) else rest
}

/**
 * Whether a failed page says the car stays in the app, picked already when the next code comes: where it is saved
 * and is the only car saved, so the next request chooses it too.
 */
internal fun carStays(state: PairRequestUiState): Boolean = !state.picking && state.chosen != null && state.headUnits.size == 1
