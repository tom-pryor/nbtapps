// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.ui.detail

import android.Manifest
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nbtapps.store.R
import com.nbtapps.store.appString
import com.nbtapps.store.data.jobs.AGENT_PACKAGE_ID
import com.nbtapps.store.data.jobs.JobView
import com.nbtapps.store.data.ssh.SshTunnel
import com.nbtapps.store.model.AgentText
import com.nbtapps.store.model.Autostart
import com.nbtapps.store.model.CheckProblem
import com.nbtapps.store.model.HeadUnit
import com.nbtapps.store.model.HeadUnitProfile
import com.nbtapps.store.model.InstalledPackage
import com.nbtapps.store.model.LATER_FEATURES_WARNING
import com.nbtapps.store.model.RestartKind
import com.nbtapps.store.model.RiskFlag
import com.nbtapps.store.quantityText
import com.nbtapps.store.ui.headunits.AutostartSetupCard
import com.nbtapps.store.ui.headunits.CONNECT_FROM_PHONE
import com.nbtapps.store.ui.headunits.CheckFixDialog
import com.nbtapps.store.ui.headunits.CopyDiagnosticsButton
import com.nbtapps.store.ui.headunits.Moves
import com.nbtapps.store.ui.headunits.Paths
import com.nbtapps.store.ui.headunits.movesHeading
import com.nbtapps.store.ui.headunits.removesHeading
import com.nbtapps.store.ui.restart.RestartDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeadUnitDetailScreen(
    onBack: () -> Unit,
    onUninstall: (packageId: String) -> Unit,
    onOpenJob: () -> Unit,
    onPair: (headUnitId: String) -> Unit,
    onOpenPackage: (packageId: String) -> Unit,
    onOpenLogs: (packageId: String) -> Unit,
    onOpenSettings: (packageId: String) -> Unit,
    onOpenSsh: (headUnitId: String) -> Unit,
    viewModel: HeadUnitDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshBluetooth()
    }
    // Pairing the car or switching Bluetooth on happens outside the app.
    LifecycleResumeEffect(Unit) {
        viewModel.refreshBluetooth()
        onPauseOrDispose {}
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(uiState.headUnit?.name ?: stringResource(R.string.head_unit)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        val unit = uiState.headUnit
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (unit == null) {
                if (uiState.loaded) Text(stringResource(R.string.head_unit_not_found)) else CircularProgressIndicator()
                return@Column
            }
            val connected = uiState.link is LinkState.Connected
            ConnectionCard(
                unit,
                uiState,
                viewModel,
                onAllowBluetooth = { permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) },
                onPair = { onPair(unit.id) },
            )
            uiState.job?.let { JobCard(it, onOpenJob) }
            uiState.profile?.let {
                AgentCard(
                    it,
                    connected,
                    uiState.restartError,
                    onRestart = viewModel::askRestart,
                    onReboot = viewModel::reboot,
                    onLogs = { onOpenLogs(AGENT_PACKAGE_ID) }.takeIf { uiState.logs },
                )
            }
            // While the set-up runs, the problems it is about are its to ask.
            if (uiState.setup?.running != true) {
                ChecksCard(uiState, connected, viewModel::openFix, viewModel::dismissCheck, viewModel::recheck)
            }
            uiState.setup?.let { setup ->
                AutostartSetupCard(
                    step = setup.step,
                    restartNeeded = uiState.restartNeeded,
                    onRetry = viewModel::retrySetup,
                    onRestart = viewModel::restartForSetup,
                    onRemove = viewModel::openSetupRemoval,
                    onSkip = viewModel::skipSetupRemoval,
                    onOpenJob = onOpenJob,
                    onDismiss = viewModel::dismissSetup,
                )
            }
            uiState.autostart?.takeIf { connected }?.let { state ->
                // While the set-up runs, the switch is its to throw.
                val busy = uiState.autostartBusy || uiState.setup?.running == true
                AutostartCard(state, busy, uiState.autostartError, viewModel::setAutostart, onOpenPackage)
            }
            InstalledCard(uiState, connected, onUninstall, onOpenLogs, onOpenSettings)
            TroubleshootingCard(uiState, viewModel::resetSerial)
            uiState.debug?.let { card ->
                DebugCardSection(card, onInstall = { onOpenPackage(SshTunnel.PACKAGE) }, onOpen = { onOpenSsh(unit.id) })
            }
        }
    }

    uiState.fix?.let { step ->
        CheckFixDialog(step, onConfirm = viewModel::confirmFix, onRetry = viewModel::retryFix, onClose = viewModel::closeFix)
    }
    val restartStep by viewModel.restartQuestion.state.collectAsStateWithLifecycle()
    RestartDialog(restartStep, onConfirm = viewModel.restartQuestion::confirm, onCancel = viewModel.restartQuestion::cancel)
}

/** Whether the checks' card has anything to show: problems that are not put aside, or a link to check again over. */
internal fun showsChecks(uiState: HeadUnitDetailUiState, connected: Boolean): Boolean =
    uiState.checks?.open?.isNotEmpty() == true || (connected && uiState.canCheck)

/** What the checks' card says where they found nothing, and where all they found was put aside. */
internal val CHECKS_CLEAR: String get() = appString(R.string.checks_clear)
internal val CHECKS_ASIDE: String get() = appString(R.string.checks_dismissed)

/**
 * What the card says, on the button that shows them, of the [moves] folders a problem's fix moves aside and the
 * [paths] paths it removes.
 */
internal fun listLabel(moves: Int, paths: Int, shown: Boolean): String {
    if (shown) return appString(R.string.hide_the_list)
    val move = when (moves) {
        0 -> null
        else -> quantityText(R.plurals.folders_to_move, moves, moves)
    }
    val remove = when (paths) {
        0 -> null
        else -> quantityText(R.plurals.paths_to_remove, paths, paths)
    }
    return appString(R.string.show_list_prefix) + listOfNotNull(move, remove).joinToString(appString(R.string.list_and))
}

/**
 * What the agent's checks found on the head unit and the user has not put aside: for each, the agent's own title and
 * detail, what it found, its fix where it has one, and Dismiss. A fix needs a link to this head unit; Check again
 * runs them all once more, and brings back what was put aside.
 */
@Composable
private fun ChecksCard(
    uiState: HeadUnitDetailUiState,
    connected: Boolean,
    onFix: (String) -> Unit,
    onDismiss: (String) -> Unit,
    onRecheck: () -> Unit,
) {
    if (!showsChecks(uiState, connected)) return
    val checks = uiState.checks
    val canFix = connected && uiState.canCheck
    Section(stringResource(R.string.checks)) {
        when {
            checks == null -> Text(
                appString(R.string.checks_pending),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            checks.open.isEmpty() -> Text(
                if (checks.problems.isEmpty()) CHECKS_CLEAR else CHECKS_ASIDE,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        checks?.open?.forEach { problem -> ProblemRow(problem, canFix, onFix, onDismiss) }
        if (checks?.open?.any { it.fix != null } == true && !canFix) {
            Text(
                appString(R.string.checks_connect),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (canFix) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRecheck, enabled = !uiState.checking) { Text(stringResource(R.string.check_again)) }
                if (uiState.checking) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            }
        }
        uiState.checkError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun ProblemRow(problem: CheckProblem, canFix: Boolean, onFix: (String) -> Unit, onDismiss: (String) -> Unit) {
    var shown by rememberSaveable(problem.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(problem.title, style = MaterialTheme.typography.titleSmall)
        Text(problem.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (problem.paths.isNotEmpty() || problem.moves.isNotEmpty()) {
            TextButton(onClick = { shown = !shown }) { Text(listLabel(problem.moves.size, problem.paths.size, shown)) }
            if (shown) {
                if (problem.moves.isNotEmpty()) {
                    Text(movesHeading(problem.moves.size), style = MaterialTheme.typography.bodyMedium)
                    Moves(problem.moves)
                }
                if (problem.paths.isNotEmpty()) {
                    Text(removesHeading(problem.paths.size), style = MaterialTheme.typography.bodyMedium)
                    Paths(problem.paths)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            problem.fix?.let { fix -> Button(onClick = { onFix(problem.id) }, enabled = canFix) { Text("${fix.label}…") } }
            TextButton(onClick = { onDismiss(problem.id) }) { Text(stringResource(R.string.dismiss)) }
        }
    }
}

@Composable
private fun ConnectionCard(
    unit: HeadUnit,
    uiState: HeadUnitDetailUiState,
    viewModel: HeadUnitDetailViewModel,
    onAllowBluetooth: () -> Unit,
    onPair: () -> Unit,
) {
    Section(stringResource(R.string.connection)) {
        unit.endpoints.forEach { Text(it.label) }
        uiState.serial?.let { SerialStatusLine(it, onAllowBluetooth) }
        when (val link = uiState.link) {
            LinkState.Unsupported -> Text(
                appString(R.string.link_unsupported),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinkState.Idle -> Button(onClick = viewModel::connect) { Text(stringResource(R.string.connect_to_the_agent)) }
            LinkState.Connecting -> Working(appString(R.string.connecting_to_the_agent))
            is LinkState.Connected -> {
                Text(stringResource(R.string.connected_to_the_agent, link.over), color = MaterialTheme.colorScheme.primary)
                OutlinedButton(onClick = viewModel::disconnect) { Text(stringResource(R.string.disconnect)) }
            }
            is LinkState.NeedsPairing -> {
                Text(
                    if (link.stale) {
                        appString(R.string.pairing_forgotten)
                    } else {
                        appString(R.string.pairing_required)
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPair) { Text(stringResource(R.string.pair_this_phone)) }
                    OutlinedButton(onClick = viewModel::disconnect) { Text(stringResource(R.string.disconnect)) }
                }
            }
            is LinkState.Failed -> {
                Text(link.reason, color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = viewModel::connect) { Text(stringResource(R.string.connect_again)) }
                    // Where the connect only waited for the car: the one way to have the phone try itself.
                    if (link.fromPhone) OutlinedButton(onClick = viewModel::connectFromPhone) { Text(CONNECT_FROM_PHONE) }
                }
                CopyDiagnosticsButton(viewModel::diagnostics)
            }
        }
    }
}

/** What the phone's Bluetooth says of the car, with no link opened. */
@Composable
private fun SerialStatusLine(status: SerialStatus, onAllow: () -> Unit) {
    if (status.problem == null) {
        Text(
            appString(R.string.bluetooth_ready),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Text("${status.problem}.", color = MaterialTheme.colorScheme.error)
        if (status.needsPermission) OutlinedButton(onClick = onAllow) { Text(stringResource(R.string.allow)) }
    }
}

@Composable
private fun JobCard(view: JobView, onOpenJob: () -> Unit) {
    Section(if (view.ended) stringResource(R.string.last_job) else stringResource(R.string.job_in_progress)) {
        Text(
            when {
                view.forgotten -> appString(R.string.job_missing)
                view.linkLost -> appString(R.string.job_link_lost)
                else -> AgentText.state(view.job.state)
            },
        )
        TextButton(onClick = onOpenJob) { Text(if (view.ended) stringResource(R.string.show_result) else stringResource(R.string.show_progress)) }
    }
}

/**
 * The agent's card: its version and free space, what has to restart, Restart iDrive ([onRestart], which asks first)
 * and, where the head unit has to reboot, Reboot ([onReboot], at once), with why the last reboot failed
 * ([restartError]), and the agent's logs.
 */
@Composable
private fun AgentCard(
    profile: HeadUnitProfile,
    connected: Boolean,
    restartError: String?,
    onRestart: () -> Unit,
    onReboot: () -> Unit,
    onLogs: (() -> Unit)?,
) {
    val context = LocalContext.current
    Section(stringResource(R.string.agent)) {
        Text(stringResource(R.string.version_number, profile.agentVersion))
        Text(stringResource(R.string.package_space, Formatter.formatShortFileSize(context, profile.free.app)))
        Text(stringResource(R.string.transfer_space, Formatter.formatShortFileSize(context, profile.free.staging)))
        if (!connected) {
            Text(
                appString(R.string.profile_as_of, DateUtils.getRelativeTimeSpanString(profile.seenAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AgentText.restart(profile.restartNeeded)?.let { need ->
            Text(stringResource(R.string.restart_to_finish, need), color = MaterialTheme.colorScheme.tertiary)
        }
        if (connected) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRestart) { Text(stringResource(R.string.restart_idrive)) }
                if (profile.restartNeeded == RestartKind.REBOOT) {
                    OutlinedButton(onClick = onReboot) { Text(stringResource(R.string.reboot)) }
                }
            }
        }
        onLogs?.let { TextButton(onClick = it) { Text(stringResource(R.string.get_the_agent_logs)) } }
        restartError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

/**
 * What the switch's card says under the switch: how things stand, and with nothing to do the starting, why.
 * Null where the switch says it all.
 */
internal fun autostartText(state: Autostart): String? = when {
    !state.available && state.on -> appString(R.string.autostart_unavailable) + AgentText.autostartReason(state.reason)
    !state.available -> AgentText.autostartReason(state.reason)
    state.on && state.starts >= AUTOSTART_STARTS_TO_SHOW ->
        quantityText(R.plurals.autostart_failed_starts, state.starts, state.starts)
    state.on -> appString(R.string.autostart_on_summary)
    else -> appString(R.string.autostart_off_summary)
}

/**
 * From this many starts on record the card speaks of them. One is on record for the first minutes after every
 * start with the car, which is as it should be.
 */
internal const val AUTOSTART_STARTS_TO_SHOW = 2

/** Whether the agent is started with the car: the switch, and where it cannot be had, the package that brings it. */
@Composable
private fun AutostartCard(state: Autostart, busy: Boolean, error: String?, onSet: (Boolean) -> Unit, onOpenPackage: (String) -> Unit) {
    Section(stringResource(R.string.start_with_the_car)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.start_the_agent_when_the_car_starts), Modifier.weight(1f))
            // Off is always taken, so one that is on where nothing does the starting can still be switched off.
            Switch(checked = state.on, onCheckedChange = onSet, enabled = !busy && (state.available || state.on))
        }
        autostartText(state)?.let { text ->
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.available) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary,
            )
        }
        state.needs?.takeIf { !state.available }?.let { need ->
            OutlinedButton(onClick = { onOpenPackage(need.id) }) { Text(stringResource(R.string.show_the_idrive_plugin)) }
        }
        if (state.available && state.on && state.starts >= AUTOSTART_STARTS_TO_SHOW) {
            // Switching on again is what forgets the starts on record.
            OutlinedButton(onClick = { onSet(true) }, enabled = !busy) { Text(stringResource(R.string.have_the_car_try_again)) }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

/** Whether a package's row offers its settings: there is a link to an agent that has them, and the package has some. */
internal fun showsSettings(uiState: HeadUnitDetailUiState, pkg: InstalledPackage): Boolean = uiState.settings && pkg.settings

/**
 * Whether a package's row says that it uses features this version of the app does not know: the installed version is
 * on the phone with a manifest of a later format ([HeadUnitDetailUiState.laterFormat]), or the agent gives it a risk
 * flag this app cannot explain, which the row would otherwise leave out.
 */
internal fun laterFeatures(uiState: HeadUnitDetailUiState, pkg: InstalledPackage): Boolean =
    pkg.id in uiState.laterFormat || RiskFlag.anyUnknown(pkg.flags)

@Composable
private fun InstalledCard(
    uiState: HeadUnitDetailUiState,
    connected: Boolean,
    onUninstall: (String) -> Unit,
    onOpenLogs: (String) -> Unit,
    onOpenSettings: (String) -> Unit,
) {
    Section(stringResource(R.string.installed_packages)) {
        when {
            uiState.profile == null && !connected -> Text(stringResource(R.string.packages_unknown))
            uiState.installed.isEmpty() -> Text(stringResource(R.string.packages_empty))
            else -> uiState.installed.forEach { pkg ->
                InstalledRow(
                    pkg,
                    connected,
                    laterFeatures = laterFeatures(uiState, pkg),
                    onUninstall,
                    onLogs = { onOpenLogs(pkg.id) }.takeIf { uiState.logs && pkg.logs },
                    onSettings = { onOpenSettings(pkg.id) }.takeIf { showsSettings(uiState, pkg) },
                )
            }
        }
        if (!connected && uiState.installed.isNotEmpty()) {
            Text(
                appString(R.string.connect_to_uninstall_package),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InstalledRow(
    pkg: InstalledPackage,
    connected: Boolean,
    laterFeatures: Boolean,
    onUninstall: (String) -> Unit,
    onLogs: (() -> Unit)?,
    onSettings: (() -> Unit)?,
) {
    val flags = pkg.flags.mapNotNull(RiskFlag::fromId).joinToString(" · ") { it.label }
    ListItem(
        headlineContent = { Text(pkg.name) },
        supportingContent = {
            Column {
                Text(listOf("${pkg.id} · ${pkg.version}", flags).filter { it.isNotEmpty() }.joinToString("\n"))
                if (laterFeatures) Text(LATER_FEATURES_WARNING, color = MaterialTheme.colorScheme.tertiary)
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = { onUninstall(pkg.id) }, enabled = connected) { Text(stringResource(R.string.uninstall)) }
                if (onLogs != null || onSettings != null) {
                    Row {
                        onSettings?.let { TextButton(onClick = it) { Text(stringResource(R.string.settings)) } }
                        onLogs?.let { TextButton(onClick = it) { Text(stringResource(R.string.get_logs)) } }
                    }
                }
            }
        },
    )
}

/**
 * Whether the Troubleshooting card is shown: while there is a link to an agent that can have the car end this phone's
 * Bluetooth link, and no job needs the phone; and while a reset asked from this page runs or has an outcome to show,
 * since the reset itself ends the link.
 */
internal fun showsTroubleshooting(uiState: HeadUnitDetailUiState): Boolean = uiState.canResetSerial || uiState.serialReset != null

/** What the confirmation of the reset says it does, and when it is for. */
internal val RESET_EXPLAINED: String get() = appString(R.string.reset_bluetooth_explanation)

/** What can be done from the phone when the link to the head unit does not work as it should. */
@Composable
private fun TroubleshootingCard(uiState: HeadUnitDetailUiState, onReset: () -> Unit) {
    if (!showsTroubleshooting(uiState)) return
    var confirming by rememberSaveable { mutableStateOf(false) }
    val reset = uiState.serialReset
    Section(stringResource(R.string.troubleshooting)) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.reset_bluetooth_link)) },
            supportingContent = { Text(stringResource(R.string.reset_bluetooth_summary)) },
            trailingContent = {
                if (reset == SerialResetUi.Working) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(onClick = { confirming = true }, enabled = uiState.canResetSerial) { Text(stringResource(R.string.reset_bluetooth_button)) }
                }
            },
        )
        (reset as? SerialResetUi.Done)?.let { done ->
            Text(
                done.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (done.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.reset_bluetooth_title)) },
            text = { Text(RESET_EXPLAINED) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        onReset()
                    },
                ) { Text(stringResource(R.string.reset)) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Working(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(text)
    }
}

@Composable
internal fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
