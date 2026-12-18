// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.ui.restart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.nbtapps.store.R
import com.nbtapps.store.appString

internal val RESTART_TITLE: String get() = appString(R.string.restart_idrive_question)
internal val RESTART_TEXT: String get() = appString(R.string.restart_idrive_hint)

/**
 * The line under the dialog's text for what ends with the link besides: the terminal open on the head unit, the SSH
 * port for other apps, or both. None where neither is open.
 */
internal fun restartOpenLine(terminalOpen: Boolean, portOpen: Boolean): String? = when {
    terminalOpen && portOpen -> appString(R.string.restart_closes_both)
    terminalOpen -> appString(R.string.restart_closes_terminal)
    portOpen -> appString(R.string.restart_closes_port)
    else -> null
}

/**
 * The question before iDrive is restarted, at [step]: nothing while it is [RestartStep.Closed]. It asks with Cancel
 * and Restart; while the agent's answer is waited for it says Restarting… with both off, and Back or a tap beside it
 * does not close it; a refusal is in red under the text, with Cancel and Restart, which tries again; a link that ended
 * before the answer is in red too, with Close alone.
 */
@Composable
fun RestartDialog(step: RestartStep, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val open = step as? RestartStep.Open ?: return
    val waiting = open is RestartStep.Waiting
    val ended = (open as? RestartStep.Failed)?.linkEnded == true
    AlertDialog(
        onDismissRequest = { if (!waiting) onCancel() },
        properties = DialogProperties(dismissOnBackPress = !waiting, dismissOnClickOutside = !waiting),
        title = { Text(RESTART_TITLE) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(RESTART_TEXT)
                restartOpenLine(open.terminalOpen, open.portOpen)?.let { Text(it) }
                (open as? RestartStep.Failed)?.let { Text(it.text, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (ended) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.close)) }
            } else {
                TextButton(onClick = onConfirm, enabled = !waiting) { Text(stringResource(R.string.restart)) }
            }
        },
        dismissButton = {
            if (!ended) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (waiting) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.restarting), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = onCancel, enabled = !waiting) { Text(stringResource(R.string.cancel)) }
                }
            }
        },
    )
}
