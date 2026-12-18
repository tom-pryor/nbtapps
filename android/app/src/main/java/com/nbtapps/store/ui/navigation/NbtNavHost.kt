// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.EnterTransition
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.nbtapps.store.R
import com.nbtapps.store.appString
import com.nbtapps.store.data.jobs.AGENT_PACKAGE_ID
import com.nbtapps.store.ui.about.AboutScreen
import com.nbtapps.store.ui.about.LicenceScreen
import com.nbtapps.store.ui.about.LicencesScreen
import com.nbtapps.store.ui.about.WhatsNewScreen
import com.nbtapps.store.ui.catalogue.CataloguePackageScreen
import com.nbtapps.store.ui.catalogue.CatalogueScreen
import com.nbtapps.store.ui.detail.HeadUnitDetailScreen
import com.nbtapps.store.ui.headunits.HeadUnitsScreen
import com.nbtapps.store.ui.job.JobScreen
import com.nbtapps.store.ui.logs.LogPullScreen
import com.nbtapps.store.ui.menu.SideMenu
import com.nbtapps.store.ui.menu.SideMenuViewModel
import com.nbtapps.store.ui.menu.SshMenuTarget
import com.nbtapps.store.ui.menu.menuGivesWay
import com.nbtapps.store.ui.menu.menuShows
import com.nbtapps.store.ui.pairing.PairingScreen
import com.nbtapps.store.ui.restart.RestartDialog
import com.nbtapps.store.ui.settings.SettingsScreen
import com.nbtapps.store.ui.setup.SetupScreen
import com.nbtapps.store.ui.spptest.SppTestScreen
import com.nbtapps.store.ui.ssh.SshAccessScreen
import com.nbtapps.store.ui.ssh.SshScreen
import com.nbtapps.store.ui.terminal.TerminalScreen
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
object HeadUnitsRoute

@Serializable
data class HeadUnitDetailRoute(val headUnitId: String)

/** Where this phone is paired with the head unit [headUnitId], by the code from the car's screen. */
@Serializable
data class PairingRoute(val headUnitId: String)

/** The log files of the package [packageId] on the head unit [headUnitId], pulled into a ZIP to share. */
@Serializable
data class LogPullRoute(val headUnitId: String, val packageId: String)

/** The settings of the installed package [packageId] on the head unit [headUnitId], read and changed over the link. */
@Serializable
data class SettingsRoute(val headUnitId: String, val packageId: String)

/** The terminal on the head unit [headUnitId]: a shell through the SSH package, held by the app when the screen is left. */
@Serializable
data class TerminalRoute(val headUnitId: String)

/** SSH on the head unit [headUnitId]: SSH access switched on and off, and the ways to the terminal and to SSH from other apps. */
@Serializable
data class SshRoute(val headUnitId: String)

/** "SSH from other apps" for the head unit [headUnitId]: the port on the phone for other SSH clients, and their keys. */
@Serializable
data class SshAccessRoute(val headUnitId: String)

@Serializable
object SppTestRoute

/**
 * The set-up that walks the user through adding the car, connecting, pairing and starting with the car: see
 * [SetupScreen]. [furtherCar]: it adds a car where there is one already, and begins at picking it, with no question
 * before it. The name of the property is the key [SetupViewModel][com.nbtapps.store.ui.setup.SetupViewModel] reads.
 */
@Serializable
data class SetupRoute(val furtherCar: Boolean)

/** About the app: its version, what is new in it, the licences and its page on GitHub. Reached by the menu. */
@Serializable
object AboutRoute

/** What is new in the version of the app that runs, as a page opened from the About page. */
@Serializable
object WhatsNewRoute

/** The projects whose code the app includes, and their licences. */
@Serializable
object LicencesRoute

/** The text of the licence [licenceId], by the id the list of licences gives it. */
@Serializable
data class LicenceRoute(val licenceId: String)

@Serializable
object CatalogueRoute

@Serializable
data class CataloguePackageRoute(val packageId: String)

/**
 * One job on the connected head unit: installing [installId] at [installVersion], or removing [removeId].
 * With neither, the screen shows the job that is running or ran last.
 */
@Serializable
data class JobRoute(
    val installId: String? = null,
    val installVersion: String? = null,
    val removeId: String? = null,
)

/** A screen reachable from the bottom bar. */
private data class TopLevelDestination(val route: Any, val label: String, @DrawableRes val icon: Int)

private val topLevelDestinations: List<TopLevelDestination> get() = listOf(
    TopLevelDestination(CatalogueRoute, appString(R.string.catalogue), R.drawable.ic_catalogue),
    TopLevelDestination(HeadUnitsRoute, appString(R.string.head_units), R.drawable.ic_head_unit),
)

/**
 * The app's screens. It opens on the catalogue; with [openSetupAtStart], the set-up is opened over it at once, and
 * [onSetupOpened] told, so that the caller can keep it from being opened again by a rotation or a restored process.
 * Leaving the set-up goes back to the catalogue. The button on both tabs opens the side menu, over the bottom bar too;
 * it names the app's version, [versionName], and has the SSH entry of the head unit the app is connected to ([menu]).
 * Screens opened from the tabs have no way to it.
 *
 * [headUnitToOpen], when it is not null, is the head unit whose page another screen of the app asked to be shown, as
 * the screen for a handed-over pairing code does: the page is opened, and [onHeadUnitOpened] told. [terminalToOpen] is
 * likewise the head unit whose terminal the notification asked to be shown, and [onTerminalOpened] is told; and
 * [sshAccessToOpen] the head unit whose "SSH from other apps" it asked for, with [onSshAccessOpened].
 */
@Composable
fun NbtNavHost(
    versionName: String,
    openSetupAtStart: Boolean,
    onSetupOpened: () -> Unit,
    navController: NavHostController = rememberNavController(),
    headUnitToOpen: String? = null,
    onHeadUnitOpened: () -> Unit = {},
    terminalToOpen: String? = null,
    onTerminalOpened: () -> Unit = {},
    sshAccessToOpen: String? = null,
    onSshAccessOpened: () -> Unit = {},
    menu: SideMenuViewModel = hiltViewModel(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentTopLevel = topLevelDestinations.find { currentDestination?.hasRoute(it.route::class) == true }

    /** Goes to a screen of the bottom bar, keeping the stack of the one that is left for a return to it. */
    fun openTopLevel(route: Any) = navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    // The head unit named in a top bar: its own screen, or with none saved, the set-up, where one is added.
    val openHeadUnit = { id: String -> navController.navigate(HeadUnitDetailRoute(id)) }
    val setUp = { navController.navigate(SetupRoute(furtherCar = false)) }
    val addCar = { navController.navigate(SetupRoute(furtherCar = true)) }
    // Only the set-up itself is popped: a second tap while it goes must not pop the screen under it.
    val leaveSetup = {
        if (navController.currentBackStackEntry?.destination?.hasRoute(SetupRoute::class) == true) navController.popBackStack()
    }
    // The set-up opened at launch comes up at once, over a catalogue the user has not seen yet.
    val setupAtLaunch = remember { AtomicBoolean(false) }
    val pairHeadUnit = { id: String -> navController.navigate(PairingRoute(id)) }
    // From the pairing screen: back to the head unit's page where it was opened from there, or to the page in its place.
    val headUnitAfterPairing = { id: String ->
        navController.popBackStack()
        val below = navController.currentBackStackEntry?.takeIf { it.destination.hasRoute(HeadUnitDetailRoute::class) }
        if (below?.toRoute<HeadUnitDetailRoute>()?.headUnitId != id) navController.navigate(HeadUnitDetailRoute(id))
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val menuShown by remember(drawerState) { derivedStateOf { menuShows(drawerState.currentValue, drawerState.targetValue) } }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val openMenu: () -> Unit = {
        keyboard?.hide()
        focusManager.clearFocus()
        scope.launch { drawerState.open() }
    }
    // Also what Back does on both tabs, in handlers of their own: the one of Material's sheet is composed before NavHost's,
    // which would win over it and go from Head units to the catalogue, and is on only once the menu has come to rest.
    val closeMenu: () -> Unit = { scope.launch { drawerState.close() } }
    val menuInTheWay = menuShown && menuGivesWay(screenKnown = currentDestination != null, tabOnTop = currentTopLevel != null)
    // Not closed within the effect, which ends as the menu begins to go and would leave it halfway.
    LaunchedEffect(menuInTheWay) { if (menuInTheWay) closeMenu() }

    LaunchedEffect(openSetupAtStart) {
        if (openSetupAtStart) {
            setupAtLaunch.set(true)
            setUp()
            onSetupOpened()
        }
    }
    LaunchedEffect(headUnitToOpen) {
        if (headUnitToOpen != null) {
            val top = navController.currentBackStackEntry?.takeIf { it.destination.hasRoute(HeadUnitDetailRoute::class) }
            if (top?.toRoute<HeadUnitDetailRoute>()?.headUnitId != headUnitToOpen) navController.navigate(HeadUnitDetailRoute(headUnitToOpen))
            onHeadUnitOpened()
        }
    }
    LaunchedEffect(terminalToOpen) {
        if (terminalToOpen != null) {
            val top = navController.currentBackStackEntry?.takeIf { it.destination.hasRoute(TerminalRoute::class) }
            if (top?.toRoute<TerminalRoute>()?.headUnitId != terminalToOpen) navController.navigate(TerminalRoute(terminalToOpen))
            onTerminalOpened()
        }
    }
    LaunchedEffect(sshAccessToOpen) {
        if (sshAccessToOpen != null) {
            val top = navController.currentBackStackEntry?.takeIf { it.destination.hasRoute(SshAccessRoute::class) }
            if (top?.toRoute<SshAccessRoute>()?.headUnitId != sshAccessToOpen) navController.navigate(SshAccessRoute(sshAccessToOpen))
            onSshAccessOpened()
        }
    }

    val ssh by menu.ssh.collectAsStateWithLifecycle()
    val restartItem by menu.restartItem.collectAsStateWithLifecycle()
    ModalNavigationDrawer(
        drawerContent = {
            SideMenu(
                drawerState,
                versionName,
                ssh,
                onOpenSsh = { target ->
                    closeMenu()
                    // As About: a second tap before the menu has gone finds the page on top.
                    when (target) {
                        SshMenuTarget.HeadUnits -> openTopLevel(HeadUnitsRoute)
                        is SshMenuTarget.Package -> navController.navigate(CataloguePackageRoute(target.packageId)) { launchSingleTop = true }
                        is SshMenuTarget.HeadUnit -> navController.navigate(HeadUnitDetailRoute(target.headUnitId)) { launchSingleTop = true }
                        is SshMenuTarget.Ssh -> navController.navigate(SshRoute(target.headUnitId)) { launchSingleTop = true }
                    }
                },
                restart = restartItem,
                onRestart = {
                    closeMenu()
                    // Greyed, as SSH's: to connect. The question is hosted below, so it stays once the menu has gone.
                    if (!menu.tapRestart(restartItem)) openTopLevel(HeadUnitsRoute)
                },
                onOpenAbout = {
                    closeMenu()
                    // A second tap before the menu has gone finds it on top.
                    navController.navigate(AboutRoute) { launchSingleTop = true }
                },
            )
        },
        drawerState = drawerState,
        // Only the button opens the menu, so no swipe while it is closed; open, a swipe or a tap beside it closes it.
        gesturesEnabled = drawerState.isOpen,
    ) {
        Scaffold(
            bottomBar = {
                // Only the top-level screens show the bar; screens opened from them use the full height.
                if (currentTopLevel != null) {
                    NavigationBar {
                        topLevelDestinations.forEach { destination ->
                            NavigationBarItem(
                                selected = destination == currentTopLevel,
                                onClick = { openTopLevel(destination.route) },
                                icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                }
            },
            // Each screen has its own Scaffold that handles the system bars; this one only makes room for the bar.
            contentWindowInsets = WindowInsets(),
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = CatalogueRoute,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            ) {
                composable<HeadUnitsRoute> {
                    BackHandler(enabled = menuShown, onBack = closeMenu)
                    HeadUnitsScreen(
                        onOpenHeadUnit = { id -> navController.navigate(HeadUnitDetailRoute(id)) },
                        onOpenSppTest = { navController.navigate(SppTestRoute) },
                        onSetUp = setUp,
                        onAddCar = addCar,
                        onOpenMenu = openMenu,
                    )
                }
                composable<AboutRoute> {
                    AboutScreen(
                        onBack = { navController.popBackStack() },
                        onOpenWhatsNew = { navController.navigate(WhatsNewRoute) },
                        onOpenLicences = { navController.navigate(LicencesRoute) },
                    )
                }
                composable<WhatsNewRoute> {
                    WhatsNewScreen(onBack = { navController.popBackStack() })
                }
                composable<LicencesRoute> {
                    LicencesScreen(
                        onBack = { navController.popBackStack() },
                        onOpenLicence = { id -> navController.navigate(LicenceRoute(id)) },
                    )
                }
                composable<LicenceRoute> { entry ->
                    LicenceScreen(entry.toRoute<LicenceRoute>().licenceId, onBack = { navController.popBackStack() })
                }
                composable<SetupRoute>(enterTransition = { if (setupAtLaunch.getAndSet(false)) EnterTransition.None else null }) {
                    SetupScreen(
                        onLeave = leaveSetup,
                        onBrowse = {
                            leaveSetup()
                            openTopLevel(CatalogueRoute)
                        },
                        onOpenHeadUnit = { id ->
                            leaveSetup()
                            navController.navigate(HeadUnitDetailRoute(id))
                        },
                    )
                }
                composable<HeadUnitDetailRoute> { entry ->
                    val headUnitId = entry.toRoute<HeadUnitDetailRoute>().headUnitId
                    HeadUnitDetailScreen(
                        onBack = { navController.popBackStack() },
                        onUninstall = { id -> navController.navigate(JobRoute(removeId = id)) },
                        onOpenJob = { navController.navigate(JobRoute()) },
                        onPair = pairHeadUnit,
                        onOpenPackage = { id -> navController.navigate(CataloguePackageRoute(id)) },
                        onOpenLogs = { id -> navController.navigate(LogPullRoute(headUnitId, id)) },
                        onOpenSettings = { id -> navController.navigate(SettingsRoute(headUnitId, id)) },
                        onOpenSsh = { id -> navController.navigate(SshRoute(id)) },
                    )
                }
                composable<SshRoute> {
                    SshScreen(
                        onBack = { navController.popBackStack() },
                        onOpenTerminal = { id -> navController.navigate(TerminalRoute(id)) },
                        onOpenSshAccess = { id -> navController.navigate(SshAccessRoute(id)) },
                        onOpenPackage = { id -> navController.navigate(CataloguePackageRoute(id)) },
                    )
                }
                composable<SshAccessRoute> {
                    SshAccessScreen(onBack = { navController.popBackStack() })
                }
                composable<TerminalRoute> {
                    TerminalScreen(
                        onBack = { navController.popBackStack() },
                        onOpenPackage = { id -> navController.navigate(CataloguePackageRoute(id)) },
                    )
                }
                composable<LogPullRoute> {
                    LogPullScreen(onBack = { navController.popBackStack() })
                }
                composable<SettingsRoute> {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onUpdateAgent = { navController.navigate(CataloguePackageRoute(AGENT_PACKAGE_ID)) },
                    )
                }
                composable<PairingRoute> {
                    PairingScreen(
                        onBack = { navController.popBackStack() },
                        onOpenJob = { navController.navigate(JobRoute()) },
                        onOpenHeadUnit = headUnitAfterPairing,
                    )
                }
                composable<JobRoute> {
                    JobScreen(
                        onBack = { navController.popBackStack() },
                        // In place of the job that offered it: that one is over, and this screen shows the newest job.
                        onInstall = { id, version ->
                            navController.navigate(JobRoute(installId = id, installVersion = version)) {
                                popUpTo<JobRoute> { inclusive = true }
                            }
                        },
                    )
                }
                composable<SppTestRoute> {
                    SppTestScreen(onBack = { navController.popBackStack() })
                }
                composable<CatalogueRoute> {
                    BackHandler(enabled = menuShown, onBack = closeMenu)
                    CatalogueScreen(
                        onOpenPackage = { id -> navController.navigate(CataloguePackageRoute(id)) },
                        onOpenHeadUnit = openHeadUnit,
                        onSetUp = setUp,
                        onPairHeadUnit = pairHeadUnit,
                        onOpenMenu = openMenu,
                        menuShown = menuShown,
                    )
                }
                composable<CataloguePackageRoute> {
                    CataloguePackageScreen(
                        onBack = { navController.popBackStack() },
                        onOpenPackage = { id -> navController.navigate(CataloguePackageRoute(id)) },
                        onInstall = { id, version -> navController.navigate(JobRoute(installId = id, installVersion = version)) },
                        onOpenHeadUnit = openHeadUnit,
                        onSetUp = setUp,
                        onPairHeadUnit = pairHeadUnit,
                        onOpenSettings = { headUnitId, id -> navController.navigate(SettingsRoute(headUnitId, id)) },
                        onUninstall = { id -> navController.navigate(JobRoute(removeId = id)) },
                    )
                }
            }
        }
    }

    // The menu's question before iDrive restarts: here, and not in the menu, which closes as it is asked.
    val restartStep by menu.restart.state.collectAsStateWithLifecycle()
    RestartDialog(restartStep, onConfirm = menu.restart::confirm, onCancel = menu.restart::cancel)
}
