// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.nbtapps.store.R
import com.nbtapps.store.appString

/**
 * The first page: what the app does, the two things it needs, and whether the agent is on the car yet. [onYes] goes
 * on to picking the car, [onNotYet] to how the agent is installed, and [onBrowse] skips the set-up.
 */
@Composable
internal fun WelcomePage(onYes: () -> Unit, onNotYet: () -> Unit, onBrowse: () -> Unit) {
    SetupFrame(
        buttons = {
            Button(onClick = onYes, Modifier.fillMaxWidth()) { Text(stringResource(R.string.yes_it_installed)) }
            OutlinedButton(onClick = onNotYet, Modifier.fillMaxWidth()) { Text(stringResource(R.string.not_yet)) }
            TextButton(onClick = onBrowse, Modifier.fillMaxWidth()) { Text(stringResource(R.string.just_browse_the_catalogue)) }
        },
    ) {
        PageIcon(R.drawable.ic_head_unit, Modifier.padding(top = 24.dp))
        PageTitle(stringResource(R.string.set_up_your_car))
        MutedText(stringResource(R.string.welcome_intro))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp)) {
                CardRow(appString(R.string.welcome_agent), appString(R.string.agent_install_once)) { RowNumber(1) }
                CardRow(appString(R.string.welcome_pairing), appString(R.string.welcome_pairing_summary)) { RowNumber(2) }
            }
        }
        Text(stringResource(R.string.agent_installed_question), style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * The page for a car the agent is not on yet: the app cannot put it there, and the page gives the two ways that can.
 * The first is the installer, a web page that puts the agent on the car by itself; the second is the install guide,
 * followed by hand. [onBack] goes back to the question, and [onInstalled] on to picking the car.
 */
@Composable
internal fun NotYetPage(onBack: () -> Unit, onInstalled: () -> Unit) {
    val context = LocalContext.current
    SetupFrame(
        onBack = onBack,
        buttons = {
            OutlinedButton(onClick = onInstalled, Modifier.fillMaxWidth()) { Text(stringResource(R.string.the_agent_is_installed_now)) }
        },
    ) {
        PageTitle(stringResource(R.string.install_the_agent_first))
        MutedText(stringResource(R.string.agent_install_intro))

        SectionHeading(stringResource(R.string.installer_option, 1))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp)) {
                CardRow(appString(R.string.installer_summary), appString(R.string.installer_platforms))
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                CardRow(appString(R.string.enet_required), appString(R.string.ethernet_adapter_hint))
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Address(AGENT_INSTALLER_URL)
                    Button(onClick = { openAgentInstaller(context) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.open_the_installer)) }
                }
            }
        }

        SectionHeading(stringResource(R.string.manual_install_option, 2))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp)) {
                CardRow(appString(R.string.follow_install_guide), appString(R.string.install_steps, 1, 3))
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                CardRow(appString(R.string.ssh_required), appString(R.string.installer_ssh_hint, 1))
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Address(INSTALL_GUIDE_URL)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { openInstallGuide(context) }) { Text(stringResource(R.string.read_the_guide)) }
                        TextButton(onClick = { sendInstallGuide(context) }) { Text(stringResource(R.string.send_it_to_my_computer)) }
                    }
                }
            }
        }

        MutedText(stringResource(R.string.return_after_install))
    }
}

/** A web address in small type, which can be selected to copy it. */
@Composable
private fun Address(url: String) {
    SelectionContainer {
        Text(
            url,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
