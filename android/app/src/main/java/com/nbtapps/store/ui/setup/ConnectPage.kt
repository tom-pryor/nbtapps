// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.nbtapps.store.R
import com.nbtapps.store.appString
import com.nbtapps.store.ui.headunits.CONNECT_FROM_PHONE
import com.nbtapps.store.ui.headunits.ChecklistMark
import com.nbtapps.store.ui.headunits.ChecklistMarkIcon
import com.nbtapps.store.ui.headunits.CopyDiagnosticsButton
import com.nbtapps.store.ui.headunits.markDescription

/** The first row of the Connect page, where the car is in reach over Bluetooth. */
internal val CAR_IN_REACH: String get() = appString(R.string.car_in_range)

/** The first row, where it is not. */
internal val CAR_NOT_IN_REACH: String get() = appString(R.string.car_not_connected)

/** What [ConnectPage]'s "What to check" card says, as a title and its detail for each item. */
internal val WHAT_TO_CHECK: List<Pair<String, String>> get() = listOf(
    appString(R.string.agent_running_question) to
        appString(R.string.agent_start_instructions, 3),
    appString(R.string.car_just_started) to appString(R.string.retry_in_half_minute),
    appString(R.string.wireless_android_auto) to
        appString(R.string.wireless_android_auto_instructions, 5),
)

/**
 * Step 2, the link to the agent on the car, which was begun when the car was picked: no tap starts it. While it is
 * opened, [failure] is null, and Cancel ([onCancel], as back) gives it up. Once it failed, [failure] says why, and
 * the page says what to check, with Try again ([onRetry]) and Pick another car ([onPickAnother]), and "Copy
 * diagnostics", which copies what [diagnostics] gives. Where the connect only waited for the car's link and none came,
 * [onConnectFromPhone] is given, and the page offers to connect from the phone as well.
 *
 * The first row says whether the car is connected to the phone over Bluetooth at all, read again each time the page
 * comes back ([onRefresh]); a head unit with no Bluetooth endpoint has no such row.
 */
@Composable
internal fun ConnectPage(
    uiState: SetupUiState,
    failure: String?,
    onCancel: () -> Unit,
    onSkip: () -> Unit,
    onRetry: () -> Unit,
    onPickAnother: () -> Unit,
    onConnectFromPhone: (() -> Unit)? = null,
    onRefresh: () -> Unit,
    diagnostics: () -> String,
) {
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        onRefresh()
        onPauseOrDispose {}
    }
    SetupFrame(
        number = setupStepNumber(SetupStep.Connect()),
        count = uiState.stepCount,
        onBack = onCancel,
        onSkip = onSkip,
        buttons = {
            if (failure == null) {
                TextButton(onClick = onCancel, Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) }
            } else {
                Button(onClick = onRetry, Modifier.fillMaxWidth()) { Text(stringResource(R.string.try_again)) }
                // Where the connect only waited for the car: the one way to have the phone try itself.
                if (onConnectFromPhone != null) OutlinedButton(onClick = onConnectFromPhone, Modifier.fillMaxWidth()) { Text(CONNECT_FROM_PHONE) }
                TextButton(onClick = onPickAnother, Modifier.fillMaxWidth()) { Text(stringResource(R.string.pick_another_car)) }
            }
        },
    ) {
        PageTitle(if (failure == null) stringResource(R.string.connecting_to, uiState.name) else stringResource(R.string.couldnt_reach_the_agent))
        if (failure == null) MutedText(stringResource(R.string.keep_ignition_on))
        Column {
            uiState.carInReach?.let { inReach ->
                StatusRow(if (inReach) ChecklistMark.DONE else ChecklistMark.TO_COME, if (inReach) CAR_IN_REACH else CAR_NOT_IN_REACH)
            }
            if (failure == null) {
                StatusRow(
                    ChecklistMark.WORKING,
                    appString(R.string.opening_a_link_to_the_agent),
                    note = appString(R.string.agent_start_delay),
                )
            } else {
                StatusRow(ChecklistMark.FAILED, appString(R.string.no_agent_answer, uiState.name), note = failure, noteColor = MaterialTheme.colorScheme.error)
            }
        }
        if (failure == null) {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(painterResource(R.drawable.ic_info), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        appString(R.string.bluetooth_serial_notice),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            SectionHeading(stringResource(R.string.what_to_check))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    WHAT_TO_CHECK.forEachIndexed { index, (title, detail) ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        CardRow(title, detail)
                    }
                }
            }
            TextButton(onClick = { openInstallGuide(context) }) { Text(stringResource(R.string.open_the_install_guide)) }
            CopyDiagnosticsButton(diagnostics)
        }
    }
}

/**
 * A row with a mark for where it stands, as the checklist of the set-up to start with the car draws them, and a
 * [note] under it in [noteColor].
 */
@Composable
internal fun StatusRow(mark: ChecklistMark, text: String, note: String? = null, noteColor: Color = Color.Unspecified) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp)
            .semantics(mergeDescendants = true) { stateDescription = markDescription(mark) },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ChecklistMarkIcon(mark)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                color = when (mark) {
                    ChecklistMark.TO_COME -> MaterialTheme.colorScheme.onSurfaceVariant
                    ChecklistMark.FAILED -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (note != null) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (noteColor == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else noteColor,
                )
            }
        }
    }
}
