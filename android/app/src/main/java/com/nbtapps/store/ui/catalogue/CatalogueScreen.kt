// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.ui.catalogue

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.nbtapps.store.R
import com.nbtapps.store.appString
import com.nbtapps.store.data.jobs.AGENT_PACKAGE_ID
import com.nbtapps.store.data.jobs.AgentUpdate
import com.nbtapps.store.data.jobs.Holdings
import com.nbtapps.store.data.jobs.PackageStatus
import com.nbtapps.store.data.update.AppUpdateOffer
import com.nbtapps.store.data.update.UpdateState
import com.nbtapps.store.model.AgentText
import com.nbtapps.store.ui.headunits.HeadUnitIndicator
import com.nbtapps.store.ui.headunits.checksLine
import com.nbtapps.store.ui.menu.MenuButton

/**
 * The catalogue's packages, against the head unit the app is working with: which of them it has, in which
 * version, and which have an update, with those first. The top bar names that head unit ([HeadUnitIndicator]):
 * [onOpenHeadUnit] opens its screen, and [onPairHeadUnit] goes to where the phone is paired with it. With no head
 * unit saved, a banner at the top of the list offers the set-up ([onSetUp]) in its place. The button at the left
 * of the top bar opens the side menu ([onOpenMenu]).
 *
 * The first time the app is opened after an update, what is new in it comes up over the list ([WhatsNewSheet]),
 * once this screen is on top: not under the set-up, nor while another tab is shown, nor with the side menu over it
 * ([menuShown]).
 */
@Composable
fun CatalogueScreen(
    onOpenPackage: (String) -> Unit,
    onOpenHeadUnit: (String) -> Unit,
    onSetUp: () -> Unit,
    onPairHeadUnit: (String) -> Unit,
    onOpenMenu: () -> Unit,
    menuShown: Boolean,
    viewModel: CatalogueViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val noHeadUnit by viewModel.noHeadUnit.collectAsStateWithLifecycle()
    val whatsNew by viewModel.whatsNew.collectAsStateWithLifecycle()
    // Resumed only while this screen is the one on top, and the app is in front.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()

    CatalogueContent(
        uiState = uiState,
        // The banner says it: the bar has nothing to add with no head unit.
        actions = { HeadUnitIndicator(onOpenHeadUnit, onSetUp = null, onPairHeadUnit) },
        onOpenMenu = onOpenMenu,
        onSetUp = onSetUp.takeIf { noHeadUnit },
        onQueryChange = viewModel::setQuery,
        onSelectFilter = viewModel::selectFilter,
        onRefresh = viewModel::refresh,
        onUpdateApp = viewModel::updateApp,
        onOpenPackage = onOpenPackage,
        onOpenHeadUnit = onOpenHeadUnit,
    )
    notesOverCatalogue(whatsNew, onTop = lifecycle.isAtLeast(Lifecycle.State.RESUMED), menuShown)?.let { notes ->
        WhatsNewSheet(notes, onDismiss = viewModel::dismissWhatsNew)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogueContent(
    uiState: CatalogueUiState,
    /** The top bar's: the head unit. */
    actions: @Composable () -> Unit,
    onOpenMenu: () -> Unit,
    onSetUp: (() -> Unit)?,
    onQueryChange: (String) -> Unit,
    onSelectFilter: (CatalogueFilter) -> Unit,
    onRefresh: () -> Unit,
    onUpdateApp: () -> Unit,
    onOpenPackage: (String) -> Unit,
    onOpenHeadUnit: (String) -> Unit,
) {
    val unit = uiState.headUnit
    val listState = rememberLazyListState()
    // The rows are keyed, so a list that gains rows above its first one would stay on that one and leave the new
    // ones out of sight above it: the updates and the agent's card, when the head unit's list arrives after the
    // catalogue, and the app's own update. A list that was at its top stays at its top; one the user has scrolled is left where it is.
    val atTop = !listState.canScrollBackward && !listState.isScrollInProgress
    SideEffect { if (atTop) listState.requestScrollToItem(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.catalogue)) },
                navigationIcon = { MenuButton(onOpenMenu) },
                actions = { actions() },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (unit != null) {
                AgentText.restart(unit.restartNeeded)?.let { need ->
                    HeadUnitBanner(appString(R.string.restart_to_finish_on, need, unit.name), R.drawable.ic_restart, onOpenHeadUnit = { onOpenHeadUnit(unit.headUnitId) })
                }
                if (unit.openChecks > 0) {
                    HeadUnitBanner(checksLine(unit.openChecks, unit.name), R.drawable.ic_head_unit, onOpenHeadUnit = { onOpenHeadUnit(unit.headUnitId) })
                }
            }
            OutlinedTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text(stringResource(R.string.search_packages)) },
                singleLine = true,
            )
            if (uiState.categories.isNotEmpty() || unit != null) {
                FilterRow(uiState, onSelectFilter)
            }
            if (unit != null && !unit.live && uiState.loaded) SavedListLine(unit)
            if (uiState.refreshingHeadUnit && unit != null) {
                Text(
                    appString(R.string.refreshing_catalogue, unit.name),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            PullToRefreshBox(
                // The first load has its own spinner in the list.
                isRefreshing = uiState.refreshing && uiState.loaded,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                // Always a scrollable list, so pull-to-refresh also works on the empty and error states.
                LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    onSetUp?.let { setUp -> item(key = "set-up") { SetUpBanner(onSetUp = setUp) } }
                    val message = uiState.emptyMessage()
                    when {
                        !uiState.loaded && uiState.error == null -> item {
                            Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        message != null -> item {
                            Message(message, Modifier.fillParentMaxSize(), onRetry = onRefresh.takeIf { !uiState.loaded })
                        }
                        else -> {
                            uiState.error?.let { error -> item { RefreshError(appString(R.string.refresh_failed, error)) } }
                            uiState.appUpdate?.let { update ->
                                item(key = "app-update") { AppUpdateCard(update, onUpdate = onUpdateApp) }
                            }
                            if (unit != null) {
                                uiState.headUnitError?.let { error -> item { RefreshError(appString(R.string.refresh_unit_failed, unit.name, error)) } }
                                uiState.agentUpdate?.let { update ->
                                    item(key = "agent-update") {
                                        AgentUpdateCard(update, unit.name, onOpen = { onOpenPackage(AGENT_PACKAGE_ID) })
                                    }
                                }
                            }
                            uiState.sections.forEach { section ->
                                sectionTitle(section.kind, uiState.filter)?.let { title ->
                                    item(key = "section-${section.kind.name}") {
                                        SectionHeader(title, section.rows.size.takeIf { section.kind == CatalogueSection.Kind.UPDATES })
                                    }
                                }
                                items(section.rows, key = { it.pkg.id }) { row ->
                                    PackageRow(row, onClick = { onOpenPackage(row.pkg.id) })
                                }
                            }
                            uiState.sourceName?.let { source ->
                                item {
                                    Text(
                                        appString(R.string.source, source),
                                        Modifier.fillMaxWidth().padding(16.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The text shown in place of the list, or null when there are packages to list. */
internal fun CatalogueUiState.emptyMessage(): String? = when {
    !loaded -> error?.let { appString(R.string.couldnt_load_the_catalogue, it) }
    sections.isNotEmpty() -> null
    query.isNotBlank() || filter is CatalogueFilter.Category -> appString(R.string.no_packages_match)
    filter == CatalogueFilter.Installed -> appString(R.string.installed_empty, headUnit?.name)
    filter == CatalogueFilter.Updates -> appString(R.string.updates_empty, headUnit?.name)
    else -> appString(R.string.catalogue_empty)
}

/** The heading over a section's rows, or null for rows that have none. */
internal fun sectionTitle(kind: CatalogueSection.Kind, filter: CatalogueFilter): String? = when (kind) {
    CatalogueSection.Kind.PLAIN -> null
    CatalogueSection.Kind.UPDATES -> appString(R.string.updates_available)
    CatalogueSection.Kind.REST -> when (filter) {
        CatalogueFilter.Installed -> appString(R.string.installed_action)
        is CatalogueFilter.Category -> categoryLabel(filter.id)
        else -> appString(R.string.all_packages)
    }
}

/**
 * Under a package's summary: what stands between the head unit and a version of it, if anything does. First a
 * pre-release of another package that the offered version waits for, as its page asks for it.
 */
internal fun PackageStatus.note(): String? {
    val held = heldBack
    val ask = asks.firstOrNull()?.takeIf { !upToDate }
    return when {
        ask != null -> when (asks.size) {
            1 -> appString(R.string.prerelease_dependency, offered.version, ask.name, ask.version)
            else -> appString(R.string.more_prerelease_dependencies, offered.version, ask.name, asks.size - 1)
        }
        needsApp -> NEEDS_NEWER_APP
        !suits -> offered.agentRange?.let { appString(R.string.needs_agent, rangeLabel(it)) }
        held != null && heldBackByApp -> appString(R.string.needs_app_update, held.version)
        held != null -> held.agentRange?.let { appString(R.string.required_agent_version, held.version, rangeLabel(it)) }
        else -> null
    }
}

/** What the agent's update card says under its title: the agent that runs, and what waits for the newer one. */
internal fun agentUpdateText(update: AgentUpdate, headUnitName: String): String {
    val waiting = update.unblocks.map { it.label }
    val runs = appString(R.string.running_agent_version, headUnitName, update.running)
    return when (waiting.size) {
        0 -> runs
        1 -> appString(R.string.waiting_for_agent, runs, waiting[0])
        else -> appString(R.string.more_waiting_for_agent, runs, waiting[0], waiting.size - 1)
    }
}

/**
 * What the app's update card says under its facts: where the update stands, or why it cannot begin. Null when
 * there is only the button to show.
 */
internal fun appUpdateStatus(update: AppUpdateView): String? {
    val offer = update.offer
    if (offer is AppUpdateOffer.Blocked) {
        return when (offer.reason) {
            AppUpdateOffer.Reason.OTHER_KEY ->
                appString(R.string.trial_update_unavailable)
            AppUpdateOffer.Reason.ANDROID_TOO_OLD -> appString(R.string.android_too_old)
        }
    }
    return when (val state = update.state) {
        UpdateState.Idle -> update.waitsFor?.let(::updateWaitText)
        UpdateState.NeedsPermission ->
            appString(R.string.allow_app_updates)
        is UpdateState.Downloading -> appString(R.string.downloading)
        UpdateState.Installing -> appString(R.string.app_installing)
        UpdateState.Confirming -> appString(R.string.confirm_update)
        is UpdateState.Failed -> state.reason
    }
}

/** Why the update waits, in the words of the refusals of the GitHub build's AppUpdater. */
internal fun updateWaitText(wait: UpdateWait): String = when (wait) {
    UpdateWait.JOB -> appString(R.string.update_wait_job)
    UpdateWait.TERMINAL -> appString(R.string.update_wait_terminal)
    UpdateWait.PORT -> appString(R.string.update_wait_port)
}

/** What the card's button does. */
internal enum class AppUpdateAction(private val labelId: Int) {
    UPDATE(R.string.update),
    RETRY(R.string.try_again),

    /** Opens Android's settings, where the user allows this app to install apps. */
    ALLOW(R.string.open_settings);

    val label: String get() = appString(labelId)
}

/** The card's button, or null when it has none: a copy that cannot take the release, or an update under way. */
internal fun appUpdateAction(update: AppUpdateView): AppUpdateAction? = when {
    update.offer !is AppUpdateOffer.Available -> null
    update.state == UpdateState.Idle -> AppUpdateAction.UPDATE
    update.state is UpdateState.Failed -> AppUpdateAction.RETRY
    update.state == UpdateState.NeedsPermission -> AppUpdateAction.ALLOW
    else -> null
}

/** Opens the page of Android's settings where this app is allowed to install apps, or the list of such apps. */
private fun openInstallSettings(context: Context) {
    val page = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
    try {
        context.startActivity(page)
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES))
        } catch (e: ActivityNotFoundException) {
            // A phone with no such page: the card's words say what to look for.
        }
    }
}

/** Everything, then the head unit's two when its list is known, then the catalogue's categories. */
@Composable
private fun FilterRow(uiState: CatalogueUiState, onSelect: (CatalogueFilter) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Chip(appString(R.string.all), uiState.filter == CatalogueFilter.All) { onSelect(CatalogueFilter.All) } }
        if (uiState.headUnit != null) {
            item { Chip(appString(R.string.installed_action), uiState.filter == CatalogueFilter.Installed) { onSelect(CatalogueFilter.Installed) } }
            item {
                Chip(appString(R.string.updates), uiState.filter == CatalogueFilter.Updates, count = uiState.updateCount) { onSelect(CatalogueFilter.Updates) }
            }
        }
        items(uiState.categories, key = { it }) { category ->
            Chip(categoryLabel(category), uiState.filter == CatalogueFilter.Category(category)) {
                onSelect(CatalogueFilter.Category(category))
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, count: Int = 0, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(label)
                if (count > 0) CountBadge(count)
            }
        },
        leadingIcon = if (selected) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
    )
}

/** Amber is the app's colour for what is new: a count of updates, and the tag on a row that has one. */
@Composable
private fun CountBadge(count: Int) {
    Badge(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary) {
        Text("$count")
    }
}

/** How old a saved reading of the head unit is, to end a sentence with: "as of 2 days ago", or "just now" within the minute. */
internal fun asOf(seenAt: Long): String =
    if (System.currentTimeMillis() - seenAt < DateUtils.MINUTE_IN_MILLIS) appString(R.string.just_now) else appString(R.string.as_of, DateUtils.getRelativeTimeSpanString(seenAt))

/** Shown with no link: whose list the rows are marked from, and how old it is. */
@Composable
private fun SavedListLine(unit: Holdings) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_history),
            contentDescription = null,
            Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            appString(R.string.installed_list_from, unit.name, asOf(unit.seenAt)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/**
 * Something on the head unit wants the user: it still has to restart for something that was installed, or its
 * checks found something in the way. Its own screen has the buttons.
 */
@Composable
private fun HeadUnitBanner(text: String, @DrawableRes icon: Int, onOpenHeadUnit: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(
                onClick = onOpenHeadUnit,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
            ) { Text(stringResource(R.string.head_unit)) }
        }
    }
}

/** With no head unit saved: the set-up, which adds the car the packages are installed on. */
@Composable
private fun SetUpBanner(onSetUp: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.ic_head_unit), contentDescription = null)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.set_up_your_car), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.setup_banner), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick = onSetUp, Modifier.align(Alignment.End)) { Text(stringResource(R.string.set_up)) }
        }
    }
}

/**
 * A newer release of the app itself comes before everything: the app is in no app store, so this card is the
 * only place that says so. It carries the whole update: the button, the download, Android's question and a
 * failure's reason.
 */
@Composable
private fun AppUpdateCard(update: AppUpdateView, onUpdate: () -> Unit) {
    val release = update.offer.release
    val state = update.state
    val context = LocalContext.current
    val size = Formatter.formatShortFileSize(context, release.size)
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        // The whole width, whatever the words come to: the button stands at the card's end, not the text's.
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.ic_download), contentDescription = null)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.app_update_available, stringResource(R.string.app_name), release.versionName),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        appString(R.string.installed_version_and_size, update.installedVersion, size),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    release.notes.take(MAX_UPDATE_NOTES).forEach { note ->
                        Text("• $note", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            when (state) {
                is UpdateState.Downloading -> LinearProgressIndicator(
                    progress = { if (state.total > 0) (state.bytes.toFloat() / state.total).coerceIn(0f, 1f) else 0f },
                    modifier = Modifier.fillMaxWidth(),
                )
                UpdateState.Installing -> LinearProgressIndicator(Modifier.fillMaxWidth())
                else -> Unit
            }
            appUpdateStatus(update)?.let { status ->
                Text(
                    status,
                    color = if (state is UpdateState.Failed) MaterialTheme.colorScheme.error else Color.Unspecified,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            appUpdateAction(update)?.let { action ->
                Button(
                    onClick = { if (action == AppUpdateAction.ALLOW) openInstallSettings(context) else onUpdate() },
                    modifier = Modifier.align(Alignment.End),
                    // Allowing it does not end the app, so that need not wait for a job, a terminal or the port.
                    enabled = action == AppUpdateAction.ALLOW || update.waitsFor == null,
                ) { Text(action.label) }
            }
        }
    }
}

/** The card is one of several things on the screen: a long list of what is new is cut here. */
private const val MAX_UPDATE_NOTES = 6

/** A newer agent comes before the packages: some of them may wait for it, and it is updated in a job of its own. */
@Composable
private fun AgentUpdateCard(update: AgentUpdate, headUnitName: String, onOpen: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.ic_download), contentDescription = null)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.agent_is_available, update.version), style = MaterialTheme.typography.titleMedium)
                    if (update.prerelease) PrereleaseLabel()
                    Text(agentUpdateText(update, headUnitName), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick = onOpen, Modifier.align(Alignment.End)) { Text(stringResource(R.string.see_the_update)) }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int?) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            Modifier.semantics { heading() },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
        )
        if (count != null) CountBadge(count)
    }
}

@Composable
private fun RefreshError(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun PackageRow(row: CatalogueRow, onClick: () -> Unit) {
    val pkg = row.pkg
    val status = row.status
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { PackageIcon(pkg.name, 40.dp) },
        headlineContent = {
            // A package that no version of runs on this head unit's agent is listed, and stands back.
            Text(pkg.name, color = if (status?.suits == false) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
        },
        supportingContent = {
            Column {
                if (pkg.community) CommunityLabel(pkg.author)
                Text(pkg.summary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                status?.note()?.let { Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall) }
            }
        },
        trailingContent = { if (status != null) RowStatus(status) },
    )
}

/**
 * At the end of a row: an update with both versions, or that it is installed and in which, or the version on
 * offer; under it, a pre-release's label where the version it names is one ([rowPrereleaseLabel]).
 */
@Composable
private fun RowStatus(status: PackageStatus) {
    val installed = status.installed
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when {
            installed != null && status.updateAvailable -> {
                UpdateMark(appString(R.string.update))
                val to = status.offered.version
                Text("$installed → $to", Modifier.semantics { contentDescription = appString(R.string.version_transition, installed, to) })
            }
            installed != null -> {
                InstalledMark(appString(R.string.installed_action))
                Text(installed)
            }
            else -> Text(status.offered.version)
        }
        rowPrereleaseLabel(status)?.let { PrereleaseLabel(label = it) }
    }
}

/** Amber, the app's colour for what is new: an update that waits, as a row and a package's page mark it. */
@Composable
internal fun UpdateMark(label: String, modifier: Modifier = Modifier) {
    Text(
        label,
        modifier
            .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        color = MaterialTheme.colorScheme.onTertiary,
        style = MaterialTheme.typography.labelMedium,
    )
}

/** A tick and [label]: what is on the head unit, as a row and a package's page mark it. */
@Composable
internal fun InstalledMark(label: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            painterResource(R.drawable.ic_check),
            contentDescription = null,
            Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * The pre-release label under a row's version, or null where the version the row names is a stable one: the one
 * it updates to, or the one installed, or the one on offer. A package out only in pre-releases says so, unless the
 * head unit has it already.
 */
internal fun rowPrereleaseLabel(status: PackageStatus): String? = when {
    status.installed != null && status.updateAvailable -> PRERELEASE.takeIf { status.offeredPrerelease }
    status.installed != null -> PRERELEASE.takeIf { status.installedPrerelease }
    status.needsSwitch -> PRERELEASE_ONLY
    else -> PRERELEASE.takeIf { status.offeredPrerelease }
}

internal val PRERELEASE: String get() = appString(R.string.pre_release)
internal val PRERELEASE_ONLY: String get() = appString(R.string.pre_release_only)

/**
 * Marks a pre-release: a version that is still being tested, offered only where its package's switch is on.
 * [detail] follows the mark, as an author follows [CommunityLabel]'s.
 */
@Composable
internal fun PrereleaseLabel(modifier: Modifier = Modifier, label: String = PRERELEASE, detail: String = "") {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            label,
            Modifier
                .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 1.dp),
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            style = MaterialTheme.typography.labelSmall,
        )
        if (detail.isNotEmpty()) {
            Text(
                detail,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Message(text: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Column(
        modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
        }
    }
}

/** Stand-in for the package's icon: its initial on a tinted tile. Icon files aren't fetched yet. */
@Composable
internal fun PackageIcon(name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size / 4))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1).uppercase(),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = if (size >= 56.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        )
    }
}

/**
 * Marks a package from an outside developer, with its author where the catalogue names one: "Community · Jo
 * Bloggs". The source reviewed and signed it; it did not make it.
 */
@Composable
internal fun CommunityLabel(author: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            appString(R.string.community),
            Modifier
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 1.dp),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = MaterialTheme.typography.labelSmall,
        )
        if (author.isNotEmpty()) {
            Text(
                author,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Categories are published as lower-case ids; "hmi" is an initialism, the rest are plain words. */
internal fun categoryLabel(category: String): String =
    if (category == "hmi") appString(R.string.category_hmi) else category.replaceFirstChar { it.uppercase() }
