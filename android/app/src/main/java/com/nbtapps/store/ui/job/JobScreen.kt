// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.ui.job

import android.text.format.Formatter
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nbtapps.store.R
import com.nbtapps.store.appString
import com.nbtapps.store.data.jobs.JobView
import com.nbtapps.store.model.AgentText
import com.nbtapps.store.model.JobState
import com.nbtapps.store.model.LATER_FEATURES_WARNING
import com.nbtapps.store.model.Plan
import com.nbtapps.store.model.RestartKind
import com.nbtapps.store.ui.headunits.CONNECT_FROM_PHONE
import com.nbtapps.store.ui.rememberNotificationAsk
import com.nbtapps.store.ui.restart.RestartDialog

/** The words every plan and every running job carry: the head unit must stay powered until the job is done. */
internal val IGNITION_NOTICE: String get() = appString(R.string.ignition_notice)

/** What stands over the packages that an update of the agent brought within reach. */
internal val NOW_AVAILABLE: String get() = appString(R.string.newly_available_packages)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobScreen(
    onBack: () -> Unit,
    onInstall: (packageId: String, version: String) -> Unit,
    viewModel: JobViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // The job's notification is how it stays visible once the screen is left. The job starts either way.
    val start = rememberNotificationAsk(viewModel::start)
    val job = uiState.job

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            job != null -> AgentText.state(job.job.state)
                            uiState.removal -> appString(R.string.uninstall)
                            uiState.review == Review.None -> appString(R.string.job)
                            else -> appString(R.string.install)
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (job != null) {
                JobContent(uiState, job, viewModel, onBack, onInstall)
            } else {
                ReviewContent(uiState, viewModel, onStart = start, onBack = onBack)
            }
            uiState.actionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
    val restartStep by viewModel.restartQuestion.state.collectAsStateWithLifecycle()
    RestartDialog(restartStep, onConfirm = viewModel.restartQuestion::confirm, onCancel = viewModel.restartQuestion::cancel)
}

// ---- before the job: the plan ----

@Composable
private fun ColumnScope.ReviewContent(uiState: JobUiState, viewModel: JobViewModel, onStart: () -> Unit, onBack: () -> Unit) {
    when (val review = uiState.review) {
        Review.None -> Text(stringResource(R.string.no_job))
        Review.Planning -> Working(appString(R.string.planning))
        is Review.Failed -> {
            Text(review.reason, color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::plan) { Text(stringResource(R.string.try_again)) }
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            }
        }
        is Review.NeedsDownload -> {
            val context = LocalContext.current
            Section(stringResource(R.string.download_first)) {
                Text(stringResource(R.string.download_first_hint))
                review.archives.forEach {
                    Text("• ${it.pkg.name} ${it.version.version} (${Formatter.formatShortFileSize(context, it.version.size)})")
                }
                review.error?.let { Text(stringResource(R.string.download_error, it), color = MaterialTheme.colorScheme.error) }
                if (review.downloading) Working(stringResource(R.string.downloading)) else Button(onClick = viewModel::downloadMissing) { Text(stringResource(R.string.download)) }
            }
        }
        is Review.Ready -> PlanContent(uiState, review.plan, viewModel, onStart, onBack)
    }
}

@Composable
private fun PlanContent(uiState: JobUiState, plan: Plan, viewModel: JobViewModel, onStart: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    Section(stringResource(R.string.what_will_happen)) {
        if (plan.steps.isEmpty()) Text(stringResource(R.string.nothing))
        plan.steps.forEachIndexed { index, step ->
            Text("${index + 1}. ${AgentText.step(step.action, uiState.name(step.id), step.version, step.oldVersion)}")
        }
        if (plan.fetchBytes > 0) Text(stringResource(R.string.to_transfer, Formatter.formatShortFileSize(context, plan.fetchBytes)))
        if (plan.installBytes > 0) Text(stringResource(R.string.on_the_head_unit, Formatter.formatShortFileSize(context, plan.installBytes)))
        AgentText.restart(plan.restart)?.let { Text(stringResource(R.string.restart_offer, it)) }
    }
    if (uiState.removal) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = uiState.deleteData, onCheckedChange = viewModel::setDeleteData)
            Text(stringResource(R.string.delete_package_data))
        }
    }
    if (plan.riskFlags.isNotEmpty() || plan.unknownFlags) {
        Section(stringResource(R.string.before_you_start)) {
            plan.riskFlags.forEach { flag ->
                Column {
                    Text(flag.label, style = MaterialTheme.typography.titleSmall)
                    Text(flag.explanation, style = MaterialTheme.typography.bodyMedium)
                }
            }
            // A flag of a later agent, which this app cannot explain, is never left out unsaid.
            if (plan.unknownFlags) Text(LATER_FEATURES_WARNING, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
        }
    }
    if (!plan.runnable) {
        Section(stringResource(R.string.this_plan_cant_run)) {
            plan.missing.forEach { missing ->
                Text(
                    appString(R.string.needs, uiState.name(missing.requiredBy), uiState.name(missing.id)) +
                        (missing.version?.let { " ($it)" } ?: "") + appString(R.string.which_isnt_on_the_phone_or_the_head),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            plan.problems.forEach { problem ->
                Column {
                    Text(AgentText.problem(problem.code, uiState.name(problem.id)), color = MaterialTheme.colorScheme.error)
                    // The agent's own wording, for whoever has to work out why.
                    if (problem.message.isNotEmpty()) {
                        Text(problem.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    } else {
        IgnitionNotice()
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onStart, enabled = plan.runnable && !uiState.starting) {
            Text(if (uiState.removal) stringResource(R.string.uninstall) else stringResource(R.string.start))
        }
        OutlinedButton(onClick = onBack) { Text(stringResource(R.string.cancel)) }
    }
}

@Composable
private fun IgnitionNotice() {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.keep_the_ignition_on), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            Text(IGNITION_NOTICE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

// ---- the job ----

@Composable
private fun JobContent(
    uiState: JobUiState,
    view: JobView,
    viewModel: JobViewModel,
    onBack: () -> Unit,
    onInstall: (packageId: String, version: String) -> Unit,
) {
    val job = view.job
    val result = job.result
    if (result == null) {
        Section(stringResource(R.string.step_number, job.step, job.steps)) {
            Text(uiState.name(job.id), style = MaterialTheme.typography.titleSmall)
            Text(if (job.state == JobState.PAUSED) AgentText.state(job.state) else AgentText.phase(job.phase))
            val total = job.total
            val bytes = job.bytes
            if (total != null && bytes != null && total > 0) {
                val context = LocalContext.current
                LinearProgressIndicator(progress = { bytes.toFloat() / total }, modifier = Modifier.fillMaxWidth())
                Text(
                    appString(R.string.transfer_progress, Formatter.formatShortFileSize(context, bytes), Formatter.formatShortFileSize(context, total)),
                    style = MaterialTheme.typography.bodySmall,
                )
            } else if (!view.linkLost && !view.forgotten) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        when {
            view.forgotten -> Section(stringResource(R.string.job_missing)) {
                Text(stringResource(R.string.job_interrupted))
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            }
            view.reconnecting -> {
                Section(stringResource(R.string.reconnecting)) {
                    Text(
                        appString(R.string.agent_reconnect_hint),
                    )
                    Working(appString(R.string.waiting_for_agent_restart))
                }
                IgnitionNotice()
            }
            view.linkLost && view.waitedOut -> Section(stringResource(R.string.agent_still_offline)) {
                Text(
                    appString(R.string.agent_reconnect_timeout),
                )
                Button(onClick = viewModel::reconnect) { Text(stringResource(R.string.connect_again)) }
                if (uiState.fromPhone) OutlinedButton(onClick = viewModel::connectFromPhone) { Text(CONNECT_FROM_PHONE) }
            }
            view.linkLost -> Section(stringResource(R.string.transfer_link_lost)) {
                Text(
                    when (job.state) {
                        JobState.INSTALLING -> appString(R.string.install_continues)
                        JobState.RESTARTING -> appString(R.string.agent_update_reconnect)
                        else -> appString(R.string.transfer_paused)
                    },
                )
                Button(onClick = viewModel::reconnect) { Text(stringResource(R.string.connect_again)) }
                // Where the connect only waited for the car: the one way to have the phone try itself.
                if (uiState.fromPhone) OutlinedButton(onClick = viewModel::connectFromPhone) { Text(CONNECT_FROM_PHONE) }
            }
            else -> {
                IgnitionNotice()
                if (job.state == JobState.FETCHING || job.state == JobState.PAUSED) {
                    OutlinedButton(onClick = viewModel::stop, enabled = uiState.connected) { Text(stringResource(R.string.stop)) }
                } else {
                    Text(
                        appString(R.string.installation_started),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    } else {
        Section(AgentText.state(result.state)) {
            result.steps.forEach { step ->
                Column {
                    Text(AgentText.step(step.action, uiState.name(step.id), step.version, step.oldVersion), style = MaterialTheme.typography.titleSmall)
                    Text(
                        AgentText.stepResult(step.result),
                        color = if (step.result == "done") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    step.error?.let { error ->
                        Text(AgentText.problem(error.code, uiState.name(step.id)))
                        if (error.message.isNotEmpty()) {
                            Text(error.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        AgentText.restart(result.restart)?.let { need ->
            Section(stringResource(R.string.restart)) {
                Text(stringResource(R.string.restart_to_finish, need))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (result.restart == RestartKind.HMI) {
                        Button(onClick = viewModel::askRestart, enabled = uiState.connectedToJob) { Text(stringResource(R.string.restart_idrive_now)) }
                    } else {
                        Button(onClick = viewModel::reboot, enabled = uiState.connectedToJob) { Text(stringResource(R.string.reboot_now)) }
                    }
                }
            }
        }
        if (uiState.nowAvailable.isNotEmpty()) {
            // The agent's own update went well. What needed it is one tap away: each opens its plan.
            Section(stringResource(R.string.now_available)) {
                Text(NOW_AVAILABLE)
                uiState.nowAvailable.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(item.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                item.installed?.let { appString(R.string.head_unit_version, it) } ?: appString(R.string.not_installed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { onInstall(item.id, item.version) }) {
                            Text(if (item.installed != null) stringResource(R.string.update) else stringResource(R.string.install))
                        }
                    }
                }
            }
        }
        Button(onClick = onBack) { Text(stringResource(R.string.done)) }
    }
    if (view.log.isNotEmpty()) {
        Section(stringResource(R.string.log)) {
            Text(
                view.log.takeLast(200).joinToString("") { line ->
                    val prefix = if (line.source == "agent") "" else "${line.source}: "
                    line.text.trimEnd('\n').lines().joinToString("") { "$prefix$it\n" }
                }.trimEnd('\n'),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
            )
        }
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
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
